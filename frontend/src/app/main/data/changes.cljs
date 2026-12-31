;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.main.data.changes
  (:require
   [app.common.data :as d]
   [app.common.data.macros :as dm]
   [app.common.files.changes :as cpc]
   [app.common.files.changes-merge :as mch]
   ;; Registers the frontend :validate-shapes change.
   ^{:clj-kondo/ignore [:unused-namespace]}
   [app.common.files.validate]
   [app.common.logging :as log]
   [app.common.time :as ct]
   [app.common.types.shape :as cts]
   [app.common.types.shape-tree :as ctst]
   [app.common.uuid :as uuid]
   [app.main.data.event :as ev]
   [app.main.data.helpers :as dsh]
   [app.main.data.persistence.commits :as pcm]
   [app.main.data.persistence.lock :as plk]
   [app.main.data.persistence.replay :as replay]
   [app.main.data.workspace :as-alias dw]
   [app.main.data.workspace.tokens.lookup :as tlookup]
   [app.main.features :as features]
   [app.main.worker :as mw]
   [app.render-wasm.api :as wasm.api]
   [app.render-wasm.shape :as wasm.shape]
   [beicon.v2.core :as rx]
   [potok.v2.core :as ptk]))

;; Change this to :info :debug or :trace to debug this module
(log/set-level! :warn)

(def page-change?
  #{:add-page :mod-page :del-page :mov-page})

(def update-layout-attr?
  #{:hidden})

(def commit?
  (ptk/type? ::commit))

(def changes-applied?
  (ptk/type? ::changes-applied))

(def changes-recorded?
  (ptk/type? ::changes-recorded))

(defn changes-recorded
  "The commit has applied and its undo entry has been recorded. Derived
   edits can now follow it without reversing transaction history."
  [transition]
  (ptk/data-event ::changes-recorded transition))

(defn- fix-page-id
  "For events that modifies the page, page-id does not comes
  as a property so we assign it from the `id` property."
  [{:keys [id type page] :as change}]
  (cond-> change
    (and (page-change? type)
         (nil? (:page-id change)))
    (assoc :page-id (or id (:id page)))))

(defn- update-indexes
  "Given a commit, send the changes to the worker for updating the
  indexes."
  [commit attr]
  (ptk/reify ::update-indexes
    ptk/WatchEvent
    (watch [_ state _]
      (when (= (:file-id commit) (:current-file-id state))
        (let [changes (->> (get commit attr)
                           (map fix-page-id)
                           (filter :page-id)
                           (group-by :page-id))]

          (->> (rx/from changes)
               (rx/merge-map (fn [[page-id changes]]
                               (log/debug :hint "update-indexes" :page-id page-id :changes (count changes))
                               (mw/ask! {:cmd :index/update
                                         :page-id page-id
                                         :changes changes})))
               (rx/catch (fn [cause]
                           (log/warn :hint "unable to update index"
                                     :cause cause)
                           (rx/empty)))
               (rx/ignore)))))))

(def ^:private xf:map-page-id
  ;; Component-only changes have no :page-id; keep drops those nils so
  ;; update-object-indices does not create a nil key in :pages-index.
  (keep :page-id))

(def ^:private wasm-structural-change-types
  #{:add-obj :mov-objects})

(defn- redo-changes-need-wasm-object-sync?
  [redo-changes]
  (some #(contains? wasm-structural-change-types (:type %)) redo-changes))

(defn- sync-wasm-structural-changes
  [{:keys [file-id page-id redo-changes]}]
  (ptk/reify ::sync-wasm-structural-changes
    ptk/EffectEvent
    (effect [_ state _]
      (when (and (= file-id (:current-file-id state))
                 (= page-id (:current-page-id state))
                 (wasm.api/initialized?))
        (let [objects (dsh/lookup-page-objects state)
              shapes
              (into []
                    (comp
                     (keep (fn [{:keys [type id parent-id]}]
                             (when (contains? wasm-structural-change-types type)
                               (case type
                                 :add-obj id
                                 :mov-objects parent-id))))
                     (distinct)
                     (keep #(wasm.api/get-render-shape objects %)))
                    redo-changes)]

          (wasm.api/process-objects shapes objects)
          (wasm.api/request-render "sync-wasm-structural-changes"))))))

(defn- wasm-object-sync
  [state {:keys [file-id redo-changes ignore-wasm?]}]
  (when (and (= file-id (:current-file-id state))
             (not ignore-wasm?)
             (features/active-feature? state "render-wasm/v1")
             (redo-changes-need-wasm-object-sync? redo-changes))
    (let [page-id (:current-page-id state)
          changes (filterv #(= (:page-id %) page-id) redo-changes)]
      (when (redo-changes-need-wasm-object-sync? changes)
        (sync-wasm-structural-changes
         {:file-id file-id :page-id page-id :redo-changes changes})))))

(defn- advance-token-index
  [before after pids changes]
  (let [replaced (into #{} (keep (fn [{:keys [type id page]}]
                                   (when (#{:add-page :del-page} type)
                                     (or id (:id page)))))
                       changes)]
    (doseq [pid pids
            :let [old-objects (dm/get-in before [:pages-index pid :objects])
                  new-objects (dm/get-in after [:pages-index pid :objects])]
            :when (and old-objects new-objects (not (contains? replaced pid)))]
      (tlookup/advance pid old-objects new-objects changes)))
  after)

(defn- apply-change-steps
  [data steps observe-step libraries]
  (let [updated (reduce-kv (fn [data index changes]
                             (let [updated (cpc/process-changes data changes false libraries)]
                               (when observe-step
                                 (observe-step index data updated))
                               updated))
                           data steps)
        pids (into #{} (comp cat xf:map-page-id) steps)]
    (advance-token-index data (reduce ctst/update-object-indices updated pids)
                         pids (mapcat identity steps))))

(defn- apply-model-changes
  [state {:keys [file-id ignore-wasm? observe-step]} steps libraries]
  (let [path [:files file-id :data]]
    (if (and (= file-id (:current-file-id state))
             (not ignore-wasm?)
             (features/active-feature? state "render-wasm/v1"))
      (let [shape-changes (js/Map.)
            state         (binding [cts/*shape-changes* shape-changes]
                            (update-in state path apply-change-steps steps observe-step libraries))
            objects       (dsh/lookup-page-objects state)]
        (wasm.shape/process-shape-changes! objects (es6-iterator-seq (.entries shape-changes)))
        state)
      (update-in state path apply-change-steps steps observe-step libraries))))

(declare get-undo-footprint)

(defn- apply-changes-locally
  "Apply a commit before publishing it to persistence and undo."
  [{:keys [file-id source redo-changes undo-changes save-undo?] :as commit}
   {:keys [::compensation-replay ::on-committed ::undo-dependencies]}]
  (let [old-data (volatile! nil)
        pending  (volatile! [])
        evidence (volatile! nil)]
    (ptk/reify ::apply-changes-locally
      IDeref
      (-deref [_] commit)

      ptk/UpdateEvent
      (update [_ state]
        (if (= :local source)
          (let [base    (get-in state [:persistence :file-order file-id :base-id])
                data    (dsh/lookup-file-data state file-id)
                targets (when (or base save-undo?) (replay/capture data commit))
                changes (if compensation-replay
                          (vec (cpc/skip-validate-changes redo-changes))
                          redo-changes)]
            (vreset! old-data data)
            (vreset! evidence
                     (cond-> {}
                       (and base targets)
                       (assoc :replay-base base :replay-targets targets)

                       (and save-undo? (seq undo-changes))
                       (assoc ::undo-footprint (get-undo-footprint data commit undo-dependencies targets))))
            (apply-model-changes state commit [changes] (dsh/lookup-libraries state)))
          (let [edits (pcm/pending-commits (:persistence state) file-id)
                undo  (->> edits reverse (mapcat :undo-changes) cpc/skip-validate-changes vec)
                redo  (->> edits (mapcat :redo-changes) (into redo-changes) cpc/skip-validate-changes vec)]
            (vreset! pending (vec edits))
            (apply-model-changes state commit [undo redo] nil))))

      ptk/WatchEvent
      (watch [_ state _]
        (let [applied (merge commit @evidence)]
          (rx/concat
           (if-let [event (wasm-object-sync state commit)]
             (rx/of event)
             (rx/empty))
           (rx/of (ptk/data-event ::commit applied))
           (if (= :local source)
             (rx/of (ptk/data-event ::changes-applied
                                    {:commit applied :old-data @old-data}))
             (rx/empty))
           (if on-committed
             (rx/defer (fn []
                         (on-committed applied)
                         (rx/empty)))
             (rx/empty))
           (->> (rx/from (reverse @pending))
                (rx/map #(update-indexes % :undo-changes)))
           (rx/of (update-indexes commit :redo-changes))
           (->> (rx/from @pending)
                (rx/map #(update-indexes % :redo-changes)))))))))

(defn- get-container-scope
  [file-id {:keys [page-id component-id]}]
  (cond page-id [file-id :page page-id]
        component-id [file-id :component component-id]
        :else [file-id]))

(defn- get-change-container
  [data {:keys [page-id component-id]}]
  (if page-id
    (get-in data [:pages-index page-id])
    (get-in data [:components component-id])))

(defn- get-shape-path
  "Collects only the ancestors of a changed shape, bounded for corrupt trees."
  [objects id]
  (loop [id id, path [], seen #{}]
    (when (and id (< (count path) 128) (not (contains? seen id)))
      (when-let [shape (get objects id)]
        (let [path (conj path shape)]
          (if (= uuid/zero id)
            path
            (recur (:parent-id shape) path (conj seen id))))))))

(defn- get-component-reads
  [shapes file-id]
  (into #{}
        (keep (fn [{:keys [component-id component-file]}]
                (when component-id [(or component-file file-id) :component component-id])))
        shapes))

(defn- get-page-asset-reads
  [file-id page]
  (let [objects (:objects page)
        limit   8192]
    (when (and (contains? objects uuid/zero) (<= (count objects) 2048)
               (not (:background-token page)))
      (let [shapes    (vals objects)
            roots     (mapcat (fn [shape]
                                (cond-> ((juxt :fills :strokes :shadow :grids) shape)
                                  (= :text (:type shape)) (conj (:content shape))))
                              shapes)
            nodes     (into [] (comp (mapcat #(tree-seq coll? seq %))
                                     (take (inc limit))) roots)
            resolves? (fn [shape]
                        (and (not (seq (:applied-tokens shape)))
                             (if (:shape-ref shape)
                               (when-let [path (get-shape-path objects (:id shape))]
                                 (some #(and (:component-id %) (:component-file %)) path))
                               true)))]
        ;; A detached reference or an asset with unknown provenance is not
        ;; proof that the page is independent of an external file.
        (when (and (<= (count nodes) limit) (every? resolves? shapes))
          (into (get-component-reads shapes file-id)
                (comp (filter map?)
                      (mapcat (fn [node]
                                (keep (fn [key]
                                        (when-let [id (get node key)] [id]))
                                      [:fill-color-ref-file :stroke-color-ref-file
                                       :typography-ref-file :ref-file]))))
                nodes))))))

(defn- get-page-footprint
  [data file-id changes]
  (let [by-page (->> changes
                     (filter #(#{:add-page :del-page} (:type %)))
                     (group-by #(or (:id %) (get-in % [:page :id]))))]
    (reduce-kv
     (fn [footprint page-id edits]
       (let [previous (get-in data [:pages-index page-id])
             pages    (cond-> (into [] (keep :page) edits)
                        previous (conj previous))
             reads    (mapv #(get-page-asset-reads file-id %) pages)
             empty-page (some #(and (= :add-page (:type %)) (string? (:name %))) edits)]
         (if (and (or (seq pages) empty-page) (every? some? reads))
           (update footprint :reads #(into % cat reads))
           (-> footprint
               (update :unproved conj file-id)
               (update :order-uncertain conj [file-id :page page-id])))))
     {:reads #{} :unproved #{} :order-uncertain #{}}
     by-page)))

(defn- get-cached-shape-path
  [^js path-cache objects id]
  (let [^js by-id (or (.get path-cache objects)
                      (let [m (js/Map.)]
                        (.set path-cache objects m)
                        m))]
    (if (.has by-id id)
      (.get by-id id)
      (let [path (get-shape-path objects id)]
        (.set by-id id path)
        path))))

(defn- get-seen-set
  [^js cache objects]
  (or (.get cache objects)
      (let [s (js/Set.)]
        (.set cache objects s)
        s)))

(defn- conj-vol
  [v x]
  (vswap! v conj! x))

(defn- add-tree-reads
  [scope ^js seen-set reads path]
  (loop [shapes (seq path)]
    (when-let [shape (first shapes)]
      (let [sid (:id shape)]
        (when-not (.has seen-set sid)
          (.add seen-set sid)
          (conj-vol reads (conj scope :object sid :tree))
          (recur (next shapes)))))))

(defn- add-component-reads
  [file-id reads shapes]
  (doseq [shape shapes]
    (when-let [cid (:component-id shape)]
      (conj-vol reads [(or (:component-file shape) file-id) :component cid]))))

(defn- get-mod-obj-info
  [^js mod-obj-cache ^js path-cache file-id objects id]
  (let [^js by-id (or (.get mod-obj-cache objects)
                      (let [m (js/Map.)]
                        (.set mod-obj-cache objects m)
                        m))]
    (if (.has by-id id)
      (.get by-id id)
      (let [path            (get-cached-shape-path path-cache objects id)
            component-reads (into []
                                  (keep (fn [{:keys [component-id component-file]}]
                                          (when component-id
                                            [(or component-file file-id) :component component-id])))
                                  path)
            unresolved?     (and (empty? component-reads) (boolean (some :shape-ref path)))
            order-writes    (into []
                                  (keep #(when (:main-instance %) [file-id :component (:component-id %)]))
                                  path)
            info            {:path            path
                             :component-reads component-reads
                             :unresolved?     unresolved?
                             :order-writes    order-writes}]
        (.set by-id id info)
        info))))

(defn- accumulate-change-footprint
  [data file-id renames
   ^js path-cache ^js tree-reads-seen ^js mod-obj-cache
   reads writes order-writes order-uncertain unproved
   {:keys [type id page-id operations obj parent-id shapes] :as change}]
  (let [scope       (get-container-scope file-id change)
        objects     (:objects (get-change-container data change))
        shape-scope (conj scope :object id)
        same-leaf   (contains? renames [page-id id])
        container   (conj scope :exists)
        seen-set    (get-seen-set tree-reads-seen objects)]
    (cond
      same-leaf
      (do
        (conj-vol reads container)
        (add-tree-reads scope seen-set reads (get-cached-shape-path path-cache objects id))
        (conj-vol writes (conj shape-scope :attr :name)))

      (= type :mod-page)
      (do
        (conj-vol reads [file-id :page id :exists])
        (doseq [k (keys change)
                :when (and (not= k :id) (not= k :type))]
          (conj-vol writes [file-id :page id k]))
        (when (contains? change :background-token)
          (conj-vol unproved file-id)))

      (= type :mod-obj)
      (let [{:keys [path component-reads unresolved?]
             mod-order-writes :order-writes}
            (get-mod-obj-info mod-obj-cache path-cache file-id objects id)
            simple?        (volatile! true)
            generic-write? (volatile! false)]
        (conj-vol reads container)
        (conj-vol reads (conj shape-scope :tree))
        (add-tree-reads scope seen-set reads path)
        (doseq [cread component-reads]
          (conj-vol reads cread))
        (doseq [{op-type :type :keys [attr val]} operations]
          (cond
            (= op-type :set-touched)
            (conj-vol writes (conj shape-scope :attr :touched))

            (and (= op-type :set)
                 (#{:name :opacity :hidden :blocked} attr))
            (do
              (when (coll? val)
                (vreset! simple? false))
              (conj-vol writes (conj shape-scope :attr attr)))

            :else
            (do
              (vreset! simple? false)
              (when-not @generic-write?
                (vreset! generic-write? true)
                (conj-vol writes shape-scope)))))
        (when (seq component-reads)
          (conj-vol writes (conj shape-scope :attr :touched)))
        (doseq [ow mod-order-writes]
          (conj-vol order-writes ow))
        (when (or (nil? path) unresolved?)
          (conj-vol order-uncertain (conj scope :object)))
        (when-not (and path @simple? (not unresolved?))
          (conj-vol unproved file-id)))

      (#{:add-obj :del-obj :mov-objects :reorder-children} type)
      (let [ids     (case type
                      :mov-objects shapes
                      :reorder-children []
                      [id])
            parents (into (if parent-id #{parent-id} #{})
                          (keep #(or (:parent-id (get objects %)) (:parent-id obj)))
                          ids)]
        (conj-vol reads container)
        (when obj
          (add-component-reads file-id reads [obj]))
        (doseq [sid ids
                :let [route (get-cached-shape-path path-cache objects sid)]]
          (add-tree-reads scope seen-set reads route)
          (add-component-reads file-id reads route))
        (doseq [pid parents
                :let [route (get-cached-shape-path path-cache objects pid)]]
          (add-tree-reads scope seen-set reads route)
          (add-component-reads file-id reads route)
          (conj-vol writes (conj scope :object pid :children)))
        (doseq [sid ids]
          (conj-vol writes (cond-> (conj scope :object sid)
                             (= type :mov-objects) (conj :tree))))
        (conj-vol order-uncertain (conj scope :object))
        ;; Structural edits can consult copy rules/resources not spelled out
        ;; by their flat change records. Keep the known local write scope.
        (conj-vol unproved file-id))

      (= type :reg-objects)
      (let [^js seen-ids (js/Set.)
            missing?     (volatile! false)]
        (conj-vol reads container)
        (doseq [sid shapes]
          (let [route (get-cached-shape-path path-cache objects sid)]
            (if (nil? route)
              (vreset! missing? true)
              (doseq [shape route]
                (let [aid (:id shape)]
                  (when-not (.has seen-ids aid)
                    (.add seen-ids aid)
                    (when-not (.has seen-set aid)
                      (.add seen-set aid)
                      (conj-vol reads (conj scope :object aid :tree)))
                    (when-let [cid (:component-id shape)]
                      (conj-vol reads [(or (:component-file shape) file-id) :component cid]))
                    (when (#{:group :bool} (:type shape))
                      (conj-vol reads (conj scope :object aid :children))
                      (conj-vol writes (conj scope :object aid :attr :geometry))
                      (doseq [child-id (:shapes shape)]
                        (conj-vol reads (conj scope :object child-id :attr :geometry))))))))))
        (when @missing?
          (conj-vol order-uncertain (conj scope :object)))
        (conj-vol unproved file-id))

      (#{:add-page :del-page} type)
      (do
        (conj-vol reads [file-id :page-order])
        (conj-vol writes [file-id :page-order])
        (conj-vol writes [file-id :page (or id (get-in change [:page :id]))]))

      (= type :mov-page)
      (do
        (conj-vol reads [file-id :page id :exists])
        (conj-vol writes [file-id :page-order]))

      (#{:add-component :mod-component :del-component :restore-component :purge-component} type)
      (do
        (conj-vol reads [file-id :component id])
        (conj-vol writes [file-id :component id])
        (conj-vol unproved file-id))

      :else
      ;; Unsupported operations may affect more than the explicit argument.
      ;; Use their container if known, never an empty footprint.
      (do
        (conj-vol reads scope)
        (conj-vol writes scope)
        (conj-vol unproved file-id)))))

(defn- get-undo-footprint
  [data {:keys [file-id undo-changes redo-changes]} dependencies renames]
  (when (and file-id data)
    (let [changes         (cpc/skip-validate-changes (concat undo-changes redo-changes))
          page-fp         (get-page-footprint data file-id changes)
          reads           (volatile! (transient (into (:reads page-fp) (map vector) dependencies)))
          writes          (volatile! (transient #{}))
          order-writes    (volatile! (transient #{}))
          order-uncertain (volatile! (transient (:order-uncertain page-fp)))
          unproved        (volatile! (transient (:unproved page-fp)))
          path-cache      (js/Map.)
          tree-reads-seen (js/Map.)
          mod-obj-cache   (js/Map.)]
      (doseq [change changes]
        (accumulate-change-footprint
         data file-id renames
         path-cache tree-reads-seen mod-obj-cache
         reads writes order-writes order-uncertain unproved
         change))
      (let [ow (persistent! @order-writes)]
        (cond-> {:reads           (persistent! @reads)
                 :writes          (persistent! @writes)
                 :order-uncertain (persistent! @order-uncertain)
                 :unproved        (persistent! @unproved)}
          (seq ow)
          (assoc :order-writes ow))))))

(defn- make-commit
  "Build the payload of a commit."
  [{:keys [commit-id redo-changes undo-changes origin save-undo? features
           file-id file-revn base-revn file-vern undo-group tags revision-tags
           stack-undo? source ignore-wasm? selected-before translation? skip-component-sync? undo-index]
    :or {revision-tags #{}}
    :as params}]

  (assert (cpc/check-changes redo-changes)
          "expect valid vector of changes for redo-changes")

  (assert (cpc/check-changes undo-changes)
          "expect valid vector of changes for undo-changes")

  (let [commit-id (or commit-id (uuid/next))
        source    (d/nilv source :local)
        ;; The component sync emits a `reg-objects` per touched shape, so a
        ;; component swap or a wide group edit fills the batch with hundreds of
        ;; them for a handful of groups. Fusing per container keeps the batch
        ;; equivalent and much smaller. It runs here so every commit is already
        ;; fused on its way to the store, the undo stack and the save queue,
        ;; redo and undo alike.
        redo-changes (if (::applied params) redo-changes (mch/merge-reg-objects redo-changes))
        undo-changes (if (::applied params) undo-changes (mch/merge-reg-objects undo-changes))
        commit    (cond-> {:id commit-id
                           :created-at (ct/now)
                           :source source
                           :origin (ptk/type origin)
                           :features features
                           :file-id file-id
                           :file-revn file-revn
                           :base-revn base-revn
                           :file-vern file-vern
                           :changes redo-changes
                           :redo-changes redo-changes
                           :undo-changes undo-changes
                           :save-undo? save-undo?
                           :undo-group undo-group
                           :tags tags
                           :revision-tags revision-tags
                           :stack-undo? stack-undo?
                           :ignore-wasm? ignore-wasm?
                           :selected-before selected-before
                           :translation? translation?
                           :skip-component-sync? skip-component-sync?
                           ;; Undo history index an undo or redo commit moved away from
                           :undo-index undo-index}
                    (contains? params ::context)
                    (assoc ::context (::context params))

                    (::undo-origin params)
                    (assoc ::undo-origin (::undo-origin params))

                    (::mixed-undo-origins params)
                    (assoc ::mixed-undo-origins (::mixed-undo-origins params))

                    (contains? params :revision-undo-group)
                    (assoc :revision-undo-group (:revision-undo-group params)))]
    commit))

(defn commit
  "Apply a commit locally. Emit ::commit only if the application succeeds."
  [params]
  (let [commit (make-commit params)]
    (if (::applied params)
      (ptk/reify ::commit
        IDeref
        (-deref [_] (merge commit (::prepared-evidence params)))
        ptk/WatchEvent
        (watch [it _ _]
          (rx/of (ptk/data-event ::changes-applied
                                 {:commit @it :old-data (::old-data params)})
                 (update-indexes commit :redo-changes))))
      (apply-changes-locally commit params))))

(defn rebase-commits
  "Undoes `undo`, applies `remote` and redoes `redo` without saving or
  adding undo history. A guarded rebase can supply `prepare`, checked in
  the model update itself, and `on-applied` to record success atomically.
  `after` receives the final state and outcome instead of the default
  reload on failure. `separate-steps` preserves touched passes and worker
  ordering at the undo/remote/redo boundaries. An `observe-remote-step`
  callback receives the data before and after each separate remote step;
  publish any evidence it collects only in `on-applied`. `before` can
  record observations even if the target data has not been loaded."
  [file-id {:keys [before prepare after on-skipped] :as plan}]
  (let [applied (volatile! nil)
        outcome (volatile! :skipped)]
    (ptk/reify ::rebase-commits
      IDeref
      (-deref [_]
        {:file-id file-id
         :changes (:redo-changes @applied)
         :failed  (= :failed @outcome)})

      ptk/UpdateEvent
      (update [_ state]
        (let [state (cond-> state before before)]
          (if (dsh/lookup-file-data state file-id)
            (if-let [{:keys [undo remote remote-steps redo on-applied separate-steps observe-remote-step]}
                     (if prepare (prepare state) plan)]
              (let [remote-steps (or remote-steps [(vec remote)])
                    start        (count undo)
                    end          (+ start (count remote-steps))
                    steps        (if separate-steps
                                   (-> (mapv :undo-changes (reverse undo))
                                       (into remote-steps)
                                       (into (map :redo-changes) redo))
                                   [(into [] (mapcat :undo-changes) (reverse undo))
                                    (vec remote)
                                    (into [] (mapcat :redo-changes) redo)])
                    steps        (mapv (comp vec cpc/skip-validate-changes) steps)
                    changes      (into [] cat steps)
                    commit       (cond-> {:file-id file-id
                                          :redo-changes changes
                                          :change-steps (if separate-steps steps [changes])}
                                   (and separate-steps observe-remote-step)
                                   (assoc :observe-step (fn [index before after]
                                                          (when (<= start index (dec end))
                                                            (observe-remote-step before after)))))]
                (try
                  (let [updated (cond-> (apply-model-changes state commit (:change-steps commit) nil)
                                  on-applied on-applied)]
                    (vreset! applied commit)
                    (vreset! outcome :applied)
                    updated)
                  (catch :default cause
                    (log/error :hint "unable to rebase commits" :file-id (str file-id) :cause cause)
                    (vreset! outcome :failed)
                    state)))
              (if on-skipped (on-skipped state) state))
            state)))

      ptk/WatchEvent
      (watch [_ state _]
        (rx/concat
         (if-let [commit @applied]
           (rx/concat
            (if-let [event (wasm-object-sync state commit)]
              (rx/of event)
              (rx/empty))
            (->> (rx/from (:change-steps commit))
                 (rx/map #(update-indexes (assoc commit :redo-changes %) :redo-changes))))
           (rx/empty))
         (cond
           after (after state @outcome)
           (= :failed @outcome) (rx/of (ptk/event ::dw/reload-current-file))
           :else (rx/empty)))))))

(defn- resolve-file-revn
  [state file-id]
  (:revn (dsh/lookup-file state file-id)))

(defn- resolve-file-vern
  [state file-id]
  (:vern (dsh/lookup-file state file-id)))

(defn get-commit-context
  "Identifies the opening and the live base a derived edit was computed from."
  [state file-id]
  {:opening (select-keys state [:current-file-id :workspace-load-id])
   :file-id file-id
   :vern (resolve-file-vern state file-id)
   :base-id (get-in state [:persistence :file-order file-id :base-id])})

(defn get-active-restore
  [state]
  (when-let [restore (get-in state [:workspace-versions :restore])]
    (when (= (:opening restore) (select-keys state [:current-file-id :workspace-load-id]))
      restore)))

(defn restore-edit-blocked?
  [state file-id]
  (and (= file-id (:current-file-id state))
       (contains? #{:draining :restoring :loading} (:phase (get-active-restore state)))))

(defn restore-allows-commit?
  "Only work derived from an accepted edit on the same base may join the drain."
  [state file-id derived-from]
  (and (or (nil? derived-from)
           (= derived-from (get-commit-context state file-id)))
       (or (not (restore-edit-blocked? state file-id))
           (and (some? derived-from)
                (= :draining (:phase (get-active-restore state)))))))

(defn- local-edit-allowed?
  [state file-id {:keys [ignore-save-lock] :as params}]
  (and (get-in state [:permissions :can-edit])
       (not (get-in state [:workspace-global :preview-id]))
       (or ignore-save-lock (not (plk/locked? state)))
       (restore-allows-commit? state file-id (::derived-from params))))

(defn- get-undo-base
  [state {:keys [file-id file-vern]}]
  (let [consumer (:current-file-id state)
        file     (dsh/lookup-file state file-id)
        demand   (get-in state [:persistence :library-restores file-id])
        linked?  (and (some? consumer) (= consumer (:library-of file)))]
    (when (and file-id (some? file-vern) (= file-vern (:vern file)) (:data file)
               (or (= file-id consumer)
                   (and linked? (not (false? (get-in file [:permissions :can-edit])))))
               (not (and linked?
                         (= consumer (:library-consumer demand))
                         (= (:workspace-load-id state) (:load-id demand))
                         (= (:library-link-id file) (:library-link-id demand))))
               (local-edit-allowed? state file-id nil))
      {:context (get-commit-context state file-id)
       :data (:data file)
       :revn (:revn file)
       :link-id (:library-link-id file)})))

(defn- satisfied-copy-move?
  [data objects {:keys [parent-id shapes restore-component-nesting] :as change}]
  (let [parent   (get objects parent-id)
        children (set (:shapes parent))]
    (and (some? parent)
         (every? (fn [id]
                   (and (= parent-id (get-in objects [id :parent-id]))
                        (contains? children id)
                        (cpc/valid-move? objects parent-id id
                                         :allow-altering-copies true
                                         :restore-component-nesting restore-component-nesting)))
                 shapes)
         ;; Prove the exact order and frame links without changing the replay
         ;; or recording any renderer effects for this hypothetical move.
         (binding [cts/*shape-changes* nil]
           (= data (cpc/process-change data (assoc change :allow-altering-copies true)))))))

(defn- valid-replay-target?
  [data {:keys [type id parent-id frame-id shapes allow-altering-copies
                restore-component-nesting syncing] :as change}]
  (case type
    :mod-page (some? (get-in data [:pages-index id]))
    :mod-obj  (some? (get-in (get-change-container data change) [:objects id]))
    :mov-objects
    (let [objects (:objects (get-change-container data change))]
      (or (every? #(cpc/valid-move? objects parent-id %
                                    :allow-altering-copies allow-altering-copies
                                    :restore-component-nesting restore-component-nesting
                                    :syncing syncing)
                  shapes)
          (satisfied-copy-move? data objects change)))
    :add-obj
    (when-let [container (get-change-container data change)]
      (let [objects (:objects container)
            exists? #(or (= uuid/zero %) (contains? objects %))]
        (and (exists? (or parent-id frame-id)) (exists? frame-id))))
    true))

(defn- apply-checked-replay
  "Checks each target against the candidate left by the preceding change.
   The normal processor still runs one touched pass and one index update
  per replay step, even when it represents multiple contributions."
  [data changes]
  (let [changes (cpc/skip-validate-changes changes)]
    (when-let [updated (cpc/process-changes data changes false nil valid-replay-target?)]
      (reduce ctst/update-object-indices updated (into #{} xf:map-page-id changes)))))

(defn- prepare-undo-replay
  [state steps bases {:keys [origin undo-group undo-index translation]}]
  (let [page-id       (:current-page-id state)
        current-file  (:current-file-id state)
        shape-changes (when (features/active-feature? state "render-wasm/v1") (js/Map.))
        result        (reduce (fn [{:keys [data] :as result} {:keys [file-id file-vern redo-changes] :as step}]
                                (let [{:keys [context revn]} (get bases file-id)
                                      before  (get data file-id (:data (get bases file-id)))
                                      redo-changes (mch/merge-reg-objects redo-changes)
                                      undo-changes (mch/merge-reg-objects (:undo-changes step))
                                      step    (assoc step :redo-changes redo-changes :undo-changes undo-changes)
                                      targets (when (:base-id context) (replay/capture before step))
                                      updated (binding [cts/*shape-changes* (when (= file-id current-file)
                                                                              shape-changes)]
                                                (apply-checked-replay before redo-changes))]
                                  (if updated
                                    (let [event (commit (assoc step
                                                               ::applied true
                                                               ::context context
                                                               ::old-data before
                                                               ::prepared-evidence
                                                               (when targets
                                                                 {:replay-base (:base-id context)
                                                                  :replay-targets targets})
                                                               :file-revn revn :base-revn revn :file-vern file-vern
                                                               :features (:features state)
                                                               :origin origin :tags #{} :undo-group undo-group
                                                               :undo-index undo-index
                                                               :save-undo? false :translation? translation))]
                                      (-> result
                                          (assoc-in [:data file-id] updated)
                                          (update :commits conj event)))
                                    (reduced nil))))
                              {:data {} :commits []}
                              steps)
        structural    (into []
                            (comp
                             (filter #(= current-file (:file-id %)))
                             (mapcat :redo-changes)
                             (filter #(and (= page-id (:page-id %))
                                           (contains? wasm-structural-change-types (:type %)))))
                            steps)]
    (when result
      (assoc result :shape-changes shape-changes :structural structural))))

(defn replay-undo
  "Prepares all destinations without effects. Installs all candidate data and
   moves the history cursor in one store update, then publishes local commits
   that persistence and derived consumers can observe without applying again."
  [state steps ready? finish {:keys [after] :as options}]
  (let [bases    (into {} (map (fn [step] [(:file-id step) (get-undo-base state step)])) steps)
        result   (when (and (seq steps) (every? some? (vals bases)))
                   (try
                     (prepare-undo-replay state steps bases options)
                     (catch :default cause
                       (log/warn :hint "unable to prepare undo replay" :cause cause)
                       nil)))
        accepted (volatile! false)
        page-id  (:current-page-id state)
        file-id  (:current-file-id state)]
    (ptk/reify ::replay-undo
      ptk/UpdateEvent
      (update [_ state]
        (if (and result (ready? state)
                 (every? (fn [step]
                           (let [base (get bases (:file-id step))
                                 live (get-undo-base state step)]
                             (and (identical? (:data live) (:data base))
                                  (= live base))))
                         steps))
          (let [updated (-> (reduce-kv (fn [state file-id data]
                                         (assoc-in state [:files file-id :data] data))
                                       state (:data result))
                            (finish))]
            (doseq [[target-id data] (:data result)]
              (let [changes (into [] (comp (filter #(= target-id (:file-id %)))
                                           (mapcat :redo-changes))
                                  steps)]
                (advance-token-index (get-in bases [target-id :data]) data
                                     (into #{} xf:map-page-id changes) changes)))
            (vreset! accepted true)
            updated)
          state))

      ptk/EffectEvent
      (effect [_ state _]
        (let [^js shape-changes (:shape-changes result)]
          (when (and @accepted shape-changes (pos? (.-size shape-changes))
                     (= page-id (:current-page-id state))
                     (= file-id (:current-file-id state)))
            (wasm.shape/process-shape-changes!
             (dsh/lookup-page-objects state)
             (es6-iterator-seq (.entries shape-changes))))))

      ptk/WatchEvent
      (watch [_ state _]
        (when @accepted
          (let [structural (:structural result)]
            (rx/concat
             (rx/from (:commits result))
             (if (and (:shape-changes result) (seq structural)
                      (= page-id (:current-page-id state)))
               (rx/of (sync-wasm-structural-changes
                       {:file-id file-id :page-id page-id :redo-changes structural}))
               (rx/empty))
             (if after (rx/of after) (rx/empty)))))))))

(defn- get-stacked-undo-group
  "The undo group of the history entry that a `stack-undo?` commit is
   added to: the entry at the current undo index, unless an open undo
   transaction already holds changes (then the commit joins the
   transaction instead). Mirrors `app.main.data.workspace.undo/append-undo`."
  [state]
  (let [{:keys [items index transaction]} (:workspace-undo state)]
    (when (and (not (:invalidated transaction))
               (empty? (:undo-changes transaction))
               (empty? (:redo-changes transaction))
               (some? index)
               (>= index 0))
      (dm/get-in items [index :undo-group]))))

(defn- changed-ids
  "Ids of the shapes `changes` modify."
  [changes]
  (into #{} (keep #(when (= :mod-obj (:type %)) (:id %))) changes))

(defn action-undo-group
  "The undo group of the pending or late undo action (see
   `app.main.data.workspace.undo/start-action`) a commit derived from
   earlier ones belongs to, given the ids of the shapes it changes: the
   action of the newest applied history entry that changed one of them,
   unless the edit being made (the open transaction) did too. An edit
   made since that changed one of them is newer, so the commit follows
   it rather than the action. Lets a late commit (a text resized once its
   font loads, a layout reflown) join the action that caused it rather
   than an edit made since."
  [state ids]
  (let [{:keys [transaction items index actions late-actions]} (:workspace-undo state)
        groups (into (or actions #{}) late-actions)]
    (when (and (seq groups) (seq ids))
      (let [touches? #(some ids (changed-ids (:redo-changes %)))]
        (when-not (touches? transaction)
          (let [items (or items [])
                index (or index (dec (count items)))
                item  (->> (subvec items 0 (max 0 (inc index)))
                           (rseq)
                           (filter touches?)
                           (first))]
            (when (some? item)
              (if (contains? groups (:undo-group item))
                (:undo-group item)
                (some groups (:undo-groups item))))))))))

(defn commit-changes
  "Schedules a list of changes to execute now, and add the corresponding undo changes to
   the undo stack.

   Options:
   - save-undo?: if set to false, do not add undo changes.
   - undo-group: if some consecutive changes (or even transactions) share the same
                 undo-group, they will be undone or redone in a single step. Without
                 it, a `stack-undo?` commit that records undo takes the group of
                 the pending undo action it derives from (see
                 `action-undo-group`) or of the history entry it is added to, a
                  commit made while an undo transaction is open joins the
                  transaction's group, and any other gets a new one.
   - revision-tags: set of editor tags for the saved revision, not local control tags.
   - revision-undo-group: override the revision's undo group without changing local undo.
                          An explicit nil means the causal group is not known.
   - ::resolve-revision-undo-group: internal alternative to the override. Called
     with the file ID and vern that the commit will carry.
   - ::on-committed: internal callback after a successful application has
     published its commit event.
   - ::compensation-replay: skip inherited shape validation when applying a
     saved commit's inverse locally. Does not affect admission or the payload.
    - ::derived-from: the captured context of work already accepted on this
      base. Required to commit derived data during the pre-restore drain.
     - ::undo-dependencies: library IDs read by the producer but not necessarily
       named in its changes. A replacement can invalidate the entire action.
     - ::undo-origin: local group of an existing action whose work produced
       these changes. Applies only to history, not commit admission or saving.
   - ignore-save-lock: commit even while the save-failure lock holds. Only for
                 commits that are not user edits: the undo of rolled-back
                 commits and data derived from commits already made.
   "
  [{:keys [redo-changes undo-changes save-undo? undo-group tags stack-undo? file-id
           translation? skip-component-sync?]
    :or {save-undo? true
         stack-undo? false
         tags #{}}
    :as params}]
  (ptk/reify ::commit-changes
    ev/PerformanceEvent

    ptk/WatchEvent
    (watch [_ state _]
      (let [file-id     (or file-id (:current-file-id state))
            uchg        (vec undo-changes)
            rchg        (vec redo-changes)
            features    (get state :features)]

        ;; Historical previews must not create edits to the live file. Check
        ;; this when creating commits so previously queued edits can still save.
        ;; While saves fail, a user edit would queue behind the failed save.
        ;; Refusals answer with an empty stream (never nil) so callers can
        ;; uniformly subscribe and observe termination.
        (if (local-edit-allowed? state file-id params)
          (do
            (log/trace :hint "commit-changes" :redo-changes redo-changes)
            (let [file-revn  (resolve-file-revn state file-id)
                  file-vern  (resolve-file-vern state file-id)
                  get-group  (::resolve-revision-undo-group params)
                  selected   (dm/get-in state [:workspace-local :selected])
                  tx         (dm/get-in state [:workspace-undo :transaction])
                  ;; A stacked commit that records undo belongs to the action
                  ;; of the entry it is added to, and so do the commits it
                  ;; starts, so one undo reverts them all. A commit that
                  ;; records no undo joins no entry, so it keeps a group of
                  ;; its own. Inside an undo transaction, the group of its
                  ;; history entry (taken from its first commit), or the one
                  ;; it was opened with
                  undo-group (or undo-group
                                 (when (and stack-undo? save-undo? (seq undo-changes))
                                   (or (action-undo-group state (changed-ids rchg))
                                       (get-stacked-undo-group state)))
                                 (:undo-group tx)
                                 (:commit-group tx)
                                 (uuid/next))]
              (rx/of (-> (dissoc params ::resolve-revision-undo-group ::derived-from)
                         (assoc ::context (get-commit-context state file-id))
                         (cond-> get-group
                           (assoc :revision-undo-group (get-group file-id file-vern)))
                         (assoc :undo-group undo-group)
                         (assoc :features features)
                         (assoc :tags tags)
                         (assoc :stack-undo? stack-undo?)
                         (assoc :save-undo? save-undo?)
                         (assoc :file-id file-id)
                         (assoc :file-revn file-revn :base-revn file-revn)
                         (assoc :file-vern file-vern)
                         (assoc :undo-changes uchg)
                         (assoc :redo-changes rchg)
                         (assoc :selected-before selected)
                         (assoc :translation? translation?)
                         (assoc :skip-component-sync? skip-component-sync?)
                         (commit)))))
          (rx/empty))))))
