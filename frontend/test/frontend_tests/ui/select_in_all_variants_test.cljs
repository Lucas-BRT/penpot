;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.ui.select-in-all-variants-test
  "The command that selects the same layer in every variant of a set."
  (:require
   ["react-dom/server" :as rds]
   [app.common.data :as d]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.test-helpers.variants :as cthv]
   [app.main.data.helpers :as dsh]
   [app.main.data.workspace.selection :as dws]
   [app.main.data.workspace.variants :as dwv]
   [app.main.refs :as refs]
   [app.main.ui.workspace.context-menu :as cm]
   [app.main.ui.workspace.sidebar.options :as options]
   [app.util.i18n :as i18n]
   [cljs.test :as t :include-macros true]
   [cuerdas.core :as str]
   [frontend-tests.helpers.async :as async]
   [frontend-tests.helpers.mock :as mock]
   [frontend-tests.helpers.state :as ths]
   [okulary.core :as l]
   [potok.v2.core :as ptk]
   [rumext.v2 :as mf]))

(t/use-fixtures :each {:before cthi/reset-idmap!})

(defn- setup-file
  []
  (-> (cthf/sample-file :file1)
      (cthv/add-variant :v01 :c01 :m01 :c02 :m02)
      (cths/add-sample-shape :label1 :type :rect :name "Label" :parent-label :m01)
      (cths/add-sample-shape :label2 :type :rect :name "Label" :parent-label :m02)
      (cths/add-sample-shape :only1 :type :rect :name "Only here" :parent-label :m01)
      (cths/add-sample-shape :outside :type :rect :name "Label")))

(t/deftest ^:async selects-the-same-layers-of-the-other-variants
  (let [store  (ths/setup-store (setup-file))
        select (fn [& labels]
                 (ptk/emit! store
                            (dws/select-shapes (into (d/ordered-set) (map cthi/id) labels))
                            (dwv/select-in-all-variants)))
        selected #(into #{} (map cthi/label) (dsh/lookup-selected @store))]
    (select :label1)
    (await (async/settle))
    (t/is (= #{:label1 :label2} (selected)))

    (select :label2 :only1)
    (await (async/settle))
    (t/is (= #{:label1 :label2 :only1} (selected)))

    (t/testing "the selection does not change out of a variant"
      (select :outside)
      (await (async/settle))
      (t/is (= #{:outside} (selected))))))

(defn- offers
  "Whether the context menu and the panel offer the command for the shapes."
  [file & labels]
  (let [objects (:objects (cthf/current-page file))
        shapes  (map #(cths/get-shape file %) labels)
        key     "workspace.shape.menu.select-in-all-variants"]
    (with-redefs [refs/workspace-page-objects (l/atom objects)
                  i18n/tr (mock/stub (fn [key & _] key))]
      (mapv #(str/includes? (rds/renderToStaticMarkup %) key)
            [(mf/element @#'cm/context-menu-component* #js {:shapes shapes})
             (mf/element options/select-in-all-variants*
                         #js {:objects objects
                              :selected (into (d/ordered-set) (map :id) shapes)})]))))

(t/deftest offered-when-another-variant-has-the-layer
  (let [file (setup-file)]
    (t/is (= [true true] (offers file :label1)))
    (t/is (= [true true] (offers file :label1 :only1)))
    (t/is (= [false false] (offers file :only1)))
    (t/is (= [false false] (offers file :outside)))
    (t/testing "all selected already"
      (t/is (= [false false] (offers file :label1 :label2))))))
