;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.data.viewer-variants-test
  "The interactions that change a copy to other variant, in the viewer."
  (:require
   ["react-dom/server" :as rds]
   [app.common.geom.point :as gpt]
   [app.common.geom.shapes :as gsh]
   [app.common.test-helpers.components :as cthc]
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.test-helpers.variants :as cthv]
   [app.common.types.modifiers :as ctm]
   [app.common.types.shape :as cts]
   [app.main.data.viewer :as dv]
   [app.main.store :as st]
   [app.main.ui.viewer.interactions :as interactions]
   [app.main.ui.viewer.shapes :as shapes]
   [cljs.test :as t :include-macros true]
   [cuerdas.core :as str]
   [frontend-tests.helpers.mock :as mock]
   [potok.v2.core :as ptk]
   [rumext.v2 :as mf]))

(t/use-fixtures :each {:before cthi/reset-idmap!})

(defn- change-to
  [event-type label]
  {:event-type event-type :action-type :change-to-variant :destination (cthi/id label)})

(defn- setup-file
  "A set with the variants Off (:main-off, 100 wide) and On (:main-on, 150
  wide), with `events` on the layer of Off that change to On. A row board
  holds two copies of Off, and there is a copy of Card, that holds Off."
  [& events]
  (-> (cthf/sample-file :file1)
      (cthv/add-variant-with-child :v01 :off :main-off :on :main-on :knob-off :knob-on
                                   {:child1-params {:name "Knob" :width 20 :height 20}
                                    :child2-params {:name "Knob" :width 20 :height 20}})
      (ctho/change-shape :main-off #(gsh/transform-shape % (ctm/change-size % 100 50)))
      (ctho/change-shape :main-on #(gsh/transform-shape % (ctm/change-size % 150 50)))
      (cths/update-shape :knob-off :interactions (mapv #(change-to % :main-on) events))
      (ctho/add-frame :row :width 300 :height 50 :layout :flex :layout-flex-dir :row
                      :layout-item-h-sizing :fix :layout-item-v-sizing :fix
                      :layout-gap-type :multiple :layout-gap {:row-gap 0 :column-gap 0}
                      :layout-align-items :start :layout-justify-content :start
                      :layout-padding-type :multiple :layout-padding {:p1 0 :p2 0 :p3 0 :p4 0})
      (cthc/instantiate-component :off :copy-b :parent-label :row :children-labels [:knob-b])
      (cthc/instantiate-component :off :copy-a :parent-label :row :children-labels [:knob-a])
      (ctho/add-frame :main-card)
      (cthc/instantiate-component :off :card-toggle :parent-label :main-card :children-labels [:card-knob])
      (cthc/make-component :card :main-card)
      (cthc/instantiate-component :card :card-copy :children-labels [:copy-toggle :copy-toggle-knob])))

(defn- viewer-state
  "State of the viewer once the file is fetched."
  [file]
  (let [query {:file-id (str (:id file)) :page-id (str (cthf/current-page-id file))}]
    (ptk/update (dv/bundle-fetched {:file file
                                    :libraries []
                                    :users []
                                    :team {:id (cthi/new-id! :team)}
                                    :page-id (cthf/current-page-id file)})
                {:route {:data {:name :viewer} :params {:query query} :query-params query}
                 :current-file-id (:id file)
                 :viewer-overlays []})))

(defn- shown
  "The shape as the viewer shows it."
  [state label]
  (get-in state [:viewer :pages (get-in state [:viewer :page-id]) :objects (cthi/id label)]))

(defn- variant-of
  [state label]
  (cthi/label (:component-id (shown state label))))

(defn- knob-of
  "The first child of the copy, as the viewer shows it."
  [state label]
  (get-in state [:viewer :pages (get-in state [:viewer :page-id]) :objects
                 (first (:shapes (shown state label)))]))

(defn- fire
  "State after the pointer event `handler` on the `shape` of the viewer."
  [state handler shape]
  (let [events (atom [])]
    (with-redefs [st/emit! (mock/stub (fn [& more] (swap! events into more)))]
      (handler #js {:stopPropagation (constantly nil)} shape nil (gpt/point 0 0) {} []))
    (reduce #(ptk/update %2 %1) state @events)))

(def ^:private press   @#'shapes/on-pointer-down)
(def ^:private release @#'shapes/on-pointer-up)
(def ^:private enter   @#'shapes/on-pointer-enter)
(def ^:private leave   @#'shapes/on-pointer-leave)

(t/deftest a-click-changes-only-the-copy-clicked
  (let [file   (setup-file :click)
        state  (viewer-state file)
        state' (fire state press (shown state :knob-a))]
    (t/is (= :off (variant-of state :copy-a)))
    (t/is (= :on (variant-of state' :copy-a)))
    (t/is (= :off (variant-of state' :copy-b)))
    (t/is (= :off (variant-of state' :copy-toggle)))
    (t/is (= (:files state) (:files state')) "the files stay as they were fetched")
    (t/is (= (cths/get-shape file :main-off)
             (cths/get-shape (get-in state' [:viewer :file]) :main-off)))
    (t/testing "a knob of the new variant has no interaction to take"
      (t/is (empty? (:interactions (knob-of state' :copy-a)))))))

(t/deftest a-click-changes-a-copy-inside-other-copy
  (let [state  (viewer-state (setup-file :click))
        state' (fire state press (shown state :copy-toggle-knob))]
    (t/is (= :on (variant-of state' :copy-toggle)))
    (t/is (= :card (variant-of state' :card-copy)))
    (t/is (= :off (variant-of state' :copy-a)))
    (t/is (= :off (variant-of state' :card-toggle)) "the main of Card stays")))

(t/deftest a-change-keeps-the-overrides-of-the-copy
  (let [fills  (cths/sample-fills-color :fill-color "#fabada")
        state  (viewer-state (-> (setup-file :click)
                                 (cths/update-shape :knob-a :fills fills)))
        state' (fire state press (shown state :knob-a))]
    (t/is (= fills (:fills (knob-of state' :copy-a))))
    (t/is (= :on (variant-of state' :copy-a)))))

(t/deftest a-change-lays-out-the-board-that-holds-the-copy
  (let [state  (viewer-state (setup-file :click))
        state' (fire state press (shown state :knob-a))
        place  #(get-in (shown state' %) [:selrect :x])
        row    (place :row)]
    (t/is (= 150 (get-in (shown state' :copy-a) [:selrect :width])))
    (t/is (= [row (+ row 150)] [(place :copy-a) (place :copy-b)]))))

(t/deftest the-variant-changed-to-has-its-own-interactions
  (let [state  (viewer-state (-> (setup-file :click)
                                 (cths/update-shape :main-on :interactions [(change-to :mouse-leave :main-off)])))
        on     (fire state press (shown state :knob-a))
        off    (fire on leave (shown on :copy-a))]
    (t/is (= :on (variant-of on :copy-a)))
    (t/is (= :off (variant-of off :copy-a)))
    (t/is (= [:click] (mapv :event-type (:interactions (knob-of off :copy-a)))))))

(t/deftest a-change-while-hovering-lasts-until-the-pointer-leaves-the-copy
  (let [state   (viewer-state (setup-file :mouse-over))
        hovered (fire state enter (shown state :knob-a))]
    (t/is (= :on (variant-of hovered :copy-a)))
    (t/is (= :on (variant-of (fire hovered enter (shown hovered :copy-a)) :copy-a)))
    (t/is (= :off (variant-of (fire hovered leave (shown hovered :copy-a)) :copy-a)))
    (t/testing "also when it leaves before the new variant is shown"
      (t/is (= :off (variant-of (fire hovered leave (shown state :knob-a)) :copy-a))))))

(t/deftest a-change-while-pressing-lasts-until-the-release
  (let [state   (viewer-state (setup-file :mouse-press))
        pressed (fire state press (shown state :knob-a))]
    (t/is (= :on (variant-of pressed :copy-a)))
    (t/is (= :off (variant-of (fire pressed release (shown pressed :copy-a)) :copy-a)))
    (t/testing "or until the pointer leaves the copy"
      (t/is (= :off (variant-of (fire pressed leave (shown pressed :copy-a)) :copy-a))))))

(t/deftest a-click-while-hovering-stays
  (let [state   (viewer-state (-> (setup-file :mouse-over)
                                  (cths/add-sample-shape :main-done :type :frame :parent-label :v01
                                                         :variant-id (cthi/id :v01) :variant-name "Done")
                                  (cthc/make-component :done :main-done)
                                  (cthc/update-component :done :variant-id (cthi/id :v01)
                                                         :variant-properties [{:name "Property 1" :value "Done"}])
                                  (cths/update-shape :main-on :interactions [(change-to :click :main-done)])))
        hovered (fire state enter (shown state :knob-a))
        clicked (fire hovered press (shown hovered :copy-a))
        left    (fire clicked leave (shown clicked :copy-a))]
    (t/is (= [:on :done :done] (mapv #(variant-of % :copy-a) [hovered clicked left])))))

(t/deftest an-overlay-shows-the-copy-changed
  (let [state  (viewer-state (setup-file :click))
        state  (assoc state :viewer-overlays [{:id (cthi/id :row) :frame (shown state :row)}])
        state' (fire state press (shown state :knob-a))]
    (t/is (= (shown state' :row) (get-in state' [:viewer-overlays 0 :frame])))))

(t/deftest the-svg-viewer-draws-the-variant-shown
  (let [render (fn [state]
                 (let [page  (get-in state [:viewer :pages (get-in state [:viewer :page-id])])
                       frame (shown state :row)
                       size  {:x (:x frame) :y (:y frame) :width 300 :height 50 :vbox "0 0 300 50"}]
                   (rds/renderToStaticMarkup
                    (mf/html
                     [:> interactions/viewport-svg* {:page page :frame frame :base frame
                                                     :offset (gpt/point 0 0) :size size}]))))
        state  (viewer-state (setup-file :click))
        state' (fire state press (shown state :knob-a))
        drawn? (fn [state id] (str/includes? (render state) (str id)))]
    (t/is (drawn? state (cthi/id :knob-a)))
    (t/is (drawn? state' (:id (knob-of state' :copy-a))))
    (t/is (drawn? state' (cthi/id :knob-b)))))

(t/deftest the-hotspot-of-a-layer-is-inside-the-one-of-its-copy
  (let [parent  (cts/setup-shape {:id (cthi/new-id! :parent) :type :frame :x 0 :y 0 :width 100 :height 100
                                  :shapes [(cthi/new-id! :child)]
                                  :interactions [(change-to :mouse-leave :parent)]})
        child   (cts/setup-shape {:id (cthi/id :child) :type :rect :x 10 :y 10 :width 10 :height 10
                                  :interactions [(change-to :click :parent)]})
        objects {(:id parent) parent (:id child) child}
        markup  (rds/renderToStaticMarkup
                 (mf/html [:> shapes/frame-hotspots* {:objects objects :frame parent}]))]
    (t/is (= 2 (count (re-seq #"<rect" markup))))
    (t/is (re-find #"<rect[^>]*></rect><g[^>]*><rect[^>]*></rect></g></g></g>$" markup))
    (t/testing "a hidden board has none"
      (let [objects (assoc-in objects [(:id parent) :hidden] true)]
        (t/is (= "<g></g>" (rds/renderToStaticMarkup
                            (mf/html [:> shapes/frame-hotspots* {:objects objects :frame parent}]))))))))
