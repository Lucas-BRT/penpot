;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.render-wasm.shape-proxy-test
  (:require
   [app.common.types.shape :as cts]
   [app.common.uuid :as uuid]
   [app.main.refs :as refs]
   [app.render-wasm.api :as wasm.api]
   [app.render-wasm.shape :as wasm.shape]
   [beicon.v2.core :as rx]
   [cljs.test :as t :include-macros true]))

(def ^:private attrs
  "A shape with every base field, which the proxy always holds."
  {:id (uuid/next) :type :rect :name "Rect" :x 10 :y 20 :width nil :height nil
   :rotation nil :selrect nil :points nil :transform nil :transform-inverse nil
   :parent-id nil :frame-id nil :flip-x nil :flip-y nil})

(t/deftest count-includes-id-and-type
  (let [shape (wasm.shape/create-shape attrs)]
    (t/is (= (count attrs) (count shape)))
    (t/is (= (count shape) (count (seq shape))))))

(t/deftest equals-plain-map-with-same-entries
  (let [shape (wasm.shape/create-shape attrs)]
    (t/is (= shape attrs))
    (t/is (= attrs shape))))

(t/deftest set-attrs-is-assoc-and-dissoc-in-order
  (let [shape   (wasm.shape/create-shape (assoc attrs :hidden true))
        changes [[:x 30] [:width 5] [:hidden nil] [:name "Moved"] [:x 40] [:id (uuid/next)]]
        plain   (reduce (fn [m [k v]] (if (nil? v) (dissoc m k) (assoc m k v))) shape changes)]
    (t/is (= plain (cts/set-attrs shape changes)))
    (t/is (= plain (reduce (fn [m [k v]] (if (nil? v) (dissoc m k) (assoc m k v)))
                           (into {} shape) changes))
          "the same as on a plain map")))

(t/deftest set-attrs-keeps-the-shape-when-nothing-changes
  (let [shape (wasm.shape/create-shape attrs)]
    (t/is (identical? shape (cts/set-attrs shape [[:x 10] [:name "Rect"]])))))

(t/deftest set-attrs-tracks-the-changed-attributes
  (let [shape   (wasm.shape/create-shape attrs)
        changes (js/Map.)]
    (binding [cts/*shape-changes* changes]
      (cts/set-attrs shape [[:x 30] [:width 5]]))
    (t/is (= [:x :width] (vec (.get changes (:id attrs)))))))

(t/deftest hash-matches-plain-map-and-updates-on-mutation
  (let [shape    (wasm.shape/create-shape attrs)
        expected (hash attrs)
        with-m   (with-meta shape {:tag :a})
        changed  (assoc shape :x 99)
        removed  (dissoc (assoc shape :hidden true) :hidden)
        batched  (cts/set-attrs shape [[:x 42]])]
    (t/is (= expected (hash shape)))
    (t/is (= (hash (into {} shape)) (hash shape)))
    (t/is (= expected (hash with-m)))
    (t/is (= (hash (assoc attrs :x 99)) (hash changed)))
    (t/is (= (hash attrs) (hash removed)))
    (t/is (= (hash (assoc attrs :x 42)) (hash batched)))))

(t/deftest process-shape-changes-sync-renders-immediately
  (let [id      (:id attrs)
        shape   (wasm.shape/create-shape attrs)
        objects {id shape}
        derefs  (atom 0)
        renders (atom 0)
        ref     (reify IDeref
                  (-deref [_]
                    (swap! derefs inc)
                    objects))]
    (with-redefs [refs/workspace-page-objects ref
                  wasm.api/initialized?       (constantly true)
                  wasm.api/request-render     (fn [_] (swap! renders inc))]
      (wasm.shape/process-shape-changes! objects {id [:name]}))
    (t/is (= 1 @derefs))
    (t/is (= 1 @renders))))

(t/deftest process-shape-changes-runs-pending-callbacks
  (t/async done
    (let [id      (:id attrs)
          shape   (wasm.shape/create-shape attrs)
          objects {id shape}
          calls   (atom [])
          ref     (reify IDeref
                    (-deref [_] objects))]
      (with-redefs [refs/workspace-page-objects ref
                    wasm.api/initialized?       (constantly true)
                    wasm.api/set-shape-fills    (fn
                                                  ([_ _ _]
                                                   [{:key      "media://a"
                                                     :callback (fn []
                                                                 (swap! calls conj :cb-a)
                                                                 (rx/of :ok))}
                                                    {:key      "media://a"
                                                     :callback (fn []
                                                                 (swap! calls conj :cb-a2)
                                                                 (rx/of :ok))}
                                                    {:key      "media://b"
                                                     :callback (fn []
                                                                 (swap! calls conj :cb-b)
                                                                 (rx/of :ok))}])
                                                  ([a b c _]
                                                   (wasm.api/set-shape-fills a b c)))
                    wasm.api/request-render     (fn [_]
                                                  (t/is (= [:cb-a2 :cb-b] @calls))
                                                  (done))]
        (wasm.shape/process-shape-changes! objects {id [:fills]})))))
