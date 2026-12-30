;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.main.data.workspace.comments
  (:require
   [app.common.data :as d]
   [app.common.data.macros :as dm]
   [app.common.files.changes-builder :as pcb]
   [app.common.geom.matrix :as gmt]
   [app.common.geom.point :as gpt]
   [app.common.geom.shapes :as gsh]
   [app.common.logging :as log]
   [app.common.logic.comment-threads :as clct]
   [app.common.schema :as sm]
   [app.main.data.changes :as dwc]
   [app.main.data.comments :as dcmt]
   [app.main.data.common :as dcm]
   [app.main.data.event :as ev]
   [app.main.data.helpers :as dsh]
   [app.main.data.notifications :as ntf]
   [app.main.data.persistence :as-alias dps]
   [app.main.data.workspace.common :as dwco]
   [app.main.data.workspace.drawing :as dwd]
   [app.main.data.workspace.edition :as dwe]
   [app.main.data.workspace.layout :as dwlo]
   [app.main.data.workspace.viewport-wasm :as dwvw]
   [app.main.data.workspace.zoom :as dwz]
   [app.main.repo :as rp]
   [app.main.router :as rt]
   [app.main.streams :as ms]
   [app.util.i18n :refer [tr]]
   [app.util.mouse :as mse]
   [beicon.v2.core :as rx]
   [potok.v2.core :as ptk]))

(declare handle-interrupt)
(declare handle-comment-layer-click)

(defn toggle-comments-visibility
  [& {:keys [origin] :as _opts}]
  (ptk/reify ::toggle-comments-visibility
    ptk/WatchEvent
    (watch [_ state _]
      (let [visible? (contains? (:workspace-layout state) :display-comments)]
        (rx/of (vary-meta (dwlo/toggle-layout-flag :display-comments)
                          assoc ::ev/origin (or origin "workspace"))
               (ntf/success (if visible?
                              (tr "workspace.toast.comments-hidden")
                              (tr "workspace.toast.comments-visible"))))))))

(defn initialize-comments
  [file-id]
  (ptk/reify ::initialize-comments
    ptk/WatchEvent
    (watch [_ _ stream]
      (let [stopper-s (rx/filter #(= ::finalize %) stream)]
        (->> (rx/merge
              (rx/of (dcmt/retrieve-comment-threads file-id))
              (->> stream
                   (rx/filter mse/mouse-event?)
                   (rx/filter mse/mouse-click-event?)
                   (rx/switch-map (fn [event]
                                    (->> ms/mouse-position
                                         (rx/take 1)
                                         (rx/map #(vector % (:shape-id event))))))
                   (rx/with-latest-from ms/keyboard-space)
                   (rx/filter (fn [[_ space]] (not space)))
                   (rx/map first)
                   (rx/map (fn [[position shape-id]]
                             (handle-comment-layer-click position shape-id))))
              (->> stream
                   (rx/filter dwco/interrupt?)
                   (rx/map handle-interrupt)))

             (rx/take-until stopper-s))))))

(defn handle-interrupt
  []
  (ptk/reify ::handle-interrupt
    ptk/WatchEvent
    (watch [_ state _]
      (let [local           (:comments-local state)
            comments-mode?  (= :comments (get-in state [:workspace-drawing :tool]))]
        (cond
          (:draft local)    (rx/of (dcmt/close-thread))
          (:open local)     (rx/of (dcmt/close-thread))
          (:expanded local) (rx/of (dcmt/collapse-comment-group))
          ;; Only clear edition / deselect on interrupt while the comments
          ;; tool is active. When comments are merely visible during design,
          ;; `select-shape` emits `:interrupt` and this would otherwise wipe
          ;; the freshly selected shape, breaking click selection.
          comments-mode?    (rx/of (dwe/clear-edition-mode))
          :else             (rx/empty))))))

;; Event responsible of the what should be executed when user clicked
;; on the comments layer. An option can be create a new draft thread,
;; an other option is close previously open thread or cancel the
;; latest opened thread draft. `shape-id` is the layer that the click
;; selects, if any.
(defn- handle-comment-layer-click
  [position shape-id]
  (ptk/reify ::handle-comment-layer-click
    ptk/WatchEvent
    (watch [_ state _]
      (let [local          (:comments-local state)
            comments-mode? (= :comments (get-in state [:workspace-drawing :tool]))]
        (cond
          ;; A click anywhere collapses a temporarily separated cluster,
          ;; regardless of the active tool. Opening a thread clears :expanded,
          ;; so this never fires while a comment is open.
          (some? (:expanded local))
          (rx/of (dcmt/collapse-comment-group))

          (not comments-mode?)
          (rx/empty)

          (some? (:open local))
          (rx/of (dcmt/close-thread))

          :else
          (let [page-id (:current-page-id state)
                file-id (:current-file-id state)
                params  {:position position
                         :page-id page-id
                         :file-id file-id
                         :shape-id shape-id}]
            (rx/of (dcmt/create-draft params))))))))

(defn center-to-comment-thread
  [thread]
  (dm/assert!
   "expected valid comment thread"
   (dcmt/check-comment-thread! thread))

  (ptk/reify ::center-to-comment-thread
    ptk/UpdateEvent
    (update [_ state]
      (let [{:keys [position]} (dcmt/follow-layer state thread)]
        (update state :workspace-local
                (fn [{:keys [vbox zoom] :as local}]
                  (let [pw (/ 160 zoom)
                        ph (/ 160 zoom)
                        nw (- (/ (:width vbox) 2) pw)
                        nh (- (/ (:height vbox) 2) ph)
                        nx (- (:x position) nw)
                        ny (- (:y position) nh)]
                    (update local :vbox assoc :x nx :y ny))))))

    ptk/EffectEvent
    (effect [_ state _]
      (dwvw/maybe-sync-workspace-local-viewport! state))))

(defn- set-comment-thread
  "Stores the comment thread in the workspace state so its bubble re-renders."
  [thread]
  (ptk/reify ::set-comment-thread
    ptk/UpdateEvent
    (update [_ state]
      (assoc-in state [:comment-threads (:id thread)] thread))))

(defn- save-pin
  "Sends to the backend the position of the thread and its layer. Without the
  keys of the layer the backend detaches the thread."
  [thread]
  (->> (rp/cmd! :update-comment-thread-position
                (-> thread
                    (select-keys [:id :position :frame-id :shape-id :shape-offset :shape-name])
                    (d/without-nils)))
       (rx/ignore)))

(defn- update-pin
  "Stores the thread, of the current page, with its new pin."
  [thread]
  (ptk/reify ::update-pin
    ptk/WatchEvent
    (watch [it state _]
      ;; Record the position as a change so it joins the undo entry
      (let [set-position-changes
            (-> (pcb/empty-changes it)
                (pcb/with-page (dsh/lookup-page state))
                (pcb/set-comment-thread-position thread))]

        (rx/concat
         ;; Update the new position in the rendered thread, and commit the
         ;; change so the move is part of the undo entry
         (rx/of (set-comment-thread thread)
                (dwc/commit-changes set-position-changes))
         (->> (save-pin thread)
              (rx/catch #(rx/throw {:type :update-comment-thread-position}))))))))

(defn update-comment-thread-layer
  "Attaches the thread to the layer `shape-id`, leaving the pin in place."
  [thread shape-id]
  (ptk/reify ::update-comment-thread-layer
    ptk/WatchEvent
    (watch [_ state _]
      (rx/of (update-pin (clct/attach (dsh/lookup-page-objects state) thread shape-id))))))

(defn update-comment-thread-position
  ([thread [new-x new-y]]
   (update-comment-thread-position thread [new-x new-y] nil))

  ([thread [new-x new-y] frame-id]
   (dm/assert!
    "expected valid comment thread"
    (dcmt/check-comment-thread! thread))
   (ptk/reify ::update-comment-thread-position
     ptk/WatchEvent
     (watch [_ state _]
       (let [position (gpt/point new-x new-y)]
         (rx/of (update-pin (if (nil? frame-id)
                              (clct/move (dsh/lookup-page-objects state) thread position)
                              (assoc thread :position position)))))))))

(def ^:private undo-origins
  #{:app.main.data.workspace.undo/undo
    :app.main.data.workspace.undo/redo
    :app.main.data.workspace.undo/undo-to-index})

(defn- sync-comment-thread-position
  "Syncs the rendered thread and the backend for a comment position change."
  [{:keys [comment-thread-id position frame-id] :as change}]
  (let [pin (merge {:shape-id nil :shape-offset nil}
                   (select-keys change [:position :frame-id :shape-id :shape-offset]))]
    (ptk/reify ::sync-comment-thread-position
      ptk/UpdateEvent
      (update [_ state]
        (cond-> state
          (and position frame-id)
          (update-in [:comment-threads comment-thread-id]
                     (fn [thread]
                       (when (some? thread)
                         (dcmt/follow-layer state (-> (merge thread pin)
                                                      (cond-> (nil? (:shape-id pin))
                                                        (assoc :shape-name nil)))))))))

      ptk/WatchEvent
      (watch [_ state _]
        (if (and position frame-id)
          (->> (save-pin (or (dm/get-in state [:comment-threads comment-thread-id])
                             (assoc pin :id comment-thread-id)))
               (rx/catch #(rx/throw {:type :update-comment-thread-position})))
          (rx/empty))))))

(defn- restore-rolled-back-threads
  "After a rollback, puts the threads in `comment-thread-ids` back where the
  restored page data has them, in the rendered threads and the backend.
  Threads left on a frame the rollback removed (in `shape-ids`) move to the
  page root, as deleting the frame does."
  [{:keys [comment-thread-ids shape-ids]}]
  (ptk/reify ::restore-rolled-back-threads
    ptk/WatchEvent
    (watch [_ state _]
      (let [threads  (:comment-threads state)

            restored
            (into {}
                  (keep (fn [id]
                          (when-let [{:keys [page-id]} (get threads id)]
                            (when-let [pin (-> (dsh/lookup-page state page-id)
                                               (dm/get-in [:comment-thread-positions id]))]
                              [id (assoc pin :comment-thread-id id)]))))
                  comment-thread-ids)

            orphaned?
            (fn [{:keys [id page-id] :as thread}]
              (let [frame-id (or (dm/get-in restored [id :frame-id]) (:frame-id thread))]
                (and (contains? shape-ids frame-id)
                     (nil? (get (dsh/lookup-page-objects state page-id) frame-id)))))]

        (rx/concat
         (rx/from (map sync-comment-thread-position (vals restored)))
         (->> (vals threads)
              (filter orphaned?)
              (map dcmt/update-comment-thread-frame)
              (rx/from)))))))

(defn follow-comment-thread-layers
  "Moves the threads attached to a layer to where it is now. With `save?` it
  also sends them to the backend, a moment later."
  [save?]
  (let [moved (volatile! [])]
    (ptk/reify ::follow-comment-thread-layers
      ptk/UpdateEvent
      (update [_ state]
        (let [threads (into []
                            (comp (filter :shape-id)
                                  (keep (fn [thread]
                                          (let [thread' (dcmt/follow-layer state thread)]
                                            (when (not= thread thread')
                                              thread')))))
                            (vals (:comment-threads state)))]
          (vreset! moved threads)
          (reduce dcmt/store-thread state threads)))

      ptk/WatchEvent
      (watch [_ _ _]
        (if (and save? (seq @moved))
          (rx/of (ptk/data-event ::pins-moved (map :id @moved)))
          (rx/empty))))))

(defn- save-moved-pins
  "The saved position is only used when the layer is gone, and by the views
  without the file data, so a failure is not an error for the user."
  [thread-ids]
  (ptk/reify ::save-moved-pins
    ptk/WatchEvent
    (watch [_ state _]
      (->> (rx/from (distinct thread-ids))
           (rx/map #(dm/get-in state [:comment-threads %]))
           (rx/filter some?)
           (rx/merge-map (fn [thread]
                           (->> (save-pin thread)
                                (rx/catch (fn [cause]
                                            (log/warn :hint "unable to save the position of a comment thread"
                                                      :thread-id (str (:id thread))
                                                      :cause cause)
                                            (rx/empty))))))))))

(defn- layers-change
  "The event to run after `event` when it changes the layers, or nil."
  [event]
  (cond
    (dwc/commit? event)
    (follow-comment-thread-layers (= :local (:source @event)))

    (ptk/type? ::dps/rolled-back event)
    (follow-comment-thread-layers true)

    (ptk/type? ::dwc/remote-changes-applied event)
    (follow-comment-thread-layers false)))

(defn watch-comment-thread-position-changes
  "Syncs rendered threads and the backend when an undo/redo changes a comment
  position, when a rollback reverts a change of positions or frames, and when
  the layer of a thread changes."
  [stopper]
  (ptk/reify ::watch-comment-thread-position-changes
    ptk/WatchEvent
    (watch [_ _ stream]
      (->> (rx/merge
            (->> stream
                 (rx/filter dwc/commit?)
                 (rx/map deref)
                 (rx/filter #(contains? undo-origins (:origin %)))
                 (rx/mapcat (fn [commit]
                              (->> (:redo-changes commit)
                                   (filter #(= :set-comment-thread-position (:type %)))
                                   (rx/from))))
                 (rx/map sync-comment-thread-position))
            (->> stream
                 (rx/filter (ptk/type? ::dps/rolled-back))
                 (rx/map (comp restore-rolled-back-threads deref)))
            (->> stream
                 (rx/map layers-change)
                 (rx/filter some?))
            (let [moved-s (->> stream
                               (rx/filter (ptk/type? ::pins-moved))
                               (rx/map deref))]
              (->> moved-s
                   (rx/buffer-until (rx/debounce 500 moved-s))
                   (rx/map (comp save-moved-pins (partial mapcat identity))))))
           (rx/take-until stopper)))))

(defn- transform-preview
  "The shape as the drag in progress leaves it."
  [shape modifiers transform]
  (cond-> shape
    (some? modifiers) (gsh/transform-shape modifiers)
    (some? transform) (gsh/apply-transform transform)))

(defn frame-pin-transform
  "Matrix that moves a comment pinned inside `frame` as the frame is transformed,
   following its translation and rotation but not its resize scale."
  [frame modifiers transform]
  (when (and (some? frame) (or (some? modifiers) (some? transform)))
    (let [frame' (transform-preview frame modifiers transform)

          c   (gsh/shape->center frame)
          c'  (gsh/shape->center frame')
          tfi (or (:transform-inverse frame) (gmt/matrix))
          tf' (or (:transform frame') (gmt/matrix))
          sr  (:selrect frame)
          sr' (:selrect frame')
          d   (gpt/point (- (:x sr') (:x sr))
                         (- (:y sr') (:y sr)))]
      (-> (gmt/matrix)
          (gmt/translate! c')
          (gmt/multiply! tf')
          (gmt/translate! (gpt/negate c'))
          (gmt/translate! d)
          (gmt/translate! c)
          (gmt/multiply! tfi)
          (gmt/translate! (gpt/negate c))))))

(defn thread-pin-transform
  "Matrix that moves the pin of a thread as its layer, or its frame when it
  has none, is transformed."
  [objects {:keys [shape-id shape-offset frame-id]} modifiers wasm-modifiers]
  (let [shape     (when (and shape-id shape-offset) (get objects shape-id))
        target-id (if (some? shape) shape-id frame-id)
        modifiers (dm/get-in modifiers [target-id :modifiers])
        transform (get wasm-modifiers target-id)]
    (cond
      (nil? shape)
      (frame-pin-transform (get objects frame-id) modifiers transform)

      (or (some? modifiers) (some? transform))
      (gmt/translate-matrix
       (gpt/subtract (clct/offset->point (transform-preview shape modifiers transform) shape-offset)
                     (clct/offset->point shape shape-offset))))))

;; Move comment threads that are inside a frame when that frame is moved"

(defn- move-frame-comment-threads
  [ids transforms]
  (assert (sm/check-coll-of-uuid ids))

  (ptk/reify ::move-frame-comment-threads
    ptk/WatchEvent
    (watch [_ state _]
      (let [page       (dsh/lookup-page state)
            objects    (get page :objects)

            is-frame?  (fn [id] (= :frame (get-in objects [id :type])))
            frame-ids? (into #{} (filter is-frame?) ids)

            threads-position-map
            (get page :comment-thread-positions)

            object-modifiers (:workspace-modifiers state)

            build-move-event
            (fn [comment-thread]
              (let [frame-id  (:frame-id comment-thread)
                    frame     (get objects frame-id)
                    modifiers (get-in object-modifiers [frame-id :modifiers])
                    transform (get transforms frame-id)

                    matrix    (frame-pin-transform frame modifiers transform)

                    position  (get-in threads-position-map [(:id comment-thread) :position])
                    position' (cond-> position
                                (some? matrix)
                                (gpt/transform matrix))]
                (update-comment-thread-position comment-thread [(:x position') (:y position')] frame-id)))]

        (->> (:comment-threads state)
             (vals)
             ;; Those on a layer follow it (`follow-comment-thread-layers`)
             (remove #(contains? objects (:shape-id %)))
             (map #(assoc % :position (get-in threads-position-map [(:id %) :position])))
             (map #(assoc % :frame-id (get-in threads-position-map [(:id %) :frame-id])))
             (filter (comp frame-ids? :frame-id))
             (map build-move-event)
             (rx/from))))))

(defmethod ptk/resolve ::move-frame-comment-threads
  [_ ids-or-transforms]
  (when (d/not-empty? ids-or-transforms)
    (move-frame-comment-threads
     (if (map? ids-or-transforms) (keys ids-or-transforms) ids-or-transforms)
     (when (map? ids-or-transforms) ids-or-transforms))))

(defn overlap-bubbles?
  "Detect if two bubbles overlap"
  [zoom thread-1 thread-2]
  (let [distance         (gpt/distance (:position thread-1) (:position thread-2))
        distance-zoom    (* distance zoom)
        distance-overlap 32]
    (< distance-zoom distance-overlap)))

(defn group-bubbles
  "Group bubbles into vectors by proximity: each group holds threads whose
   bubbles overlap at the given `zoom`."
  [zoom circles]
  (letfn [(overlaps-group? [current group]
            (some #(overlap-bubbles? zoom current %) group))

          (find-overlapping-group [groups current]
            (some #(when (overlaps-group? current %) %) groups))

          (add-to-group [groups target current]
            (map #(if (= % target) (cons current %) %) groups))

          (assign [groups current]
            (if-let [group (find-overlapping-group groups current)]
              (add-to-group groups group current)
              (cons [current] groups)))]
    (reduce assign [] circles)))

(defn- calculate-zoom-scale-to-ungroup-current-bubble
  "Calculate the minimum zoom scale needed to keep the current bubble ungrouped from the rest"
  [zoom thread threads]
  (let [threads-rest    (filterv #(not= (:id %) (:id thread)) threads)
        zoom-scale-step 1.75]
    (if (some #(overlap-bubbles? zoom thread %) threads-rest)
      (calculate-zoom-scale-to-ungroup-current-bubble (* zoom zoom-scale-step) thread threads)
      zoom)))

(defn set-zoom-to-separate-grouped-bubbles
  [thread]
  (dm/assert!
   "zoom-to-separate-bubbles"
   (dcmt/check-comment-thread! thread))
  (ptk/reify ::set-zoom-to-separate-grouped-bubbles
    ptk/WatchEvent
    (watch [_ state _]
      (let [local        (:workspace-local state)
            zoom         (:zoom local)
            page-id      (:page-id thread)

            threads-map  (:comment-threads state)
            threads-all  (vals threads-map)
            threads      (filterv #(= (:page-id %) page-id) threads-all)

            updated-zoom (calculate-zoom-scale-to-ungroup-current-bubble zoom thread threads)
            scale-zoom   (/ updated-zoom zoom)]

        (rx/of (dwz/set-zoom scale-zoom))))))

(defn navigate-to-comment-from-dashboard
  [thread]
  (dm/assert!
   "expected valid comment thread"
   (dcmt/check-comment-thread! thread))
  (ptk/reify ::navigate-to-comment-from-dashboard
    ptk/WatchEvent
    (watch [_ _ stream]
      (rx/merge
       (rx/of (dcm/go-to-workspace :file-id (:file-id thread)
                                   :page-id (:page-id thread)))

       (->> stream
            (rx/filter (ptk/type? :app.main.data.workspace/workspace-initialized))
            (rx/observe-on :async)
            (rx/take 1)
            (rx/mapcat #(rx/of (dwd/select-for-drawing :comments)
                               (set-zoom-to-separate-grouped-bubbles thread)
                               (center-to-comment-thread thread)
                               (with-meta (dcmt/open-thread thread)
                                 {::ev/origin "workspace"}))))))))

(defn navigate-to-comment
  [thread]
  (ptk/reify ::navigate-to-comment
    ptk/WatchEvent
    (watch [_ state _]
      (rx/concat
       (if (some? thread)
         (rx/of
          (rt/nav :workspace
                  (-> (rt/get-params state)
                      (assoc :page-id (:page-id thread))
                      (dissoc :comment-id))
                  {::rt/replace true}))
         (rx/empty))
       (->> (rx/of
             (dwd/select-for-drawing :comments)
             ;; Center on the comment (no zoom) and open its thread.
             (center-to-comment-thread thread)
             (with-meta (dcmt/open-thread thread) {::ev/origin "workspace"}))
            (rx/observe-on :async))))))

(defn navigate-to-comment-id
  [thread-id]
  (ptk/reify ::navigate-to-comment-id
    ptk/WatchEvent
    (watch [_ state _]
      (if-let [file-id (:current-file-id state)]
        (->> (rp/cmd! :get-comment-threads {:file-id file-id})
             (rx/map #(d/seek (fn [{:keys [id]}] (= thread-id id)) %))
             (rx/map navigate-to-comment))
        (rx/empty)))))
