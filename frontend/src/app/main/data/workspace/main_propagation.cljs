;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.main.data.workspace.main-propagation
  "Sync of the copies of a component main in the same commit as an edit
  inside that main, and the layout and thumbnail work that follows it."
  (:require
   [app.common.files.helpers :as cfh]
   [app.common.logic.libraries :as cll]
   [app.common.types.component :as ctk]
   [app.common.types.pages-list :as ctpl]
   [app.common.uuid :as uuid]
   [app.main.data.changes :as dch]
   [app.main.data.helpers :as dsh]
   [app.main.data.workspace.reflow :as wrf]
   [app.main.data.workspace.thumbnails :as dwt]
   [beicon.v2.core :as rx]
   [potok.v2.core :as ptk]))

(defn commit-with-follow-up
  "Dispatches follow-up work only after the edit is applied and published."
  ([changes follow-up]
   (commit-with-follow-up changes follow-up rx/empty))
  ([changes follow-up refused]
   (ptk/reify ::commit-with-follow-up
     ptk/WatchEvent
     (watch [_ state stream]
       (let [applied (volatile! nil)
             changes (assoc changes ::dch/on-committed #(vreset! applied %))]
         (rx/concat
          (ptk/watch (dch/commit-changes changes) state stream)
          (rx/defer (fn []
                      (if-let [commit @applied]
                        (follow-up commit)
                        (refused))))))))))

(defn layout-update
  "Creates a layout signal for an admitted commit's destination. Keep the
  local undo origin separate from the revision's causal group."
  [commit options]
  (let [group  (:undo-group commit)
        origin (or (::dch/undo-origin commit)
                   (when (and (:save-undo? commit)
                              (seq (:undo-changes commit))
                              (not (::dch/mixed-undo-origins commit)))
                     group))]
    (ptk/data-event :layout/update
                    (-> (cond-> {:revision-undo-group (get commit :revision-undo-group group)}
                          (some? origin)
                          (assoc ::dch/undo-origin origin))
                        (merge options)
                        (assoc :file-id (:file-id commit)
                               ::dch/derived-from (::dch/context commit))))))

(defn sync-file-pending-ids
  [file-id changes]
  ;; Track the file and every changed page object.
  (into #{file-id}
        (comp
         (filter :page-id)
         (keep :id)
         (remove uuid/zero?))
        (:redo-changes changes)))

(defn clear-frame-thumbnails
  "Clears the thumbnail of each frame in `updated-frames` and of its parent
  frame, deduplicated and skipping the page root."
  [file-id updated-frames]
  (let [targets (persistent!
                 (reduce (fn [acc shape]
                           (let [page-id  (:page-id shape)
                                 shape-id (:id shape)
                                 frame-id (:frame-id shape)]
                             (cond-> acc
                               (and page-id shape-id (not= shape-id uuid/zero))
                               (conj! [page-id shape-id])
                               (and page-id frame-id (not= frame-id uuid/zero))
                               (conj! [page-id frame-id]))))
                         (transient #{})
                         updated-frames))]
    (if (empty? targets)
      (rx/empty)
      (rx/from
       (map (fn [[page-id frame-id]]
              (dwt/clear-thumbnail file-id page-id frame-id "frame"))
            targets)))))

(defn- change-frame-seed-ids
  [{:keys [type id parent-id shapes operations]}]
  (case type
    :mod-obj
    (when (some (fn [{op-type :type :keys [attr]}]
                  (and (= op-type :set)
                       (contains? ctk/sync-attrs attr)))
                operations)
      [id])

    :mov-objects
    (cons parent-id shapes)

    :add-obj
    [parent-id]

    :del-obj
    [id]

    nil))

(defn changed-frames
  "The frames (as lightweight `{:id :page-id :frame-id}` maps, deduplicated
  and excluding the page root) that `changes` modify. Frames are looked up in
  `file-data`, the data before `changes`."
  [file-data changes]
  (let [^js seen-by-page (js/Map.)
        ^js frames       #js []]
    (doseq [{:keys [page-id] :as change} (:redo-changes changes)
            :when page-id
            :let [seeds (change-frame-seed-ids change)]
            :when (seq seeds)
            :let [objects (:objects (ctpl/get-page file-data page-id))
                  ^js seen (or (.get seen-by-page page-id)
                               (let [s (js/Set.)]
                                 (.set seen-by-page page-id s)
                                 s))]]
      (doseq [seed-id seeds]
        (loop [id seed-id]
          (when (and (some? id) (not (.has seen id)))
            (.add seen id)
            (when (not= id uuid/zero)
              (when-let [shape (get objects id)]
                (when (cfh/frame-shape? shape)
                  (.push frames {:id       id
                                 :page-id  page-id
                                 :frame-id (:frame-id shape)}))
                (recur (:parent-id shape))))))))
    (vec frames)))

(defn- other-pages-sync-events
  "Layout of the `frames` of the pages other than `page-id`, and thumbnail
  clears for all of them, as a library sync does. `changes` are the ones that
  modify the frames. Tracked as pending work so the save waits for that
  layout."
  [commit frames changes page-id]
  (let [file-id        (:file-id commit)
        pending-ids    (sync-file-pending-ids file-id changes)
        layout-events  (->> (group-by :page-id frames)
                            (remove #(= page-id (key %)))
                            (map (fn [[other-page-id other-frames]]
                                   (layout-update commit
                                                  {:page-id other-page-id
                                                   :ids (mapv :id other-frames)}))))]
    (wrf/with-pending :sync-file pending-ids
      (rx/concat (rx/from layout-events)
                 (clear-frame-thumbnails file-id frames)))))

(defn propagate-main-changes
  "Adds to `changes` the sync of the copies of the mains it modifies.
  Returns a map with the propagated `:changes`, the `:layout-ids` of the
  synced frames on `page-id` to lay out, and a `:follow-up` function
  taking the admitted commit and returning the layout and thumbnail work
  for the other pages."
  [state changes page-id]
  (let [file-id        (:current-file-id state)
        libraries      (dsh/lookup-libraries state)
        edit-count     (count (:redo-changes changes))
        changes        (cll/generate-main-propagation changes file-id libraries)
        synced-changes (update changes :redo-changes #(into [] (drop edit-count) %))
        frames         (changed-frames (dsh/lookup-file-data state file-id) synced-changes)]
    {:changes    changes
     :layout-ids (into [] (comp (filter #(= (:page-id %) page-id)) (map :id)) frames)
     :follow-up  (if (empty? (:redo-changes synced-changes))
                   (fn [_] (rx/empty))
                   #(other-pages-sync-events % frames synced-changes page-id))}))
