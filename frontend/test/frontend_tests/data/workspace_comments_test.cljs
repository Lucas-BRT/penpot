;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.data.workspace-comments-test
  (:require
   [app.common.geom.point :as gpt]
   [app.common.geom.shapes :as gsh]
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.time :as ct]
   [app.common.uuid :as uuid]
   [app.main.data.changes :as dch]
   [app.main.data.comments :as dcmt]
   [app.main.data.helpers :as dsh]
   [app.main.data.workspace.comments :as dwcm]
   [app.main.data.workspace.edition :as dwe]
   [app.main.data.workspace.pages :as dwpg]
   [app.main.data.workspace.shapes :as dwsh]
   [app.main.data.workspace.undo :as dwu]
   [app.main.repo :as rp]
   [app.main.streams :as ms]
   [app.main.worker :as mw]
   [app.util.mouse :as mse]
   [beicon.v2.core :as rx]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.async :as async]
   [frontend-tests.helpers.mock :as mock]
   [frontend-tests.helpers.state :as ths]
   [frontend-tests.tokens.helpers.state :as tohs]
   [potok.v2.core :as ptk]))

(t/use-fixtures :each {:before cthi/reset-idmap!})

(t/deftest test-handle-interrupt-draft
  (t/async
    done
    (let [event  (dwcm/handle-interrupt)
          state  {:comments-local {:draft {:id "draft-id"}}}
          result (ptk/watch event state (rx/empty))]
      (->> result
           (rx/subs!
            (fn [evt]
              (t/is (= ::dcmt/close-comment-thread (ptk/type evt))))
            (fn [err]
              (done)
              (js/console.error err)
              (t/do-report {:type :error :message "Stream error" :actual err}))
            (fn [_]
              (done)))))))

(t/deftest test-handle-interrupt-open
  (t/async
    done
    (let [event  (dwcm/handle-interrupt)
          state  {:comments-local {:open {:id "thread-id"}}}
          result (ptk/watch event state (rx/empty))]
      (->> result
           (rx/subs!
            (fn [evt]
              (t/is (= ::dcmt/close-comment-thread (ptk/type evt))))
            (fn [err]
              (done)
              (js/console.error err)
              (t/do-report {:type :error :message "Stream error" :actual err}))
            (fn [_]
              (done)))))))

(t/deftest test-handle-interrupt-comments-mode
  (t/async
    done
    (let [event  (dwcm/handle-interrupt)
          state  {:workspace-drawing {:tool :comments}}
          result (ptk/watch event state (rx/empty))]
      (->> result
           (rx/subs!
            (fn [evt]
              (t/is (= ::dwe/clear-edition-mode (ptk/type evt))))
            (fn [err]
              (done)
              (js/console.error err)
              (t/do-report {:type :error :message "Stream error" :actual err}))
            (fn [_]
              (done)))))))

(t/deftest test-handle-interrupt-noop
  (t/async
    done
    (let [event    (dwcm/handle-interrupt)
          state    {}
          result   (ptk/watch event state (rx/empty))
          emitted? (atom false)]
      (->> result
           (rx/subs!
            (fn [_]
              (reset! emitted? true))
            (fn [err]
              (done)
              (js/console.error err)
              (t/do-report {:type :error :message "Stream error" :actual err}))
            (fn [_]
              (t/is (false? @emitted?) "should not emit any events")
              (done)))))))

(defn- ^:async retrieve-threads-outcome
  "Runs the watch of `retrieve-comment-threads` with `rp/cmd!` failing with an
  error of `type`: `:resolved` or `:rejected`."
  [type]
  (await (mock/with-mocks*
           {rp/cmd! (mock/stub (fn [_cmd _params]
                                 (rx/throw (ex-info "http error" {:type type}))))}
           (try
             (await (async/observe (ptk/watch (dcmt/retrieve-comment-threads (uuid/next)) {} nil)))
             :resolved
             (catch js/Error _ :rejected)))))

;; Scenario: the comment threads are fetched when a page opens while the
;; backend restarts. Proves: no error page; other errors are reported.
(t/deftest ^:async comment-threads-skip-an-unreachable-backend
  (t/is (= :resolved (await (retrieve-threads-outcome :bad-gateway))))
  (t/is (= :rejected (await (retrieve-threads-outcome :server)))))

;; ---- Threads on a layer

(defn- ^:async with-board
  "Runs `test-fn` on a store with a board of 200x200 that has a card at 20,20
  of 100x100 with an icon at 40,40 of 20x20, and one comment thread on the
  icon, in its center. `test-fn` receives the store and the function `sent`,
  which returns the parameters of the calls made to a command."
  [test-fn]
  (let [file    (-> (cthf/sample-file :file1)
                    (ctho/add-frame :board :x 0 :y 0 :width 200 :height 200)
                    (ctho/add-frame :card :parent-label :board :name "Card"
                                    :x 20 :y 20 :width 100 :height 100)
                    (cths/add-sample-shape :icon :type :rect :parent-label :card :name "Icon"
                                           :x 40 :y 40 :width 20 :height 20))
        page-id (cthf/current-page-id file)
        thread  {:id           (cthi/new-id! :thread)
                 :page-id      page-id
                 :file-id      (:id file)
                 :project-id   (uuid/next)
                 :owner-id     (uuid/next)
                 :page-name    "Page"
                 :file-name    "File"
                 :seqn         1
                 :content      "Comment"
                 :participants #{}
                 :created-at   (ct/now)
                 :modified-at  (ct/now)
                 :position     (gpt/point 50 50)
                 :frame-id     (cthi/id :card)
                 :shape-id     (cthi/id :icon)
                 :shape-offset (gpt/point 0.5 0.5)
                 :shape-name   "Icon"}
        store   (ths/setup-store file {:renderer :svg})
        calls   (atom [])
        sent    (fn [cmd]
                  (into [] (comp (filter #(= cmd (first %))) (map second)) @calls))]
    (try
      (await
       (mock/with-mocks*
         {rp/cmd! (mock/stub (fn [cmd params]
                               (swap! calls conj [cmd params])
                               (->> (case cmd
                                      :create-comment-thread (rx/of {:id (:id thread) :file-id (:id file)})
                                      :get-comment-threads   (rx/of [thread])
                                      :get-comment-thread    (rx/of thread)
                                      (rx/of nil))
                                    (rx/observe-on :async))))
          mw/ask!  (mock/stub (constantly (rx/empty)))}
         (ptk/emit! store
                    (tohs/watch-undo-stack)
                    (dwcm/watch-comment-thread-position-changes (rx/subject))
                    (dcmt/retrieve-comment-threads (:id file)))
         (await (async/wait-for-store store #(seq (:comment-threads @store)) "the thread is loaded"))
         (await (test-fn store sent))))
      (finally (rx/dispose! store)))))

(defn- get-thread
  [store]
  (get-in @store [:comment-threads (cthi/id :thread)]))

(defn- get-page-pin
  [store]
  (get-in (dsh/lookup-page @store) [:comment-thread-positions (cthi/id :thread)]))

(defn- at?
  [store x y]
  (gpt/close? (gpt/point x y) (:position (get-thread store))))

(defn- move-shape
  [label dx dy]
  (dwsh/update-shapes [(cthi/id label)] #(gsh/move % (gpt/point dx dy))))

(t/deftest ^:async a-new-thread-is-saved-with-its-layer
  (await
   (with-board
     (^:async fn [store sent]
       (ptk/emit! store (dcmt/create-thread-on-workspace
                         {:page-id  (:current-page-id @store)
                          :file-id  (:current-file-id @store)
                          :position (gpt/point 45 50)
                          :content  "New"
                          :shape-id (cthi/id :icon)}))
       (await (async/wait-for #(seq (sent :create-comment-thread)) "the thread is sent"))
       (let [params (first (sent :create-comment-thread))]
         (t/is (= (cthi/id :icon) (:shape-id params)))
         (t/is (= "Icon" (:shape-name params)))
         (t/is (gpt/close? (gpt/point 0.25 0.5) (:shape-offset params)))
         (t/is (= (cthi/id :card) (:frame-id params))))))))

(t/deftest ^:async a-new-thread-without-a-layer-is-saved-as-before
  (await
   (with-board
     (^:async fn [store sent]
       (ptk/emit! store (dcmt/create-thread-on-workspace
                         {:page-id  (:current-page-id @store)
                          :file-id  (:current-file-id @store)
                          :position (gpt/point 180 180)
                          :content  "New"}))
       (await (async/wait-for #(seq (sent :create-comment-thread)) "the thread is sent"))
       (let [params (first (sent :create-comment-thread))]
         (t/is (nil? (:shape-id params)))
         (t/is (= (cthi/id :board) (:frame-id params))))))))

(t/deftest ^:async a-thread-follows-its-layer-and-is-saved-once
  (await
   (with-board
     (^:async fn [store sent]
       (ptk/emit! store (move-shape :icon 5 0) (move-shape :icon 5 0))
       (await (async/wait-for #(at? store 60 50) "the pin follows the layer"))
       (t/is (gpt/close? (gpt/point 60 50) (:position (get-page-pin store))))
       (await (async/wait-for #(seq (sent :update-comment-thread-position)) "the pin is saved"))
       (await (async/settle))
       (let [calls (sent :update-comment-thread-position)]
         (t/is (= 1 (count calls)))
         (t/is (gpt/close? (gpt/point 60 50) (:position (first calls))))
         (t/is (= (cthi/id :icon) (:shape-id (first calls)))))
       (t/is (= 2 (count (get-in @store [:workspace-undo :items])))
             "following the layer adds nothing to History")))))

(t/deftest ^:async a-remote-change-moves-the-pin-without-saving-it
  (await
   (with-board
     (^:async fn [store sent]
       (let [icon (gsh/move (get (dsh/lookup-page-objects @store) (cthi/id :icon)) (gpt/point 10 0))]
         (ptk/emit! store (dch/commit
                           {:source :remote
                            :file-id (:current-file-id @store)
                            :file-revn 0
                            :file-vern 0
                            :save-undo? false
                            :undo-changes []
                            :redo-changes [{:type :mod-obj
                                            :id (cthi/id :icon)
                                            :page-id (:current-page-id @store)
                                            :operations [{:type :set :attr :x :val (:x icon)}
                                                         {:type :set :attr :selrect :val (:selrect icon)}
                                                         {:type :set :attr :points :val (:points icon)}]}]})))
       (await (async/wait-for #(at? store 60 50) "the pin follows the layer"))
       ;; Longer than the wait before saving
       (await (js/Promise. (fn [resolve] (js/setTimeout resolve 600))))
       (t/is (empty? (sent :update-comment-thread-position)))))))

(t/deftest ^:async a-thread-of-a-deleted-layer-stays-and-undo-attaches-it-again
  (await
   (with-board
     (^:async fn [store _]
       (ptk/emit! store (dwsh/delete-shapes #{(cthi/id :icon)}))
       (await (async/wait-for #(nil? (:shape-name (get-thread store))) "the layer is gone"))
       (t/is (at? store 50 50))
       (t/is (= (cthi/id :card) (:frame-id (get-thread store))))

       ;; The board still moves the pin that was left on it
       (ptk/emit! store dwu/undo)
       (await (async/wait-for #(= "Icon" (:shape-name (get-thread store))) "the layer is back"))
       (ptk/emit! store (move-shape :icon 10 0))
       (await (async/wait-for #(at? store 60 50) "the pin follows the layer again"))))))

(t/deftest ^:async a-thread-of-a-deleted-board-goes-to-the-one-behind
  (await
   (with-board
     (^:async fn [store _]
       (ptk/emit! store (dwsh/delete-shapes #{(cthi/id :card)}))
       (await (async/wait-for #(= (cthi/id :board) (:frame-id (get-thread store)))
                              "the thread is on the board behind"))
       (t/is (at? store 50 50))
       (ptk/emit! store dwu/undo)
       (await (async/wait-for #(= (cthi/id :card) (:frame-id (get-thread store)))
                              "the thread is on its board again"))
       (t/is (= "Icon" (:shape-name (get-thread store))))))))

(t/deftest ^:async changing-the-layer-keeps-the-pin-and-undo-returns-to-the-previous-one
  (await
   (with-board
     (^:async fn [store sent]
       (ptk/emit! store (dwcm/update-comment-thread-layer (get-thread store) (cthi/id :card)))
       (await (async/wait-for #(= "Card" (:shape-name (get-thread store))) "the layer changes"))
       (t/is (at? store 50 50))
       (t/is (= (cthi/id :card) (:shape-id (get-page-pin store))))
       (t/is (= (cthi/id :card) (:shape-id (last (sent :update-comment-thread-position)))))

       (ptk/emit! store dwu/undo)
       (await (async/wait-for #(= "Icon" (:shape-name (get-thread store))) "undo returns to the icon"))
       (t/is (= (cthi/id :icon) (:shape-id (last (sent :update-comment-thread-position)))))))))

(t/deftest ^:async dragging-the-pin-inside-its-layer-keeps-it
  (await
   (with-board
     (^:async fn [store sent]
       (ptk/emit! store (dwcm/update-comment-thread-position (get-thread store) [45 50]))
       (await (async/wait-for #(at? store 45 50) "the pin moves"))
       (let [params (last (sent :update-comment-thread-position))]
         (t/is (= (cthi/id :icon) (:shape-id params)))
         (t/is (gpt/close? (gpt/point 0.25 0.5) (:shape-offset params))))))))

(t/deftest ^:async dragging-the-pin-out-of-every-layer-detaches-it-and-undo-attaches-it
  (await
   (with-board
     (^:async fn [store sent]
       (ptk/emit! store (dwcm/update-comment-thread-position (get-thread store) [180 180]))
       (await (async/wait-for #(at? store 180 180) "the pin moves"))
       (t/is (nil? (:shape-id (get-thread store))))
       (t/is (nil? (:shape-id (get-page-pin store))))
       (t/is (nil? (:shape-id (last (sent :update-comment-thread-position)))))

       (ptk/emit! store dwu/undo)
       (await (async/wait-for #(at? store 50 50) "undo returns the pin"))
       (t/is (= (cthi/id :icon) (:shape-id (get-thread store))))))))

(t/deftest ^:async moving-the-board-of-an-attached-thread-does-not-move-it-twice
  (await
   (with-board
     (^:async fn [store _]
       (let [emitted (atom [])]
         (->> (ptk/watch (ptk/event ::dwcm/move-frame-comment-threads #{(cthi/id :card)}) @store nil)
              (rx/subs! #(swap! emitted conj %)))
         (await (async/settle))
         (t/is (empty? @emitted)))))))

(t/deftest ^:async duplicating-a-page-leaves-its-threads-on-the-original
  (await
   (with-board
     (^:async fn [store _]
       (let [page-id (:current-page-id @store)]
         (ptk/emit! store (dwpg/duplicate-page page-id))
         (await (async/wait-for-store store #(= 2 (count (:pages (dsh/lookup-file-data @store)))) "the page is duplicated"))
         (let [copy-id (peek (:pages (dsh/lookup-file-data @store)))]
           (t/is (empty? (:comment-thread-positions (dsh/lookup-page @store copy-id))))
           (t/is (seq (:comment-thread-positions (dsh/lookup-page @store page-id))))))))))

(t/deftest ^:async a-click-with-the-comments-tool-marks-the-layer-that-it-selects
  (await
   (with-board
     (^:async fn [store _]
       (ptk/emit! store
                  (dwcm/initialize-comments (:current-file-id @store))
                  #(assoc-in % [:workspace-drawing :tool] :comments))
       (rx/push! ms/mouse-position (gpt/point 50 50))
       (ptk/emit! store (assoc (mse/->MouseEvent :click false false false false)
                               :shape-id (cthi/id :card)))
       (await (async/wait-for #(get-in @store [:comments-local :draft]) "the draft opens"))
       (t/is (= {:shape-id (cthi/id :card) :position (gpt/point 50 50)}
                (select-keys (get-in @store [:comments-local :draft]) [:shape-id :position])))
       (ptk/emit! store ::dwcm/finalize)))))
