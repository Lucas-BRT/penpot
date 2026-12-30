;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.comment-threads-test
  (:require
   [app.common.geom.point :as gpt]
   [app.common.geom.shapes :as gsh]
   [app.common.logic.comment-threads :as clct]
   [app.common.math :as mth]
   [app.common.test-helpers.compositions :as tho]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.types.modifiers :as ctm]
   [app.common.uuid :as uuid]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

;; ---- Setup

;; A page board at 0,0 of 200x200 with a card board at 20,20 of 100x100, a
;; group with an icon at 40,40 of 20x20 inside it, and a line at 150,150.
(defn- setup-objects
  []
  (-> (thf/sample-file :file1)
      (tho/add-frame :board :x 0 :y 0 :width 200 :height 200)
      (tho/add-frame :card :parent-label :board :x 20 :y 20 :width 100 :height 100)
      (tho/add-group :group :parent-label :card)
      (ths/add-sample-shape :icon :type :rect :parent-label :group
                            :name "Icon" :x 40 :y 40 :width 20 :height 20)
      (ths/add-sample-shape :line :type :rect :parent-label :board
                            :name "Line" :x 150 :y 150 :width 40 :height 2)
      (thf/current-page)
      (:objects)))

(defn- layer-at
  [objects x y & {:as options}]
  (clct/layer-at objects (gpt/point x y) options))

(defn- thread-at
  [x y]
  {:id (uuid/next) :position (gpt/point x y) :frame-id uuid/zero})

(defn- resize
  [shape sx sy]
  (gsh/transform-shape shape (ctm/resize-modifiers (gpt/point sx sy) (gpt/point (:x shape) (:y shape)))))

(defn- close?
  [x y point]
  (and (mth/close? x (:x point)) (mth/close? y (:y point))))

;; ---- Layer of a click

(t/deftest click-marks-the-outermost-layer-inside-the-board
  (let [objects (setup-objects)]
    (t/is (= (thi/id :card) (layer-at objects 50 50)))))

(t/deftest click-with-the-modifier-marks-the-innermost-layer
  (let [objects (setup-objects)]
    (t/is (= (thi/id :icon) (layer-at objects 50 50 {:deepest? true})))))

(t/deftest click-on-the-empty-area-of-a-board-with-content-marks-nothing
  (t/is (nil? (layer-at (setup-objects) 180 20))))

(t/deftest click-outside-the-boards-marks-nothing
  (t/is (nil? (layer-at (setup-objects) 500 500))))

(t/deftest click-skips-hidden-layers
  (let [objects (assoc-in (setup-objects) [(thi/id :card) :hidden] true)]
    (t/is (nil? (layer-at objects 50 50)))))

(t/deftest click-inside-a-root-marks-only-its-layers
  (let [objects (setup-objects)]
    (t/is (= (thi/id :group) (layer-at objects 50 50 {:root-id (thi/id :card)})))))

;; ---- Levels

(t/deftest layer-above-ends-at-the-board-of-the-page
  (let [objects (setup-objects)]
    (t/is (= (thi/id :card) (clct/layer-above objects (thi/id :group))))
    (t/is (= (thi/id :board) (clct/layer-above objects (thi/id :card))))
    (t/is (nil? (clct/layer-above objects (thi/id :board))))))

(t/deftest layer-below-is-the-child-under-the-point
  (let [objects (setup-objects)]
    (t/is (= (thi/id :group) (clct/layer-below objects (thi/id :card) (gpt/point 50 50))))
    (t/is (nil? (clct/layer-below objects (thi/id :card) (gpt/point 25 25))))))

;; ---- Pins

(t/deftest attached-thread-keeps-its-position
  (let [objects (setup-objects)
        thread  (clct/attach objects (thread-at 50 45) (thi/id :icon))]
    (t/is (= (gpt/point 0.5 0.25) (:shape-offset thread)))
    (t/is (= "Icon" (:shape-name thread)))
    (t/is (= (thi/id :card) (:frame-id thread)))
    (t/is (close? 50 45 (:position (clct/follow-layer objects thread))))))

(t/deftest thread-follows-a-moved-layer
  (let [objects (setup-objects)
        thread  (clct/attach objects (thread-at 50 45) (thi/id :icon))
        objects (update objects (thi/id :icon) gsh/move (gpt/point 100 10))]
    (t/is (close? 150 55 (:position (clct/follow-layer objects thread))))))

(t/deftest thread-follows-a-resized-layer
  (let [objects (setup-objects)
        thread  (clct/attach objects (thread-at 50 45) (thi/id :icon))
        objects (update objects (thi/id :icon) resize 2 4)]
    (t/is (close? 60 60 (:position (clct/follow-layer objects thread))))))

(t/deftest thread-follows-a-rotated-layer
  (let [objects (setup-objects)
        thread  (clct/attach objects (thread-at 60 50) (thi/id :icon))
        objects (update objects (thi/id :icon)
                        #(gsh/transform-shape % (ctm/rotation-modifiers % (gsh/shape->center %) 90)))]
    (t/is (close? 50 60 (:position (clct/follow-layer objects thread))))))

(t/deftest thread-on-a-rotated-layer-keeps-its-position
  (let [objects (update (setup-objects) (thi/id :icon)
                        #(gsh/transform-shape % (ctm/rotation-modifiers % (gsh/shape->center %) 30)))
        thread  (clct/attach objects (thread-at 52 47) (thi/id :icon))]
    (t/is (close? 52 47 (:position (clct/follow-layer objects thread))))))

(t/deftest thread-takes-the-board-its-layer-moved-to
  (let [objects (setup-objects)
        thread  (clct/attach objects (thread-at 155 151) (thi/id :line))
        objects (assoc-in objects [(thi/id :line) :frame-id] (thi/id :card))]
    (t/is (= (thi/id :card) (:frame-id (clct/follow-layer objects thread))))))

(t/deftest thread-of-a-removed-layer-keeps-its-position-and-its-link
  (let [objects (setup-objects)
        thread  (clct/attach objects (thread-at 50 45) (thi/id :icon))
        thread  (clct/follow-layer (dissoc objects (thi/id :icon)) thread)]
    (t/is (= (gpt/point 50 45) (:position thread)))
    (t/is (= (thi/id :card) (:frame-id thread)))
    (t/is (nil? (:shape-name thread)))
    (t/testing "and the layer takes it back when it returns"
      (let [objects (update objects (thi/id :icon) gsh/move (gpt/point 10 0))
            thread  (clct/follow-layer objects thread)]
        (t/is (close? 60 45 (:position thread)))
        (t/is (= "Icon" (:shape-name thread)))))))

(t/deftest thread-of-a-removed-board-goes-to-the-board-behind
  (let [objects (setup-objects)
        thread  (clct/attach objects (thread-at 25 25) (thi/id :card))
        objects (-> (dissoc objects (thi/id :card) (thi/id :group) (thi/id :icon))
                    (assoc-in [(thi/id :board) :shapes] [(thi/id :line)]))]
    (t/is (= (thi/id :card) (:frame-id thread)))
    (t/is (= (thi/id :board) (:frame-id (clct/follow-layer objects thread))))))

(t/deftest thread-without-a-layer-does-not-change
  (let [thread (thread-at 50 45)]
    (t/is (= thread (clct/follow-layer (setup-objects) thread)))))

(t/deftest moving-a-pin-inside-its-layer-keeps-the-layer
  (let [objects (setup-objects)
        thread  (clct/attach objects (thread-at 50 45) (thi/id :icon))
        thread  (clct/move objects thread (gpt/point 45 45))]
    (t/is (= (thi/id :icon) (:shape-id thread)))
    (t/is (= (gpt/point 0.25 0.25) (:shape-offset thread)))))

(t/deftest moving-a-pin-to-another-layer-takes-it
  (let [objects (setup-objects)
        thread  (clct/attach objects (thread-at 50 45) (thi/id :icon))
        thread  (clct/move objects thread (gpt/point 160 151))]
    (t/is (= (thi/id :line) (:shape-id thread)))
    (t/is (= (thi/id :board) (:frame-id thread)))))

(t/deftest moving-a-pin-off-the-layers-detaches-it
  (let [objects (setup-objects)
        thread  (clct/attach objects (thread-at 50 45) (thi/id :icon))
        thread  (clct/move objects thread (gpt/point 180 20))]
    (t/is (nil? (:shape-id thread)))
    (t/is (= (thi/id :board) (:frame-id thread)))))

(t/deftest the-root-of-the-page-is-not-a-layer
  (let [thread (clct/attach (setup-objects) (thread-at 50 50) uuid/zero)]
    (t/is (nil? (:shape-id thread)))
    (t/is (nil? (:shape-offset thread)))))
