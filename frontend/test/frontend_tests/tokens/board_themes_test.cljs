;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.tokens.board-themes-test
  "A board with a theme of its own sets its tokens with it, whatever edit
  leaves a shape under it."
  (:require
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.test-helpers.tokens :as tho]
   [app.common.types.tokens-lib :as ctob]
   [app.common.types.tokens-status :as ctos]
   [app.main.data.workspace.shapes :as dwsh]
   [app.main.data.workspace.tokens.board-themes :as dwtbt]
   [app.main.data.workspace.tokens.library-edit :as dwtl]
   [app.main.data.workspace.tokens.lookup :as lookup]
   [app.main.data.workspace.tokens.propagation :as dwtp]
   [app.main.data.workspace.undo :as dwu]
   [app.main.store :as st]
   [beicon.v2.core :as rx]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.async :as async]
   [frontend-tests.helpers.mock :as mock]
   [frontend-tests.helpers.pages :as thp]
   [frontend-tests.helpers.state :as ths]
   [frontend-tests.helpers.wasm :as thw]
   [frontend-tests.tokens.helpers.state :as tohs]
   [potok.v2.core :as ptk]))

(t/use-fixtures :each
  {:before (fn []
             (thp/reset-idmap!)
             (thw/setup-wasm-mocks!))
   :after  thw/teardown-wasm-mocks!})

(defn- radius-token
  [label value]
  (ctob/make-token {:id (thi/new-id! label) :name "radius" :value value :type :border-radius}))

(defn- setup-file
  "The theme `light`, active, gives `radius` 8, and `dark` gives it 16. A
  board holds `rect-1` and `rect-2` is out of it, both with `radius`."
  []
  (-> (tho/sample-file-with-tokens
       :lib-fn #(-> %
                    (ctob/add-set (ctob/make-token-set :id (thi/new-id! :light-set) :name "light"))
                    (ctob/add-set (ctob/make-token-set :id (thi/new-id! :dark-set) :name "dark"))
                    (ctob/add-token (thi/id :light-set) (radius-token :light-radius "8"))
                    (ctob/add-token (thi/id :dark-set) (radius-token :dark-radius "16"))
                    (ctob/add-theme (ctob/make-token-theme :id (thi/new-id! :light) :group "mode" :name "Light" :sets #{"light"}))
                    (ctob/add-theme (ctob/make-token-theme :id (thi/new-id! :dark) :group "mode" :name "Dark" :sets #{"dark"})))
       :status-fn #(ctos/set-tokens-status % #{(thi/id :light)} #{(thi/id :light-set)}))
      (ctho/add-frame :board)
      (ctho/add-rect :rect-1 :parent-label :board :applied-tokens {:r1 "radius"})
      (ctho/add-rect :rect-2 :applied-tokens {:r1 "radius"})))

(defn- radii
  [store]
  (let [file (ths/get-file-from-state @store)]
    [(:r1 (cths/get-shape file :rect-1))
     (:r1 (cths/get-shape file :rect-2))]))

(defn- ^:async wait-radii
  [store expected]
  (await (async/wait-for-store store #(= expected (radii store)) (str "radii " expected)))
  (t/is (= expected (radii store))))

(defn- ^:async with-store
  "Runs `check`, async, with a store of the file whose tokens are set."
  [check]
  (let [file  (setup-file)
        store (ths/setup-store file)]
    (await
     (mock/with-mocks* {st/state store st/stream (ptk/input-stream store)}
       (st/emit! (tohs/watch-undo-stack)
                 (dwtbt/initialize (:id file))
                 (dwtp/propagate-workspace-tokens))
       (await (wait-radii store [8 8]))
       (st/emit! dwu/reinitialize-undo)
       (await (check store))
       (st/emit! (dwtbt/finalize))))
    (rx/dispose! store)))

(t/deftest ^:async test-theme-of-a-board-sets-its-children
  (await (with-store
           (^:async fn [store]
             (st/emit! (dwtbt/set-board-theme [(thi/id :board)] (thi/id :dark)))
             (await (wait-radii store [16 8]))))))

(t/deftest ^:async test-one-undo-takes-the-theme-and-its-values-back
  (await (with-store
           (^:async fn [store]
             (st/emit! (dwtbt/set-board-theme [(thi/id :board)] (thi/id :dark)))
             (await (wait-radii store [16 8]))
             (st/emit! dwu/undo)
             (await (wait-radii store [8 8]))
             (t/is (nil? (:token-theme (cths/get-shape (ths/get-file-from-state @store) :board))))))))

(t/deftest ^:async test-removing-the-theme-gives-the-values-of-the-file
  (await (with-store
           (^:async fn [store]
             (st/emit! (dwtbt/set-board-theme [(thi/id :board)] (thi/id :dark)))
             (await (wait-radii store [16 8]))
             (st/emit! (dwtbt/set-board-theme [(thi/id :board)] nil))
             (await (wait-radii store [8 8]))))))

(t/deftest ^:async test-a-shape-moved-into-the-board-takes-its-theme
  (await (with-store
           (^:async fn [store]
             (st/emit! (dwtbt/set-board-theme [(thi/id :board)] (thi/id :dark)))
             (await (wait-radii store [16 8]))
             (st/emit! (dwsh/relocate-shapes #{(thi/id :rect-2)} (thi/id :board) 0))
             (await (wait-radii store [16 16]))))))

(t/deftest ^:async test-editing-the-token-of-the-theme-updates-the-board
  (await (with-store
           (^:async fn [store]
             (st/emit! (dwtbt/set-board-theme [(thi/id :board)] (thi/id :dark)))
             (await (wait-radii store [16 8]))
             (st/emit! (dwtl/update-token (thi/id :dark-set) (thi/id :dark-radius) {:value "20"}))
             (await (wait-radii store [20 8]))))))

(t/deftest ^:async geometry-only-edit-skips-theme-scan
  (await (with-store
           (^:async fn [store]
             (let [scans (atom 0)
                   orig  lookup/used-themes]
               (await
                (mock/with-mocks* {lookup/used-themes (fn [objects]
                                                        (swap! scans inc)
                                                        (orig objects))}
                  (st/emit! (dwsh/update-shapes [(thi/id :rect-1)] #(assoc % :x 50)))
                  (await (async/wait-for-store store #(= 50 (:x (cths/get-shape (ths/get-file-from-state @store) :rect-1)))
                                               "rect moved"))
                  (await (async/settle))
                  (t/is (zero? @scans)))))))))
