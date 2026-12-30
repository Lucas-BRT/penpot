;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.ui.text-truncate-options-test
  "The ellipsis checkbox and the line limit field of the text menu."
  (:require
   ["jsdom" :refer [JSDOM]]
   ["react" :as react]
   ["react-dom/client" :as rdc]
   [app.common.uuid :as uuid]
   [app.main.data.workspace.shapes :as dwsh]
   [app.main.store :as st]
   [app.main.ui.workspace.sidebar.options.menus.text :as text-menu]
   [app.main.ui.workspace.sidebar.options.shapes.multiple :as multiple]
   [app.util.globals :as globals]
   [app.util.timers :as ts]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.mock :as mock]
   [rumext.v2 :as mf]))

(defn- ^:async with-mounted-options
  "Mounts the truncation options of the text `shape` and calls `test-fn` with
  their container and an atom with the shape, which the options update."
  [shape test-fn]
  (let [dom          (JSDOM. "<!doctype html><html><body><div id='root'></div></body></html>")
        window       (.-window dom)
        document     (.-document window)
        old-window   (.-window js/globalThis)
        old-document (.-document js/globalThis)
        old-act      (.-IS_REACT_ACT_ENVIRONMENT js/globalThis)
        old-observer (.-ResizeObserver js/globalThis)
        container    (.getElementById document "root")
        shape*       (atom shape)]
    (set! (.-window js/globalThis) window)
    (set! (.-document js/globalThis) document)
    (set! (.-IS_REACT_ACT_ENVIRONMENT js/globalThis) true)
    ;; jsdom has no ResizeObserver, which the DS numeric input uses
    (set! (.-ResizeObserver js/globalThis)
          (fn [_]
            #js {:observe (fn [_] nil)
                 :unobserve (fn [_] nil)
                 :disconnect (fn [] nil)}))
    (try
      (await
       (mock/with-mocks* {globals/document document
                          globals/window window
                          st/emit! mock/noop
                          ts/schedule (mock/stub (fn [& _] nil))
                          dwsh/update-shapes (mock/stub
                                              (fn [ids update-fn]
                                                (t/is (= [(:id shape)] ids))
                                                (swap! shape* update-fn)))}
         (let [root (rdc/createRoot container)]
           (try
             (await (react/act
                     #(.render root (mf/element text-menu/truncate-options*
                                                #js {:ids [(:id shape)]
                                                     :values shape
                                                     :onBlur mock/noop}))))
             (await (test-fn container shape*))
             (finally
               (await (react/act #(.unmount root))))))))
      (finally
        (.close window)
        (set! (.-window js/globalThis) old-window)
        (set! (.-document js/globalThis) old-document)
        (set! (.-IS_REACT_ACT_ENVIRONMENT js/globalThis) old-act)
        (set! (.-ResizeObserver js/globalThis) old-observer)))))

(defn- text
  [attrs]
  (merge {:id (uuid/next) :type :text :grow-type :fixed} attrs))

(defn- ellipsis-checkbox
  [^js container]
  (.querySelector container "input[type='checkbox']"))

(defn- max-lines-input
  [^js container]
  (.querySelector container "[aria-label='workspace.options.text-options.max-lines'] input"))

(defn- react-props
  "The props React rendered `node` with."
  [node]
  (some->> (js/Object.keys node)
           (filter #(.startsWith % "__reactProps$"))
           (first)
           (unchecked-get node)))

(defn- ^:async toggle-ellipsis
  [container]
  (let [^js props (react-props (ellipsis-checkbox container))]
    (await (react/act #((.-onChange props) #js {})))))

(defn- ^:async type-max-lines
  "Types `value` in the line limit field and leaves it. The handlers are called
  directly, as react-dom loads before the jsdom document exists."
  [container value]
  (let [^js input (max-lines-input container)
        ^js props (react-props input)]
    (set! (.-value input) value)
    (await (react/act #((.-onChange props) #js {:target input})))
    (await (react/act #((.-onKeyDown props) #js {:key "Enter" :target input})))
    (await (react/act #((.-onBlur props) #js {:target input})))))

(t/deftest ^:async turning-the-ellipsis-on-only-sets-the-overflow
  (await
   (with-mounted-options
     (text nil)
     (^:async fn [container shape*]
       (t/is (false? (.-checked ^js (ellipsis-checkbox container))))
       (t/is (nil? (max-lines-input container))
             "the line limit needs the ellipsis")
       (await (toggle-ellipsis container))
       (t/is (= {:text-overflow :ellipsis}
                (select-keys @shape* [:text-overflow :max-lines])))))))

(t/deftest ^:async turning-the-ellipsis-off-clears-the-line-limit
  (await
   (with-mounted-options
     (text {:text-overflow :ellipsis :max-lines 2})
     (^:async fn [container shape*]
       (t/is (true? (.-checked ^js (ellipsis-checkbox container))))
       (t/is (= "2" (.-value ^js (max-lines-input container))))
       (await (toggle-ellipsis container))
       (t/is (= {} (select-keys @shape* [:text-overflow :max-lines])))))))

(t/deftest ^:async typing-a-line-limit-sets-it
  (await
   (with-mounted-options
     (text {:text-overflow :ellipsis})
     (^:async fn [container shape*]
       (await (type-max-lines container "3"))
       (t/is (= 3 (:max-lines @shape*)))))))

(t/deftest ^:async clearing-the-line-limit-removes-it
  (await
   (with-mounted-options
     (text {:text-overflow :ellipsis :max-lines 2})
     (^:async fn [container shape*]
       (await (type-max-lines container ""))
       (t/is (= {:text-overflow :ellipsis}
                (select-keys @shape* [:text-overflow :max-lines])))))))

(defn- truncation-values
  [shapes]
  (let [[_ids values _tokens] (multiple/get-attrs* shapes {} :text)]
    (select-keys values [:text-overflow :max-lines])))

(t/deftest a-cut-text-and-a-whole-text-show-mixed-values
  (t/is (= {:text-overflow :multiple :max-lines :multiple}
           (truncation-values [(text {:text-overflow :ellipsis :max-lines 2})
                               (text nil)])))
  (t/is (= {:text-overflow :ellipsis :max-lines 2}
           (truncation-values [(text {:text-overflow :ellipsis :max-lines 2})
                               (text {:text-overflow :ellipsis :max-lines 2})]))))
