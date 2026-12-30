;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.plugins.comments-test
  (:require
   [app.common.geom.point :as gpt]
   [app.common.geom.shapes :as gsh]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.time :as ct]
   [app.common.uuid :as uuid]
   [app.main.data.comments :as dc]
   [app.main.repo :as rp]
   [app.main.store :as st]
   [app.plugins.comments :as comments]
   [app.plugins.page :as page]
   [app.plugins.register :as r]
   [beicon.v2.core :as rx]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.mock :as mock]
   [frontend-tests.helpers.state :as ths]
   [potok.v2.core :as ptk]))

(def ^:private plugin-id "00000000-0000-0000-0000-000000000000")

(t/deftest comment-thread-remove-allows-the-owner
  (t/async done
    (let [owner-id  (random-uuid)
          file-id   (random-uuid)
          page-id   (random-uuid)
          thread-id (random-uuid)
          emitted   (atom nil)
          thread    (comments/comment-thread-proxy
                     plugin-id
                     file-id
                     page-id
                     {:id thread-id :owner-id owner-id})]
      (set! st/state (atom {:profile {:id owner-id}}))
      (mock/with-mocks
        {r/check-permission (constantly true)
         dc/delete-comment-thread-on-workspace
         (mock/stub (fn [params callback]
                      (callback)
                      [:delete-thread params]))
         st/emit! (mock/stub (fn [event] (reset! emitted event)))}
        (fn [done']
          (let [result (.remove thread)]
            (t/is (instance? js/Promise result))
            (t/is (= [:delete-thread {:id thread-id}] @emitted))
            (done')))
        done))))

(t/deftest page-remove-comment-thread-emits-delete-event
  (t/async done
    (let [file-id   (random-uuid)
          page-id   (random-uuid)
          thread-id (random-uuid)
          emitted   (atom nil)
          page      (page/page-proxy plugin-id file-id page-id)
          thread    (comments/comment-thread-proxy
                     plugin-id
                     file-id
                     page-id
                     {:id thread-id :owner-id (random-uuid)})]
      (mock/with-mocks
        {r/check-permission (constantly true)
         dc/delete-comment-thread-on-workspace
         (mock/stub (fn [params callback]
                      (callback)
                      [:delete-thread params]))
         st/emit! (mock/stub (fn [event] (reset! emitted event)))}
        (fn [done']
          (let [result (.removeCommentThread page thread)]
            (t/is (instance? js/Promise result))
            (t/is (= [:delete-thread {:id thread-id}] @emitted))
            (done')))
        done))))

(defn- setup-page
  "Sets the store to a page with an icon at 10,10 of 20x20."
  []
  (let [store (ths/setup-store (-> (cthf/sample-file :file1)
                                   (cths/add-sample-shape :icon :type :rect :name "Icon"
                                                          :x 10 :y 10 :width 20 :height 20))
                               {:renderer :svg})]
    (set! st/state store)
    (page/page-proxy plugin-id (:current-file-id @store) (:current-page-id @store))))

(defn- thread-on-icon
  [page]
  (comments/comment-thread-proxy plugin-id
                                 (:current-file-id @st/state)
                                 (:current-page-id @st/state)
                                 {:id           (uuid/next)
                                  :page-id      (:current-page-id @st/state)
                                  :frame-id     uuid/zero
                                  :position     (gpt/point 20 20)
                                  :shape-id     (some-> (.getShapeById page (str (cthi/id :icon))) (.-id) (uuid/uuid))
                                  :shape-offset (gpt/point 0.5 0.5)}))

(defn- update-icon
  [f & args]
  (let [{:keys [current-file-id current-page-id]} @st/state]
    (swap! st/state update-in [:files current-file-id :data :pages-index current-page-id :objects]
           #(apply f % (cthi/id :icon) args))))

(t/deftest comment-thread-shape-is-the-layer-and-the-position-follows-it
  (let [page   (setup-page)
        thread (thread-on-icon page)]
    (t/is (= (str (cthi/id :icon)) (.. thread -shape -id)))
    (t/is (= 20 (.. thread -position -x)))
    (set! st/state (atom @st/state))
    (update-icon update gsh/move (gpt/point 5 0))
    (t/is (= 25 (.. thread -position -x)))))

(t/deftest comment-thread-shape-is-null-without-the-layer
  (let [page   (setup-page)
        thread (thread-on-icon page)
        plain  (comments/comment-thread-proxy plugin-id
                                              (:current-file-id @st/state)
                                              (:current-page-id @st/state)
                                              {:id (uuid/next) :position (gpt/point 0 0)})]
    (set! st/state (atom @st/state))
    (update-icon dissoc)
    (t/is (nil? (.-shape thread)))
    (t/is (= 20 (.. thread -position -x)))
    (t/is (nil? (.-shape plain)))))

(defn- add-thread
  "Calls `addCommentThread` with `args` and returns the parameters of the new
  thread, or nil when it is rejected."
  [done page args check]
  (let [params (atom nil)]
    (mock/with-mocks
      {r/check-permission (constantly true)
       dc/create-thread-on-workspace
       (mock/stub (fn [data callback _open?]
                    (reset! params data)
                    (callback data)
                    (with-meta [:create-thread] {})))
       st/emit! (mock/stub (fn [_] nil))}
      (fn [done']
        (.apply (.-addCommentThread page) page (into-array args))
        (check @params)
        (done'))
      done)))

(t/deftest page-add-comment-thread-on-a-shape
  (t/async done
    (let [page (setup-page)
          icon (.getShapeById page (str (cthi/id :icon)))]
      (add-thread done page ["Hello" #js {:x 12 :y 14} icon]
                  (fn [params]
                    (t/is (= (cthi/id :icon) (:shape-id params)))
                    (t/is (= (gpt/point 12 14) (:position params))))))))

(t/deftest page-add-comment-thread-rejects-what-is-not-a-shape-of-the-page
  (t/async done
    (add-thread done (setup-page) ["Hello" #js {:x 12 :y 14} #js {:id "x"}]
                (fn [params] (t/is (nil? params))))))

;; Scenario: a plugin moves a thread that the workspace shows, out of its
;; layer. Proves: the thread has the new position and no layer at once.
(t/deftest comment-thread-position-can-be-read-after-it-is-set
  (t/async done
    (let [page    (setup-page)
          file-id (:current-file-id @st/state)
          page-id (:current-page-id @st/state)
          data    {:id           (uuid/next)
                   :page-id      page-id
                   :file-id      file-id
                   :project-id   (uuid/next)
                   :owner-id     (uuid/next)
                   :page-name    "Page"
                   :file-name    "File"
                   :seqn         1
                   :content      "Comment"
                   :participants #{}
                   :created-at   (ct/now)
                   :modified-at  (ct/now)
                   :frame-id     uuid/zero
                   :position     (gpt/point 20 20)
                   :shape-id     (cthi/id :icon)
                   :shape-offset (gpt/point 0.5 0.5)}
          thread  (comments/comment-thread-proxy plugin-id file-id page-id data)]
      (t/is (some? page))
      (ptk/emit! st/state #(assoc-in % [:comment-threads (:id data)] data))
      (mock/with-mocks
        {r/check-permission (constantly true)
         rp/cmd!            (mock/stub (fn [_ _] (rx/of nil)))
         st/emit!           (mock/stub (fn [event] (ptk/emit! st/state event)))}
        (fn [done']
          (set! (.-position thread) #js {:x 100 :y 120})
          (t/is (= 100 (.. thread -position -x)))
          (t/is (= 120 (.. thread -position -y)))
          (t/is (nil? (.-shape thread)))
          (done'))
        done))))
