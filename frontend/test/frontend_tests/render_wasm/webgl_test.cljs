;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.render-wasm.webgl-test
  "Unit tests for `app.render-wasm.api.webgl` context init and release."
  (:require
   [app.common.render-wasm.wasm :as wasm]
   [app.render-wasm.api :as wasm.api]
   [app.render-wasm.api.webgl :as webgl]
   [cljs.test :as t :include-macros true]))

(defn- fake-env
  "Builds `{canvas context module calls}` fakes.
  - `calls` records `:register`, `:delete`, `:clean` and `:lose` events.
  - Options:
    - `:throw-in` makes that module fn throw (`:_init`, `:_set_browser`, ...),
    - `:register-throws?` fails Emscripten registration (no handle exists),
    - `:nil-context?` makes `getContext` return nil (nothing is acquired)."
  [{:keys [throw-in register-throws? nil-context? busy? init-result]
    :or {init-result 1}}]
  (let [calls   (atom [])
        lose    (fn [] (swap! calls conj [:lose]) nil)
        context #js {:getExtension (fn [name]
                                     (when (= name "WEBGL_lose_context")
                                       #js {:loseContext lose}))
                     :isContextLost (constantly false)
                     :bindFramebuffer (fn [_ _] nil)
                     :disable (fn [_] nil)
                     :colorMask (fn [_ _ _ _] nil)
                     :clearColor (fn [_ _ _ _] nil)
                     :clear (fn [_] (swap! calls conj [:blank]) nil)}
        gl      #js {:registerContext (fn [_ _]
                                        (swap! calls conj [:register])
                                        (when register-throws?
                                          (throw (js/Error. "register failed")))
                                        7)
                     :makeContextCurrent (fn [_] nil)
                     :deleteContext (fn [handle]
                                      (swap! calls conj [:delete handle])
                                      nil)
                     :textures #js []}
        thrower (fn [name]
                  (fn [& _]
                    (when (= name throw-in)
                      (throw (js/Error. (str "fake " (pr-str name) " failure"))))
                    nil))
        module  #js {:GL gl
                     :_has_renderer_state (constantly (if busy? 1 0))
                     :_init (fn [_ _]
                              ((thrower :_init))
                              init-result)
                     :_resume_renderer (fn [_ _]
                                         (swap! calls conj [:resume])
                                         init-result)
                     :_park_renderer (fn []
                                       (swap! calls conj [:park])
                                       (if (= :_park_renderer throw-in) 0 1))
                     :_set_render_options (thrower :_set_render_options)
                     :_set_browser (thrower :_set_browser)
                     :_free_gpu_resources (fn [] nil)
                     :_clean_up (fn [& _] (swap! calls conj [:clean]) nil)}
        canvas  #js {:getContext (fn [_ _] (when-not nil-context? context))}]
    {:calls calls :canvas canvas :context context :module module}))

(defn- init-opts
  [module]
  {:module module
   :context-id "webgl2"
   :css-width 100
   :css-height 100
   :dpr 1
   :flags 0
   :browser 0
   :params {}})

(defn- init-failure
  "Runs `init-context` against `env`, returning the thrown cause."
  [{:keys [canvas module]}]
  (try
    (webgl/init-context canvas (init-opts module))
    nil
    (catch :default cause
      cause)))

(defn- effect-count
  [calls effect]
  (count (filter #(= effect (first %)) calls)))

(t/deftest init-failure-releases-the-acquired-context
  (let [{:keys [canvas module calls]} (fake-env {:throw-in :_set_browser})
        failure (init-failure {:canvas canvas :module module})]
    (t/is (some? failure) "the original failure propagates")
    (t/is (= "_set_browser" (:fn (ex-data failure)))
          "the cause keeps the failing fn")
    (t/is (= 1 (effect-count @calls :clean)) "renderer state is released")
    (t/is (some #{[:delete 7]} @calls) "the registered handle is deleted")
    (t/is (some #{[:lose]} @calls) "the browser context is released")))

(t/deftest busy-renderer-declines-another-canvas
  (let [{:keys [canvas module calls]} (fake-env {:busy? true})]
    (t/is (nil? (webgl/init-context canvas (init-opts module))))
    (t/is (empty? @calls))))

(t/deftest gpu-release-failure-allows-a-new-renderer
  (let [{:keys [canvas module]} (fake-env {})
        active                 (volatile! true)]
    (aset module "_has_renderer_state" #(if @active 1 0))
    (aset module "_free_gpu_resources" #(throw (js/Error. "GPU release failed")))
    (aset module "_clean_up" #(vreset! active false))
    (with-redefs [wasm/internal-module module
                  wasm/context-initialized? true]
      (t/is (false? (wasm.api/clear-canvas)))
      (t/is (some? (webgl/init-context canvas (init-opts module)))))))

(t/deftest native-init-refusal-releases-only-the-candidate-context
  (let [{:keys [canvas module calls]} (fake-env {:init-result 0})]
    (t/is (nil? (webgl/init-context canvas (init-opts module))))
    (t/is (= #{[:register] [:lose] [:delete 7]} (set @calls)))))

(t/deftest init-success-returns-context-and-handle
  (let [{:keys [canvas context module calls]} (fake-env {})
        result (webgl/init-context canvas (init-opts module))]
    (t/is (= 7 (:handle result)))
    (t/is (identical? context (:context result)))
    (t/is (zero? (effect-count @calls :clean)) "no release on success")
    (t/is (zero? (effect-count @calls :delete)) "no release on success")
    (t/is (zero? (effect-count @calls :lose)) "no release on success")))

(t/deftest nil-context-returns-nil-without-releasing
  (let [{:keys [canvas module calls]} (fake-env {:nil-context? true})]
    (t/is (nil? (webgl/init-context canvas (init-opts module))))
    (t/is (empty? @calls) "nothing acquired, nothing released")))

(t/deftest registration-failure-releases-browser-context-only
  (let [{:keys [canvas module calls]} (fake-env {:register-throws? true})
        failure (init-failure {:canvas canvas :module module})]
    (t/is (some? failure) "the original failure propagates")
    (t/is (zero? (effect-count @calls :clean))
          "no renderer state exists without registration")
    (t/is (zero? (effect-count @calls :delete))
          "no handle exists to delete")
    (t/is (= 1 (effect-count @calls :lose))
          "the browser context is still released")))

(t/deftest parked-renderer-resumes-on-its-context
  (let [{:keys [canvas context module calls]} (fake-env {:busy? true})
        parked {:canvas canvas :context context :handle 7}
        result (webgl/init-context canvas (assoc (init-opts module) :parked parked))]
    (t/is (= {:context context :handle 7} result))
    (t/is (= [[:blank] [:resume]] @calls)
          "the context is blanked and used again, and no other is registered")))

(t/deftest parked-renderer-that-declines-is-released
  (let [{:keys [canvas context module calls]} (fake-env {:busy? true :init-result 0})
        parked {:canvas canvas :context context :handle 7}]
    (t/is (nil? (webgl/init-context canvas (assoc (init-opts module) :parked parked))))
    (t/is (= #{[:blank] [:resume] [:clean] [:lose] [:delete 7]} (set @calls)))))

(defn- with-renderer
  "Runs `f` with the renderer of `env` in use."
  [{:keys [canvas context module]} f]
  (aset canvas "removeEventListener" (fn [_ _] nil))
  (with-redefs [wasm/internal-module      module
                wasm/context-initialized? true
                wasm/canvas               canvas
                wasm/gl-context           context
                wasm/gl-context-handle    7]
    (f)))

(t/deftest parked-canvas-keeps-its-context-until-released
  (let [{:keys [canvas calls] :as env} (fake-env {})]
    (with-renderer env
      (fn []
        (t/is (true? (wasm.api/park-canvas)))
        (t/is (nil? wasm/canvas) "no page uses the renderer")
        (t/is (= [[:park]] @calls) "the context is neither lost nor deleted")
        (t/is (identical? canvas (wasm.api/parked-canvas js/Object)))
        (wasm.api/release-parked-canvas)
        (t/is (= [[:park] [:clean] [:lose] [:delete 7]] @calls))
        (t/is (nil? (wasm.api/parked-canvas js/Object)))
        (wasm.api/release-parked-canvas)
        (t/is (= 4 (count @calls)) "it is released once")))))

(t/deftest renderer-that-can-not-park-is-released
  (let [{:keys [calls] :as env} (fake-env {:throw-in :_park_renderer})]
    (with-renderer env
      (fn []
        (t/is (true? (wasm.api/park-canvas)))
        (t/is (= #{[:park] [:clean] [:lose] [:delete 7]} (set @calls)))
        (t/is (nil? (wasm.api/parked-canvas js/Object)))))))

(t/deftest offscreen-canvas-keeps-its-context-until-a-job-fails
  (let [{:keys [canvas calls] :as env} (fake-env {})
        original (unchecked-get js/globalThis "OffscreenCanvas")
        fake     (fn [width height]
                   (this-as this
                            (set! (.-width ^js this) width)
                            (set! (.-height ^js this) height)
                            this))]
    (unchecked-set js/globalThis "OffscreenCanvas" fake)
    (js/Object.setPrototypeOf canvas (.-prototype fake))
    (try
      (t/is (not (identical? canvas (wasm.api/offscreen-canvas 4 4))) "nothing is parked yet")
      (with-renderer env
        (fn []
          (wasm.api/release-offscreen-canvas)
          (wasm.api/release-offscreen-canvas)
          (t/is (= [[:park]] @calls) "ending a job twice keeps the context")
          (let [^js reused (wasm.api/offscreen-canvas 30 20)]
            (t/is (identical? canvas reused))
            (t/is (= [30 20] [(.-width reused) (.-height reused)])))
          (wasm.api/release-parked-canvas)))
      (reset! calls [])
      (with-renderer env
        (fn []
          (wasm.api/release-offscreen-canvas true)
          (t/is (= #{[:clean] [:lose] [:delete 7]} (set @calls)) "a failed job leaves nothing")
          (t/is (not (identical? canvas (wasm.api/offscreen-canvas 4 4))))))
      (finally
        (wasm.api/release-parked-canvas)
        (unchecked-set js/globalThis "OffscreenCanvas" original)))))
