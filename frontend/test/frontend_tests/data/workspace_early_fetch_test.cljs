;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.data.workspace-early-fetch-test
  "The request of the file that the index page makes before the app loads."
  (:require
   [app.common.uri :as u]
   [app.common.uuid :as uuid]
   [app.config :as cf]
   [app.main.data.workspace :as dw]
   [app.main.repo :as rp]
   [beicon.v2.core :as rx]
   [cljs.test :as t :include-macros true]
   [cuerdas.core :as str]
   [frontend-tests.helpers.async :as async]
   [frontend-tests.helpers.http :as http-mock]
   [frontend-tests.helpers.mock :as mock]
   [potok.v2.core :as ptk]))

(def ^:private storage-key "early-file-fetch")

(def ^:private early-script
  (delay
    (let [html (.readFileSync ^js (.getBuiltinModule js/process "fs")
                              "resources/templates/index.mustache" "utf8")]
      (->> (re-seq #"<script>([\s\S]*?)</script>" html)
           (map second)
           (some #(when (str/includes? % storage-key) %))))))

(defn- run-early-script
  "Runs the script of the index page at `href`. Returns what it leaves for the
  app, or nil."
  [href storage fetch]
  (let [page #js {}]
    ((js/Function. "globalThis" "location" "localStorage" "fetch" @early-script)
     page (js/URL. href) storage fetch)
    (unchecked-get page "earlyFileFetch")))

(defn- make-storage
  [items]
  #js {:getItem #(get @items % nil)
       :setItem #(swap! items assoc %1 %2)})

(defn- make-response
  [revn etag]
  (let [response (http-mock/make-transit-response {:revn revn})]
    (some->> etag (.set (.-headers ^js response) "etag"))
    response))

(defn- ^:async with-page
  "Calls `run` with the state of a page: the etags the app sent in the
  requests of a file, the etag of the file in the server, that has revision
  2, and what is in the storage."
  [run]
  (let [requests (atom [])
        current  (atom "same")
        items    (atom {})
        previous (js/Object.getOwnPropertyDescriptor js/globalThis "localStorage")
        fetch    (http-mock/install-fetch-mock!
                  (fn [_ ^js opts]
                    (let [etag (unchecked-get (.-headers opts) "if-none-match")]
                      (swap! requests conj etag)
                      (js/Promise.resolve
                       (if (= etag @current)
                         (js/Response. nil #js {:status 304})
                         (make-response 2 @current))))))]
    (js/Object.defineProperty js/globalThis "localStorage"
                              #js {:value (make-storage items) :configurable true})
    (try
      (await (mock/with-mocks* {cf/public-uri (u/uri "https://example.test/penpot/")}
               (await (run requests current items))))
      (finally
        (http-mock/restore-fetch! fetch)
        (js-delete js/globalThis "earlyFileFetch")
        (if previous
          (js/Object.defineProperty js/globalThis "localStorage" previous)
          (js-delete js/globalThis "localStorage"))))))

(defn- open
  "Promise of the revision of the file the app opens."
  [id & {:keys [features early?] :or {features #{"a" "b"} early? true}}]
  (->> (rp/cmd! :get-file (with-meta {:id id :features features}
                            {::rp/early? early?}))
       (rx/map :revn)
       (async/->promise)))

(t/deftest ^:async index-page-repeats-the-request-of-the-app
  (await
   (with-page
     (^:async fn [requests current items]
       (let [id    (uuid/next)
             calls (atom [])
             read? (atom false)
             fetch (fn [url opts]
                     (swap! calls conj [url opts])
                     (let [^js response (make-response 1 "same")
                           read         (.bind (.-arrayBuffer response) response)]
                       (set! (.-arrayBuffer response) #(do (reset! read? true) (read)))
                       (js/Promise.resolve response)))
             visit #(run-early-script % (make-storage items) fetch)
             page  "https://example.test/penpot/"]
         (t/is (nil? (visit (str page "?screen=workspace&file-id=" id))) "no file has been opened")
         (t/is (= 2 (await (open id))))

         (doseq [url ["?screen=workspace&team-id=1&file-id=" "#/workspace?team-id=1&file-id="]]
           (reset! calls [])
           (reset! requests [])
           (reset! current "same")
           (let [^js early  (visit (str page url id))
                 [url opts] (first @calls)]
             (t/is (= 1 (count @calls)))
             (t/is (= {"id" (str id) "url" url}
                      (js->clj (js/JSON.parse (get @items storage-key))))
                   "nothing else is saved")
             (t/is (str/starts-with? url (str page "api/main/methods/get-file?id=" id)))
             (t/is (= "include" (.-credentials ^js opts)))
             (await (.-response early))
             (t/is (true? @read?) "the body is read before the app asks for it")

             (unchecked-set js/globalThis "earlyFileFetch" early)
             (t/is (= 1 (await (open id))) "the app takes the early response")
             (t/is (= 2 (await (open id))) "only once")
             (t/is (= ["same" nil] @requests)))

           (t/testing "the file changed since"
             (let [^js early (visit (str page url id))]
               (reset! current "changed")
               (reset! requests [])
               (unchecked-set js/globalThis "earlyFileFetch" early)
               (t/is (= 2 (await (open id))))
               (t/is (= ["same"] @requests) "with a single request"))))

         (reset! calls [])
         (doseq [href [(str page "?screen=workspace&file-id=" (uuid/next))
                       (str page "?screen=viewer&file-id=" id)
                       (str page "#/view?file-id=" id)
                       (str page "?screen=workspace&file-id=" id "#/dashboard")
                       (str "https://example.test/other/?screen=workspace&file-id=" id)
                       (str "https://evil.test/penpot/?screen=workspace&file-id=" id)
                       page]]
           (t/is (nil? (visit href)) href))
         (swap! items assoc storage-key "{broken")
         (t/is (nil? (visit (str page "?screen=workspace&file-id=" id))))
         (t/is (nil? (run-early-script (str page "?screen=workspace&file-id=" id) nil fetch)))
         (t/is (empty? @calls)))))))

(t/deftest ^:async app-makes-its-own-request-without-a-usable-early-response
  (await
   (with-page
     (^:async fn [requests _ items]
       (let [id    (uuid/next)
             early (fn [answer]
                     (reset! requests [])
                     (unchecked-set js/globalThis "earlyFileFetch"
                                    (run-early-script (str "https://example.test/penpot/?screen=workspace&file-id=" id)
                                                      (make-storage items) answer)))
             ok    #(js/Promise.resolve (make-response 1 "same"))]
         (await (open id))
         (doseq [answer [#(js/Promise.reject (js/TypeError. "Failed to fetch"))
                         #(js/Promise.resolve (js/Response. "" #js {:status 401}))
                         #(js/Promise.resolve (js/Response. "" #js {:status 404}))
                         #(js/Promise.resolve (make-response 1 nil))]]
           (early answer)
           (t/is (= 2 (await (open id))))
           (t/is (= [nil] @requests)))

         (t/testing "for other features"
           (early ok)
           (t/is (= 2 (await (open id :features #{"a"}))))
           (t/is (= [nil] @requests))
           (t/is (nil? (unchecked-get js/globalThis "earlyFileFetch")) "nor is it kept for later")
           (await (open id)))

         (t/testing "in a request that does not ask for it"
           (early ok)
           (t/is (= 2 (await (open id :early? false))))
           (t/is (some? (unchecked-get js/globalThis "earlyFileFetch")))))))))

(t/deftest ^:async only-the-first-read-of-a-file-is-early
  (let [team-id (uuid/next)
        file-id (uuid/next)
        load-id (uuid/next)
        opening {:current-file-id file-id :workspace-load-id load-id}
        restore {:id (uuid/next) :opening opening :replaced {:revn 1 :vern 0}}
        early   (^:async fn [event]
                  (let [asked (atom nil)
                        store (ptk/store {:state (merge opening
                                                        {:teams {team-id {:id team-id :features #{}}}
                                                         :current-team-id team-id
                                                         :workspace-versions {:restore-read restore}})})]
                    (await
                     (mock/with-mocks*
                       {rp/cmd! (mock/stub (fn [cmd params]
                                             (when (= :get-file cmd)
                                               (reset! asked params))
                                             (rx/empty)))}
                       (ptk/emit! store event)
                       (await (async/wait-for #(some? @asked) "the file is requested"))))
                    (rx/dispose! store)
                    [(::rp/early? (meta @asked)) (::rp/cache (meta @asked)) (sorted? (:features @asked))]))]
    (t/is (= [true nil true] (await (early (dw/initialize-file team-id file-id)))))
    (t/is (= [false "no-store" true] (await (early (dw/initialize-file team-id file-id restore)))))))
