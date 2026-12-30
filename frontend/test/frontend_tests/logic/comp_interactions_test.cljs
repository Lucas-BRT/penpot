;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.logic.comp-interactions-test
  "The interactions of a main in its copies, with the events of the prototype
  tab and the real `dwl/watch-component-changes`."
  (:require
   [app.common.test-helpers.components :as cthc]
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.main.data.helpers :as dsh]
   [app.main.data.workspace :as dw]
   [app.main.data.workspace.interactions :as dwi]
   [app.main.data.workspace.libraries :as dwl]
   [app.main.data.workspace.pages :as dwpg]
   [app.main.data.workspace.thumbnails-wasm :as dwt.wasm]
   [app.main.data.workspace.undo :as dwu]
   [app.main.refs :as refs]
   [app.main.store :as st]
   [beicon.v2.core :as rx]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.async :as async]
   [frontend-tests.helpers.mock :as mock]
   [frontend-tests.helpers.pages :as thp]
   [frontend-tests.helpers.state :as ths]
   [frontend-tests.helpers.wasm :as thw]
   [okulary.core :as l]
   [potok.v2.core :as ptk]))

(t/use-fixtures :each
  {:before (fn []
             (thp/reset-idmap!)
             (thw/setup-wasm-mocks!))
   :after  thw/teardown-wasm-mocks!})

(defn- setup-file
  []
  (-> (cthf/sample-file :file1)
      (cths/add-sample-shape :home {:type :frame :name "Home"})
      (ctho/add-frame :main)
      (cths/add-sample-shape :trigger {:type :rect :name "Trigger" :parent-label :main})
      (cths/add-sample-shape :popup {:type :frame :name "Popup" :parent-label :main})
      (cthc/make-component :component :main)
      (cthc/instantiate-component :component :copy :children-labels [:copy-trigger :copy-popup])))

(defn- noop-render-thumbnail
  [& _]
  (ptk/reify ::noop-render-thumbnail
    ptk/WatchEvent
    (watch [_ _ _] (rx/empty))))

(t/deftest ^:async the-interactions-of-a-main-reach-the-copies-that-do-not-override-them
  (let [file    (setup-file)
        store   (ths/setup-store file)
        shape   #(cths/get-shape (ths/get-file-from-state @store) %)
        targets #(mapv :destination (:interactions (shape %)))
        leads?  (fn [label dest] #(= [(cthi/id dest)] (targets label)))]
    (await
     (mock/with-mocks*
       {refs/workspace-data       (l/derived dsh/lookup-file-data store)
        st/state                  store
        dwt.wasm/render-thumbnail noop-render-thumbnail}

       (ptk/emit! store
                  (dw/initialize-edit-watchers)
                  (dwl/watch-component-changes))

       ;; a new one in the main, to a board of the main
       (ptk/emit! store (dwi/add-new-interaction (shape :trigger) (cthi/id :popup)))
       (await (async/wait-for-store store (leads? :copy-trigger :copy-popup) "the copy to get the interaction"))
       (t/is (empty? (:touched (shape :copy-trigger))))

       ;; the copy changes its own
       (ptk/emit! store (dwi/update-interaction (shape :copy-trigger) 0 #(assoc % :destination (cthi/id :home))))
       (await (async/settle))
       (t/is (= #{:interactions-group} (:touched (shape :copy-trigger))))
       (t/is (= [(cthi/id :popup)] (targets :trigger)))

       ;; the main loses it, the copy does not
       (ptk/emit! store (dwi/remove-interaction (shape :trigger) 0))
       (await (async/settle))
       (t/is (= [] (targets :trigger)))
       (t/is (= [(cthi/id :home)] (targets :copy-trigger)))

       ;; and follows the main again after the reset
       (ptk/emit! store (dwl/reset-override (cthi/id :copy-trigger) :interactions-group))
       (await (async/wait-for-store store #(empty? (targets :copy-trigger)) "the copy to follow the main"))
       (t/is (empty? (:touched (shape :copy-trigger))))

       ;; the reset is one undo step
       (ptk/emit! store dwu/undo)
       (await (async/wait-for-store store (leads? :copy-trigger :home) "the undo to bring the override back"))
       (t/is (= #{:interactions-group} (:touched (shape :copy-trigger))))

       (ptk/emit! store
                  (dw/finalize-edit-watchers)
                  (dwpg/finalize-page (:id file) (cthf/current-page-id file)))
       (await (async/settle))))))
