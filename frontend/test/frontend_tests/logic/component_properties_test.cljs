;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.logic.component-properties-test
  (:require
   [app.common.logic.component-properties :as clcp]
   [app.common.test-helpers.components :as cthc]
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.types.components-list :as ctkl]
   [app.common.types.container :as ctn]
   [app.common.types.text :as txt]
   [app.main.data.workspace.component-properties :as dwcp]
   [app.main.data.workspace.shapes :as dwsh]
   [app.main.data.workspace.undo :as dwu]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.pages :as thp]
   [frontend-tests.helpers.state :as ths]
   [frontend-tests.tokens.helpers.state :as tohs]
   [potok.v2.core :as ptk]))

(t/use-fixtures :each
  {:before thp/reset-idmap!})

(defn- setup-store
  "A store of `file` that records the undo entries, as the workspace does."
  [file]
  (let [store (ths/setup-store file)]
    (ptk/emit! store (tohs/watch-undo-stack))
    store))

(defn- setup-file
  []
  (-> (cthf/sample-file :file1)
      (ctho/add-simple-component :component :main :main-child)
      (cthc/instantiate-component :component :copy :children-labels [:copy-child])))

(defn- properties
  [store]
  (let [data (:data (ths/get-file-from-state @store))]
    (clcp/get-properties data (ctkl/get-component data (cthi/id :component)))))

(defn- copy-properties
  [store]
  (let [file (ths/get-file-from-state @store)]
    (clcp/get-copy-properties (ctn/make-container (cthf/current-page file) :page)
                              {(:id file) file}
                              (cths/get-shape file :copy))))

(defn- undo-items [store] (count (get-in @store [:workspace-undo :items])))

(t/deftest a-property-is-created-renamed-and-removed-in-one-undo-step-each
  (let [store (setup-store (setup-file))]
    (ptk/emit! store (dwcp/add-property (cthi/id :main-child) :boolean "Show child"))
    (t/is (= [["Show child" :boolean (cthi/id :main-child)]]
             (map (juxt :name :type :shape-id) (properties store))))
    (t/is (= 1 (undo-items store)))
    (ptk/emit! store (dwcp/rename-property (cthi/id :component) (:id (first (properties store))) "Visible"))
    (t/is (= ["Visible"] (map :name (properties store))))
    (t/is (= 2 (undo-items store)))
    (ptk/emit! store (dwcp/remove-property (cthi/id :component) (:id (first (properties store)))))
    (t/is (empty? (properties store)))
    (t/is (= 3 (undo-items store)))
    (ptk/emit! store dwu/undo)
    (t/is (= ["Visible"] (map :name (properties store))))))

(t/deftest the-property-of-a-copy-hides-its-layer-as-an-override
  (let [store (setup-store (setup-file))
        shape #(cths/get-shape (ths/get-file-from-state @store) %)]
    (ptk/emit! store (dwcp/add-property (cthi/id :main-child) :boolean "Show child"))
    (let [layer (:shape (first (copy-properties store)))]
      (t/is (= (cthi/id :copy-child) (:id layer)))
      (ptk/emit! store (dwsh/update-shape-flags #{(:id layer)} {:hidden true}))
      (t/is (true? (:hidden (shape :copy-child))))
      (t/is (= #{:visibility-group} (:touched (shape :copy-child))))
      (t/is (not (:hidden (shape :main-child))))
      (t/is (= 2 (undo-items store)))
      (ptk/emit! store dwu/undo)
      (t/is (not (:hidden (shape :copy-child))))
      (t/is (empty? (:touched (shape :copy-child)))))))

(t/deftest the-text-of-a-property-changes-its-letters-and-its-automatic-name
  (let [file  (-> (cthf/sample-file :file1)
                  (ctho/add-frame :main)
                  (cths/add-sample-shape :label {:type :text :name "Ok" :parent-label :main
                                                 :content (txt/change-text nil "Ok")})
                  (cthc/make-component :component :main)
                  (cthc/instantiate-component :component :copy :children-labels [:copy-label]))
        store (setup-store file)
        label #(cths/get-shape (ths/get-file-from-state @store) :copy-label)]
    (ptk/emit! store (dwcp/change-text (cthi/id :copy-label) "Save it"))
    (t/is (= "Save it" (txt/content->text (:content (label)))))
    (t/is (= "Save it" (:name (label))))
    (t/is (= #{:content-group :text-content-text} (:touched (label))))
    (t/is (= 1 (undo-items store)))
    (ptk/emit! store dwu/undo)
    (t/is (= ["Ok" "Ok"] ((juxt (comp txt/content->text :content) :name) (label))))
    (t/is (empty? (:touched (label))))))
