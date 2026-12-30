;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.logic.reset-component-layout-test
  (:require
   [app.common.test-helpers.components :as cthc]
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.main.data.workspace.libraries :as dwl]
   [beicon.v2.core :as rx]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.pages :as thp]
   [frontend-tests.helpers.state :as ths]
   [potok.v2.core :as ptk]))

(t/use-fixtures :each
  {:before thp/reset-idmap!})

(t/deftest reset-component-lays-out-the-parent-of-the-copy
  (let [file    (-> (cthf/sample-file :file1)
                    (ctho/add-simple-component :component :main :main-child
                                               :root-params {:layout :flex})
                    (ctho/add-frame :board {:layout :flex})
                    (cthc/instantiate-component :component :copy :parent-label :board)
                    (ctho/change-shape :copy #(assoc % :layout-item-h-sizing :fill
                                                     :fills (cths/sample-fills-color :fill-color "#fabada"))))
        store   (ths/setup-store file)
        updates (atom [])]
    (->> (ptk/input-stream store)
         (rx/filter (ptk/type? :layout/update))
         (rx/subs! #(swap! updates conj (deref %))))
    (ptk/emit! store (dwl/reset-component (cthi/id :copy)))
    (let [copy' (-> (ths/get-file-from-state @store)
                    (cths/get-shape :copy))]
      (t/is (empty? (:touched copy')))
      (t/is (= :fill (:layout-item-h-sizing copy')))
      (t/is (= 1 (count @updates)))
      (t/is (contains? (set (:ids (first @updates))) (cthi/id :board))))))
