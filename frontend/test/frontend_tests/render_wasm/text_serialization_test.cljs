;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at https://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS INC

(ns frontend-tests.render-wasm.text-serialization-test
  (:require
   [app.common.render-wasm.api.upload :as upload]
   [app.common.render-wasm.serializers :as sr]
   [app.common.render-wasm.wasm :as wasm]
   [app.common.uuid :as uuid]
   [app.render-wasm.api :as api]
   [cljs.test :as t :include-macros true]))

(t/deftest missing-text-content-clears-the-live-workspace-shape
  (let [events (volatile! [])
        module #js {"_clear_shape_text" (fn [] (vswap! events conj :clear))
                    "_set_shape_vertical_align" (fn [alignment] (vswap! events conj [:align alignment]))
                    "_update_shape_text_layout" (fn [] (vswap! events conj :layout))}]
    (with-redefs [wasm/internal-module module
                  wasm/context-initialized? true
                  wasm/context-lost? (atom false)
                  wasm/reloading? (atom true)]
      (api/set-shape-text-content (uuid/next) nil)
      (t/is (= [:clear [:align (sr/translate-vertical-align :top)] :layout]
               @events)))))

(t/deftest text-payload-carries-its-line-limit
  (let [mask-of (fn [shape]
                  (let [dview (js/DataView. (js/ArrayBuffer. 4096))
                        end   (upload/write-shape-payload! dview 0 shape [] nil nil {})]
                    (t/is (= end (@#'upload/payload-byte-size shape [] nil nil {}))
                          "the size reserved is the size written")
                    {:truncated? (not (zero? (bit-and upload/SECTION-TEXT-TRUNCATION
                                                      (.getUint32 dview upload/BASE-PROPS-SIZE true))))
                     :last       (.getUint32 dview (- end 4) true)}))
        shape   {:id uuid/zero :type :text :grow-type :fixed}]
    (t/is (= {:truncated? true :last 3}
             (mask-of (assoc shape :text-overflow :ellipsis :max-lines 3))))
    (t/is (= {:truncated? true :last 0}
             (mask-of (assoc shape :text-overflow :ellipsis)))
          "0 stands for no maximum")
    (t/is (false? (:truncated? (mask-of (assoc shape :max-lines 3))))
          "a line limit does nothing without the ellipsis")
    (t/is (false? (:truncated? (mask-of (assoc shape :type :rect :text-overflow :ellipsis)))))))

(t/deftest changing-the-line-limit-updates-the-live-text
  (let [calls  (volatile! [])
        module #js {"_set_shape_text_truncation"
                    (fn [ellipsis max-lines] (vswap! calls conj [ellipsis max-lines]))}]
    (with-redefs [wasm/internal-module module
                  api/initialized? (constantly true)]
      (api/set-shape-text-truncation :ellipsis 2)
      (api/set-shape-text-truncation :ellipsis nil)
      (api/set-shape-text-truncation nil 2))
    (t/is (= [[true 2] [true 0] [false 2]] @calls))))

(t/deftest position-data-of-a-cut-text-ends-in-an-ellipsis
  (t/is (= "Hello" (api/position-data-text "Hello world" 0 5 false)))
  (t/is (= "Hell…" (api/position-data-text "Hello world" 0 5 true))
        "the ellipsis is laid out as the last character")
  (t/is (= "Hell…" (api/position-data-text "Hello world" 5 0 true))
        "right-to-left texts come with their ends swapped"))
