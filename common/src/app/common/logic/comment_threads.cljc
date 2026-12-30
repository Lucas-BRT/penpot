;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.common.logic.comment-threads
  "A comment thread can be attached to a layer: `:shape-id` names it and
  `:shape-offset` is the place of the pin inside it, as a fraction of its
  width and height. The `:position` of an attached thread follows the layer,
  and is the last one it had when the layer is gone. `:shape-name` is the
  name of the layer, kept for the views without the file data."
  (:require
   [app.common.data :as d]
   [app.common.data.macros :as dm]
   [app.common.files.helpers :as cfh]
   [app.common.geom.matrix :as gmt]
   [app.common.geom.point :as gpt]
   [app.common.geom.shapes :as gsh]
   [app.common.types.component :as ctk]
   [app.common.types.shape-tree :as ctst]
   [app.common.uuid :as uuid]))

;; --- Geometry

(defn point->offset
  "The place of `point` inside `shape`, as a fraction of its size along its
  own axes."
  [{:keys [selrect transform-inverse] :as shape} point]
  (let [local (gpt/transform point (gmt/transform-in (gsh/shape->center shape)
                                                     (or transform-inverse (gmt/matrix))))]
    (gpt/point (/ (- (:x local) (:x selrect)) (max 0.01 (:width selrect)))
               (/ (- (:y local) (:y selrect)) (max 0.01 (:height selrect))))))

(defn offset->point
  "The point of the page at the place `offset` inside `shape`."
  [{:keys [selrect transform] :as shape} offset]
  (-> (gpt/point (+ (:x selrect) (* (:x offset) (max 0.01 (:width selrect))))
                 (+ (:y selrect) (* (:y offset) (max 0.01 (:height selrect)))))
      (gpt/transform (gmt/transform-in (gsh/shape->center shape)
                                       (or transform (gmt/matrix))))))

;; --- Layers under a point

(defn- hit?
  "True when `point` is over the visible part of the shape `id`. A group is
  hit only where one of its children is."
  [objects point id]
  (let [shape     (get objects id)
        children? #(boolean (some (partial hit? objects point) (:shapes shape)))]
    (cond
      (or (nil? shape) (:hidden shape) (:blocked shape))
      false

      (cfh/mask-shape? shape)
      (hit? objects point (first (:shapes shape)))

      (cfh/group-shape? shape)
      (children?)

      (cfh/frame-shape? shape)
      (or (gsh/has-point? shape point)
          (and (:show-content shape) (children?)))

      :else
      (gsh/has-point? shape point))))

(defn layer-below
  "The id of the child of `id` on top at `point`, or nil."
  [objects id point]
  (->> (dm/get-in objects [id :shapes])
       (filter (partial hit? objects point))
       (remove (partial cfh/svg-raw-shape? objects))
       (ctst/sort-z-index objects)
       (first)))

(defn layer-above
  "The id of the parent of the layer `id`, or nil for a layer of the page."
  [objects id]
  (let [parent-id (dm/get-in objects [id :parent-id])]
    (when (and (some? parent-id) (not= parent-id uuid/zero))
      parent-id)))

(defn- open-board?
  "True for a board of the page that a click goes through to its content."
  [objects id]
  (let [shape (get objects id)]
    (and (cfh/root-frame? shape)
         (d/not-empty? (:shapes shape))
         (not (ctk/instance-head? shape))
         (not (ctk/main-instance? shape)))))

(defn layer-at
  "The id of the layer that a click at `point` marks, or nil: the outermost
  one inside its board, or the innermost one with `deepest?`. With `root-id`
  only the layers inside it count."
  [objects point {:keys [root-id deepest?]}]
  (let [top   (when (nil? root-id) (layer-below objects uuid/zero point))
        layer (cond
                (some? root-id)
                (layer-below objects root-id point)

                (open-board? objects top)
                (or (layer-below objects top point)
                    (when deepest? top))

                :else
                top)]
    (if (and deepest? (some? layer))
      (->> (iterate #(layer-below objects % point) layer)
           (take-while some?)
           (last))
      layer)))

;; --- Threads

(defn attach
  "Attaches the thread to the layer `shape-id` at its current position. A
  layer that does not exist, the root of the page, or nil, leaves it without
  one."
  [objects {:keys [position] :as thread} shape-id]
  (if-let [shape (when (not= shape-id uuid/zero) (get objects shape-id))]
    (assoc thread
           :shape-id shape-id
           :shape-offset (point->offset shape position)
           :shape-name (:name shape)
           :frame-id (if (cfh/frame-shape? shape) shape-id (:frame-id shape)))
    (assoc thread :shape-id nil :shape-offset nil :shape-name nil)))

(defn move
  "Moves the thread to `position`. It stays on its layer when the position is
  still over it; otherwise it takes the layer that a click there marks."
  [objects {:keys [shape-id] :as thread} position]
  (attach objects
          (assoc thread
                 :position position
                 :frame-id (ctst/get-frame-id-by-position objects position))
          (if (and (some? shape-id) (hit? objects position shape-id))
            shape-id
            (layer-at objects position nil))))

(defn follow-layer
  "The thread where its layer is now. When the layer is gone the thread
  keeps its last position, and its link in case the layer comes back."
  [objects {:keys [shape-id shape-offset frame-id position] :as thread}]
  (if (or (nil? shape-id) (empty? objects))
    thread
    (if-let [shape (get objects shape-id)]
      (cond-> (assoc thread
                     :shape-name (:name shape)
                     :frame-id (if (cfh/frame-shape? shape) shape-id (:frame-id shape)))
        (some? shape-offset)
        (assoc :position (offset->point shape shape-offset)))
      (cond-> (assoc thread :shape-name nil)
        (not (contains? objects frame-id))
        (assoc :frame-id (ctst/get-frame-id-by-position objects position))))))
