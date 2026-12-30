;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.ui.variant-interaction-options-test
  "The interaction that changes a copy to other variant, in the prototype tab."
  (:require
   ["react-dom/server" :as rds]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.test-helpers.variants :as cthv]
   [app.main.refs :as refs]
   [app.main.ui.hooks :as hooks]
   [app.main.ui.workspace.sidebar.options.menus.interactions :as menu]
   [app.util.i18n :as i18n]
   [cljs.test :as t :include-macros true]
   [cuerdas.core :as str]
   [frontend-tests.helpers.mock :as mock]
   [okulary.core :as l]
   [rumext.v2 :as mf]))

(t/use-fixtures :each {:before cthi/reset-idmap!})

(defn- setup-file
  []
  (-> (cthf/sample-file :file1)
      (cthv/add-variant-with-child :v01 :off :main-off :on :main-on :knob-off :knob-on)))

(t/deftest the-destinations-are-the-other-variants-of-the-set
  (let [file    (setup-file)
        objects (:objects (cthf/current-page file))]
    (t/is (= [{:value (str (cthi/id :main-on)) :label "Value2"}]
             (@#'menu/get-variants-options objects (cths/get-shape file :main-off))))))

(t/deftest the-interaction-names-its-variant
  (let [file   (cths/update-shape (setup-file) :knob-off :interactions
                                  [{:event-type :mouse-over
                                    :action-type :change-to-variant
                                    :destination (cthi/id :main-on)}])
        markup (with-redefs [refs/workspace-page-objects (l/atom (:objects (cthf/current-page file)))
                             hooks/use-portal-container (mock/stub (constantly nil))
                             i18n/tr (mock/stub (fn [key & args] (str/join " " (cons key args))))]
                 (rds/renderToStaticMarkup
                  (mf/html [:> menu/interactions-menu* {:shape (cths/get-shape file :knob-off)}])))]
    (t/is (str/includes? markup "interaction-while-hovering"))
    (t/is (str/includes? markup "interaction-change-to-variant-dest Value2"))))
