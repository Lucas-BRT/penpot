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
   [app.common.types.component :as ctk]
   [app.common.types.text :as txt]
   [app.main.data.workspace.libraries :as dwl]
   [app.main.data.workspace.undo :as dwu]
   [app.main.ui.workspace.sidebar.options.menus.component-overrides :as overrides]
   [beicon.v2.core :as rx]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.pages :as thp]
   [frontend-tests.helpers.state :as ths]
   [frontend-tests.tokens.helpers.state :as tohs]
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

(t/deftest reset-override-resets-one-property-in-one-undo-step
  (let [red     (cths/sample-fills-color :fill-color "#ff0000")
        file    (-> (cthf/sample-file :file1)
                    (ctho/add-frame :board {:layout :flex})
                    (ctho/add-simple-component :component :main :main-child)
                    (cthc/instantiate-component :component :copy :parent-label :board
                                                :children-labels [:copy-child])
                    (ctho/change-shape :copy-child #(assoc % :fills red :opacity 0.5)))
        store   (ths/setup-store file)
        updates (atom [])
        shape   #(cths/get-shape (ths/get-file-from-state @store) %)]
    (->> (ptk/input-stream store)
         (rx/filter (ptk/type? :layout/update))
         (rx/subs! #(swap! updates conj (deref %))))
    (ptk/emit! store (tohs/watch-undo-stack))
    (ptk/emit! store (dwl/reset-override (cthi/id :copy-child) :fill-group))
    (t/is (= (:fills (shape :main-child)) (:fills (shape :copy-child))))
    (t/is (= 0.5 (:opacity (shape :copy-child))))
    (t/is (= #{:layer-effects-group} (:touched (shape :copy-child))))
    (t/is (contains? (set (:ids (first @updates))) (cthi/id :board)))
    (t/is (= 1 (count (get-in @store [:workspace-undo :items]))))
    (ptk/emit! store dwu/undo)
    (t/is (= red (:fills (shape :copy-child))))
    (t/is (= #{:fill-group :layer-effects-group} (:touched (shape :copy-child))))))

(t/deftest every-override-group-has-a-label
  (doseq [group (into txt/text-groups
                      (comp (mapcat #(if (map? %) (vals %) [%])) (remove nil?))
                      (vals ctk/sync-attrs))]
    (t/is (not= (name group) (overrides/override-label group)) (str group))))
