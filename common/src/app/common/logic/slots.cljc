;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.common.logic.slots
  "Slots: areas of a component that hold other content in each copy.

  A board of a main marked with `:component-slot` is a slot in its copies.
  What a copy has in a slot is inside one board, `:slot-content`, the last
  child of the slot. It has no main, so a sync leaves it as it is, and the
  shapes under it are as if they were outside the copy: plain shapes, and
  copies that are roots. The content the slot has in the main is hidden
  meanwhile, as an override of the copy.

  In a component that holds such a copy the content is part of its main, and
  its own copies get it with a `:shape-ref`, as any other shape."
  (:require
   [app.common.data :as d]
   [app.common.files.changes-builder :as pcb]
   [app.common.files.helpers :as cfh]
   [app.common.types.component :as ctk]
   [app.common.types.container :as ctn]
   [app.common.types.shape :as cts]
   [app.common.types.shape.layout :as ctl]
   [app.common.uuid :as uuid]))

(def ^:private flow-attrs
  "What the content takes from the layout of its slot. The padding stays in
  the slot, around the content."
  [:layout :layout-flex-dir :layout-gap-type :layout-gap :layout-align-items
   :layout-justify-content :layout-align-content :layout-wrap-type])

(def ^:private flow-tokens
  [:row-gap :column-gap])

(def ^:private geometry-attrs
  [:x :y :width :height :selrect :points :rotation :flip-x :flip-y
   :transform :transform-inverse])

(defn- follow-slot
  "`content` with the flow of `slot`, filling it."
  [content slot]
  (let [flex?  (ctl/flex-layout? slot)
        tokens (when flex? (not-empty (select-keys (:applied-tokens slot) flow-tokens)))]
    (cond-> (apply dissoc content :applied-tokens :layout-item-absolute flow-attrs)
      :always
      (assoc :constraints-h :leftright
             :constraints-v :topbottom)

      flex?
      (-> (merge (select-keys slot flow-attrs))
          (assoc :layout-padding-type :simple
                 :layout-padding {:p1 0 :p2 0 :p3 0 :p4 0}
                 :layout-item-h-sizing (if (ctl/auto-width? slot) :auto :fill)
                 :layout-item-v-sizing (if (ctl/auto-height? slot) :auto :fill)))

      (some? tokens)
      (assoc :applied-tokens tokens)

      ;; it covers the whole grid
      (ctl/grid-layout? slot)
      (assoc :layout-item-absolute true))))

(defn- make-content
  [slot]
  (-> (cts/setup-shape {:type :frame
                        :name "Slot content"
                        :x (:x slot)
                        :y (:y slot)
                        :width (:width slot)
                        :height (:height slot)})
      (merge (select-keys slot geometry-attrs))
      (assoc :id (uuid/next)
             :parent-id (:id slot)
             :frame-id (:id slot)
             :slot-content true
             :fills []
             :strokes []
             :show-content true
             :hide-in-viewer true
             :shapes [])
      (follow-slot slot)))

(defn generate-hide-default
  "Hide what the main has in the slot `slot-id`, as overrides of the copy."
  [changes slot-id]
  (let [objects (pcb/get-objects changes)]
    (pcb/update-shapes changes
                       (into []
                             (comp (map (d/getf objects))
                                   (remove ctk/slot-content?)
                                   (remove :hidden)
                                   (map :id))
                             (:shapes (get objects slot-id)))
                       #(-> %
                            (assoc :hidden true)
                            (update :touched ctk/set-touched-group :visibility-group))
                       {:ignore-touched true})))

(defn generate-show-default
  "Show again what the main has in the slot `slot-id`."
  [changes slot-id]
  (let [objects (pcb/get-objects changes)]
    (pcb/update-shapes changes
                       (into []
                             (comp (map (d/getf objects))
                                   (filter #(and (:hidden %)
                                                 (ctk/touched-group? % :visibility-group)))
                                   (map :id))
                             (:shapes (get objects slot-id)))
                       #(-> %
                            (dissoc :hidden)
                            (update :touched disj :visibility-group))
                       {:ignore-touched true})))

(defn generate-follow-slot
  "Give the content `content-id` the flow its slot has now."
  [changes content-id]
  (pcb/update-shapes changes [content-id]
                     (fn [content objects]
                       (follow-slot content (get objects (:parent-id content))))
                     {:with-objects? true}))

(defn generate-fill
  "Leave the slot `slot-id` of a copy ready to hold other content. Returns
  the changes and the id of the board to add it to."
  [changes slot-id]
  (let [objects (pcb/get-objects changes)
        slot    (get objects slot-id)]
    (if-let [content (ctn/get-slot-content objects slot)]
      [changes (:id content)]
      (let [content (make-content slot)]
        [(-> changes
             (generate-hide-default slot-id)
             (pcb/add-object content {:index (count (:shapes slot)) :ignore-touched true}))
         (:id content)]))))

(defn slot-to-fill
  "Id of the slot of a copy that a selection of the shape `id` refers to: the
  shape itself, or the slot whose content it is. Nil when it is none."
  [objects id]
  (let [shape (get objects id)]
    (cond
      (ctn/component-slot? shape) id
      (ctk/slot-content? shape)   (:parent-id shape))))

;; --- Swap

(defn- slot-path
  [objects root-id slot-id]
  (->> (cfh/get-parents-with-self objects slot-id)
       (take-while #(not= root-id (:id %)))
       (mapv :name)))

(defn contents-to-carry
  "The contents of the slots of the copy `shape`, with the path of their
  slot, that a swap takes to the new copy. `kept?` tells the ids of the
  shapes the swap already keeps with what they hold."
  [objects shape kept?]
  (letfn [(collect [result id]
            (let [child (get objects id)]
              (cond
                (kept? id)
                result

                (ctk/slot-content? child)
                (conj result {:content child
                              :slot (get objects (:parent-id child))
                              :path (slot-path objects (:id shape) (:parent-id child))})

                :else
                (reduce collect result (:shapes child)))))]
    (reduce collect [] (:shapes shape))))

(defn find-slots
  "The slots of the copy `shape-id`, by their path."
  [objects shape-id]
  (into {}
        (comp (map (d/getf objects))
              (filter ctn/component-slot?)
              (map (fn [slot] [(slot-path objects shape-id (:id slot)) slot])))
        ;; the first one wins
        (reverse (cfh/get-children-ids objects shape-id))))
