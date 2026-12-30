;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.ui.component-swap-preferred-test
  "The components preferred to swap a piece of a main, in the swap list."
  (:require
   ["react-dom/server" :as rds]
   [app.common.test-helpers.components :as cthc]
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.main.data.workspace.libraries :as dwl]
   [app.main.refs :as refs]
   [app.main.ui.context :as ctx]
   [app.main.ui.hooks :as hooks]
   [app.main.ui.workspace.sidebar.options.menus.component :as component]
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
      (ctho/add-simple-component :icon-a :main-a :child-a)
      (ctho/add-simple-component :icon-b :main-b :child-b)
      (ctho/add-frame :main-button)
      (cthc/instantiate-component :icon-a :button-icon :parent-label :main-button)
      (cthc/make-component :button :main-button)
      (cthc/instantiate-component :button :copy :children-labels [:copy-icon])
      (cthc/update-component :icon-a :name "Icon A")
      (cthc/update-component :icon-b :name "Icon B")))

(defn- render-swap-list
  [file shape-label]
  (with-redefs [refs/libraries (l/atom {(:id file) file})
                refs/workspace-page-objects (l/atom (:objects (cthf/current-page file)))
                hooks/use-portal-container (mock/stub (constantly nil))
                i18n/tr (mock/stub (fn [key & args] (str/join " " (cons key args))))]
    (rds/renderToStaticMarkup
     (mf/html
      [:& (mf/provider ctx/current-file-id) {:value (:id file)}
       [:> component/component-swap* {:shapes [(cths/get-shape file shape-label)]}]]))))

(def ^:private title ">workspace.options.component.swap.preferred<")

(t/deftest ^:async toggling-a-preferred-swap-of-a-main-shows-it-first-in-its-copies
  (let [file    (setup-file)
        store   (ths/setup-store file)
        toggle  #(ptk/emit! store (dwl/toggle-preferred-swap (cthi/id :button-icon) (:id file) (cthi/id :icon-b)))
        current #(get-in @store [:files (:id file)])]
    (t/testing "without preferred ones there is no section"
      (t/is (not (str/includes? (render-swap-list file :copy-icon) title))))

    (toggle)
    (await (async/settle))
    (t/is (= [{:file-id (:id file) :component-id (cthi/id :icon-b)}]
             (:preferred-swaps (cths/get-shape (current) :button-icon))))
    (let [markup (render-swap-list (current) :copy-icon)]
      (t/is (str/includes? markup title))
      (t/is (= 2 (count (re-seq #">Icon B<" markup))) "in its section and in the list")
      (t/is (= 1 (count (re-seq #">Icon A<" markup))))
      (t/is (< (str/index-of markup ">Icon B<") (str/index-of markup ">Icon A<")))
      (t/is (not (str/includes? markup "swap.preferred.add")) "a copy can not change them"))

    (toggle)
    (await (async/settle))
    (t/is (not (str/includes? (render-swap-list (current) :copy-icon) title)))))

(t/deftest a-piece-of-a-main-offers-to-change-the-preferred-swaps
  (let [file   (cths/update-shape (setup-file) :button-icon :preferred-swaps
                                  [{:file-id (cthi/id :file1) :component-id (cthi/id :icon-b)}])
        markup (render-swap-list file :button-icon)]
    (t/is (str/includes? markup "swap.preferred.add Icon A"))
    (t/is (str/includes? markup "swap.preferred.remove Icon B"))))
