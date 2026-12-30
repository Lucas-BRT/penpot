;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.ui.comment-layer-test
  "The box of a comment names the layer it marks and has two buttons to go one
  level up or down, and the viewer shows the threads of the layers of a board.
  The document comes from jsdom since the runner has no DOM."
  (:require
   ["jsdom" :refer [JSDOM]]
   ["react-dom" :as rd]
   ["react-dom/client" :as rdc]
   [app.common.geom.point :as gpt]
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.uuid :as uuid]
   [app.main.ui.comments :as cmt]
   [app.main.ui.viewer.comments :as vc]
   [app.util.globals :as globals]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.async :as async]
   [frontend-tests.helpers.mock :as mock]
   [rumext.v2 :as mf]))

(t/use-fixtures :each {:before cthi/reset-idmap!})

;; A board with a card, and two icons at the same place inside it.
(defn- setup-page
  []
  (-> (cthf/sample-file :file1)
      (ctho/add-frame :board :name "Board" :x 0 :y 0 :width 200 :height 200)
      (ctho/add-frame :card :parent-label :board :name "Card" :x 20 :y 20 :width 100 :height 100)
      (cths/add-sample-shape :below :type :rect :parent-label :card :name "Below"
                             :x 40 :y 40 :width 20 :height 20)
      (cths/add-sample-shape :above :type :rect :parent-label :card :name "Above"
                             :x 40 :y 40 :width 20 :height 20)
      (cthf/current-page)))

(defn- ^:async with-layer
  "Mounts `comment-layer*` for a thread on the layer `label`, and calls
  `test-fn` with the container. A change of level renders it again. Without
  `editable?` it has no buttons."
  [label editable? test-fn]
  (let [objects   (:objects (setup-page))
        window    (.-window (JSDOM. "<!doctype html><div id=\"root\"></div>"))
        document  (.-document window)
        container (.getElementById document "root")
        root      (rdc/createRoot container)
        prev-win  (.-window js/globalThis)
        prev-doc  (.-document js/globalThis)]
    (letfn [(render [shape-id]
              (.render root (mf/element cmt/comment-layer*
                                        #js {:thread {:position (gpt/point 50 50) :shape-id shape-id}
                                             :objects objects
                                             :onChange (when editable? render)})))]
      (set! (.-window js/globalThis) window)
      (set! (.-document js/globalThis) document)
      (try
        (await
         (mock/with-mocks* {globals/document document globals/window window}
           (rd/flushSync #(render (cthi/id label)))
           (await (test-fn container))
           (rd/flushSync #(.unmount root))
           (await (async/settle))))
        (finally
          (.close window)
          (set! (.-window js/globalThis) prev-win)
          (set! (.-document js/globalThis) prev-doc))))))

(defn- layer-name
  [container]
  (some-> (.querySelector container "[aria-live]") (.-textContent)))

(defn- buttons
  "The buttons to go one level up and down."
  [container]
  (vec (array-seq (.querySelectorAll container "button"))))

(defn- disabled?
  [button]
  (= "true" (.getAttribute button "aria-disabled")))

(t/deftest ^:async the-buttons-go-up-and-return-to-the-same-layer
  (await
   (with-layer :below true
     (^:async fn [container]
       (let [[up down] (buttons container)]
         (t/is (= "Below" (layer-name container)))
         (t/is (disabled? down))

         (rd/flushSync #(.click up))
         (t/is (= "Card" (layer-name container)))
         (rd/flushSync #(.click up))
         (t/is (= "Board" (layer-name container)))
         (t/is (disabled? up))
         (rd/flushSync #(.click up))
         (t/is (= "Board" (layer-name container)) "a disabled button does nothing")

         (rd/flushSync #(.click down))
         (rd/flushSync #(.click down))
         (t/is (= "Below" (layer-name container)) "and not the one on top of it"))))))

(t/deftest ^:async going-down-from-a-marked-board-takes-the-layer-under-the-pin
  (await
   (with-layer :card true
     (^:async fn [container]
       (rd/flushSync #(.click (second (buttons container))))
       (t/is (= "Above" (layer-name container)))))))

(t/deftest ^:async enter-changes-the-level-and-does-not-reach-the-shortcuts
  (await
   (with-layer :card true
     (^:async fn [container]
       (let [up    (first (buttons container))
             event (js/Reflect.construct (.. up -ownerDocument -defaultView -KeyboardEvent)
                                         #js ["keydown" #js {:key "Enter" :bubbles true :cancelable true}])]
         (rd/flushSync #(.dispatchEvent up event))
         (t/is (= "Board" (layer-name container)))
         (t/is (true? (.-defaultPrevented event))))))))

(t/deftest ^:async a-read-only-thread-only-has-the-name
  (await
   (with-layer :card false
     (^:async fn [container]
       (t/is (= "Card" (layer-name container)))
       (t/is (empty? (buttons container)))))))

(t/deftest viewer-shows-the-threads-of-the-layers-inside-the-board
  (let [page   (setup-page)
        board  (get-in page [:objects (cthi/id :board)])
        thread {:page-id (:id page) :frame-id (cthi/id :card)
                :position (gpt/point 50 50) :shape-offset (gpt/point 0.5 0.5)}
        ids    (fn [threads] (mapv :id (vc/threads-on-frame page board threads)))]
    (t/is (= [:layer :board]
             (ids [(assoc thread :id :layer :shape-id (cthi/id :above))
                   (assoc thread :id :board :frame-id (cthi/id :board))
                   (assoc thread :id :gone :shape-id (uuid/next))
                   (assoc thread :id :other-page :page-id (uuid/next) :shape-id (cthi/id :above))])))))
