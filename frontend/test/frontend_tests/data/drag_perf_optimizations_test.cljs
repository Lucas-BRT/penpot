;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.data.drag-perf-optimizations-test
  (:require
   [app.common.geom.point :as gpt]
   [app.common.geom.rect :as grc]
   [app.common.uuid :as uuid]
   [app.main.refs :as refs]
   [app.main.snap :as snap]
   [app.main.store :as st]
   [app.main.ui.workspace.sidebar.assets.file-library :as file-library]
   [app.main.ui.workspace.sidebar.layer-item :as layer-item]
   [app.main.ui.workspace.sidebar.options :as options]
   [app.main.ui.workspace.viewport.hooks :as vh]
   [app.main.worker :as mw]
   [beicon.v2.core :as rx]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.async :as async]
   [frontend-tests.helpers.mock :as mock]))

(t/deftest find-wasm-modifier-test
  (let [id1       (uuid/next)
        id2       (uuid/next)
        modifiers [[id1 {:transform :m1}] [id2 {:transform :m2}]]]
    (t/is (= {:transform :m2} (options/find-wasm-modifier modifiers id2)))
    (t/is (nil? (options/find-wasm-modifier modifiers (uuid/next))))
    (t/is (nil? (options/find-wasm-modifier nil id1)))))

(t/deftest hover-query-disabled-test
  (t/is (true? (vh/hover-query-disabled? true nil)))
  (t/is (true? (vh/hover-query-disabled? false :move)))
  (t/is (true? (vh/hover-query-disabled? false :resize)))
  (t/is (true? (vh/hover-query-disabled? false :rotate)))
  (t/is (false? (vh/hover-query-disabled? false nil)))
  (t/is (false? (vh/hover-query-disabled? false :draw))))

(t/deftest make-variant-properties-ref-test
  (let [comp-id   (uuid/next)
        other-id  (uuid/next)
        prev-data @st/state]
    (try
      (reset! st/state {:current-file-id uuid/zero
                        :files {uuid/zero {:data {:components {comp-id  {:variant-properties [{:name "Size" :value "M"}]}
                                                               other-id {:variant-properties [{:name "Type" :value "A"}]}}
                                                  :pages-index {}}}}})
      (let [nil-ref (layer-item/make-variant-properties-ref nil)
            vp-ref  (layer-item/make-variant-properties-ref comp-id)
            calls   (atom 0)]
        (t/is (nil? @nil-ref))
        (t/is (= [{:name "Size" :value "M"}] @vp-ref))
        (add-watch vp-ref ::test (fn [_ _ _ _] (swap! calls inc)))
        ;; Unrelated page or other component edit must not notify
        (swap! st/state assoc-in [:files uuid/zero :data :pages-index :p1] {:id :p1})
        (swap! st/state assoc-in [:files uuid/zero :data :components other-id :variant-properties] [{:name "Type" :value "B"}])
        (t/is (= 0 @calls))
        ;; Target component variant-properties edit notifies
        (swap! st/state assoc-in [:files uuid/zero :data :components comp-id :variant-properties] [{:name "Size" :value "L"}])
        (t/is (= 1 @calls))
        (t/is (= [{:name "Size" :value "L"}] @vp-ref))
        (remove-watch vp-ref ::test))
      (finally
        (reset! st/state prev-data)))))

(t/deftest partition-snap-xy-results-test
  (let [p1      (gpt/point 10 20)
        p2      (gpt/point 50 60)
        pt-x    (gpt/point 10.2 100)
        pt-y    (gpt/point 200 60.1)
        pt-skip (gpt/point 10 200)
        resp    {:x [[10.2 [{:type :shape :id :keep :pt pt-x}
                            {:type :shape :id :skip :pt pt-skip}]]]
                 :y [[60.1 [{:type :shape :id :keep :pt pt-y}]]]}
        result  (snap/partition-snap-xy-results [p1 p2] #(= :skip (:id %)) 0.5 resp)]
    (t/is (= [[p1 [pt-x] :x]
              [p1 [] :y]
              [p2 [] :x]
              [p2 [pt-y] :y]]
             result))))

(t/deftest ^:async get-snap-points-xy-batches-single-query
  (let [calls (atom [])
        p1    (gpt/point 10 20)
        p2    (gpt/point 30 40)]
    (await
     (mock/with-mocks*
       {mw/ask! (mock/stub (fn [msg]
                             (swap! calls conj msg)
                             (rx/of {:x [[10 [{:type :shape :id :s1 :pt (gpt/point 10 99)}]]]
                                     :y []})))}
       (let [result (await (async/->promise
                            (snap/get-snap-points-xy uuid/zero uuid/zero (constantly false) 1 [p1 p2])))]
         (t/is (= 1 (count @calls)))
         (t/is (= :index/query-snap-xy (:cmd (first @calls))))
         (t/is (= [[p1 [(gpt/point 10 99)] :x]
                   [p1 [] :y]
                   [p2 [] :x]
                   [p2 [] :y]]
                  result)))))))

(t/deftest ^:async select-shapes-area-caches-by-objects-and-skips-empty
  (snap/clear-area-query-cache)
  (let [calls   (atom 0)
        id1     (uuid/next)
        id2     (uuid/next)
        objects {id1 {:id id1 :type :rect}
                 id2 {:id id2 :type :rect}}
        rect    (grc/make-rect 0 0 100 100)
        empty-r {:x 0 :y 0 :width 0 :height 100}]
    (await
     (mock/with-mocks*
       {mw/ask! (mock/stub (fn [_]
                             (swap! calls inc)
                             (rx/of #{id1 id2})))}
       (t/is (nil? (await (async/->promise (snap/select-shapes-area uuid/zero uuid/zero #{id1} objects empty-r)))))
       (t/is (= 0 @calls))
       (let [r1 (await (async/->promise (snap/select-shapes-area uuid/zero uuid/zero #{id1} objects rect)))
             r2 (await (async/->promise (snap/select-shapes-area uuid/zero uuid/zero #{id1} objects rect)))]
         (t/is (= [{:id id2 :type :rect}] r1))
         (t/is (= r1 r2))
         (t/is (= 1 @calls)))
       ;; New objects map invalidates cache
       (let [objects' (assoc objects id2 {:id id2 :type :rect :name "updated"})
             r3       (await (async/->promise (snap/select-shapes-area uuid/zero uuid/zero #{id1} objects' rect)))]
         (t/is (= [{:id id2 :type :rect :name "updated"}] r3))
         (t/is (= 2 @calls)))))))

(t/deftest extract-library-assets-ignores-non-variant-page-shapes
  (let [page-id    (uuid/next)
        variant-id (uuid/next)
        shape-id   (uuid/next)
        comp-id    (uuid/next)
        data       {:colors       {:c1 {:id :c1}}
                    :typographies {:t1 {:id :t1}}
                    :components   {comp-id {:id comp-id :variant-id variant-id :main-instance-page page-id}}
                    :pages-index  {page-id {:objects {variant-id {:id variant-id :shapes [:a :b]}
                                                      shape-id   {:id shape-id :x 10}}}}}
        data'      (assoc-in data [:pages-index page-id :objects shape-id :x] 20)
        data''     (assoc-in data [:pages-index page-id :objects variant-id :shapes] [:b :a])]
    (t/is (= (file-library/extract-library-assets data)
             (file-library/extract-library-assets data')))
    (t/is (not= (file-library/extract-library-assets data)
                (file-library/extract-library-assets data'')))))

(t/deftest refs-libraries-and-thumbnails-equality
  (let [prev-data @st/state]
    (try
      (reset! st/state {:current-file-id uuid/zero
                        :files {uuid/zero {:id uuid/zero :name "Main"}}
                        :thumbnails {"obj-1" {:uri "data:image/png;base64,abc"}}})
      (let [libs-calls (atom 0)
            th-ref     (refs/workspace-thumbnail-by-id "obj-1")
            th-calls   (atom 0)]
        (add-watch refs/libraries ::test (fn [_ _ _ _] (swap! libs-calls inc)))
        (add-watch th-ref ::test (fn [_ _ _ _] (swap! th-calls inc)))
        (t/is (= {:uri "data:image/png;base64,abc"} @th-ref))
        ;; Unrelated state update must not trigger libraries or thumbnail ref watches
        (swap! st/state assoc :workspace-local {:zoom 2})
        (t/is (= 0 @libs-calls))
        (t/is (= 0 @th-calls))
        (remove-watch refs/libraries ::test)
        (remove-watch th-ref ::test))
      (finally
        (reset! st/state prev-data)))))
