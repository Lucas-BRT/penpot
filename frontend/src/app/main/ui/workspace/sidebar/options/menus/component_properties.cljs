;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.main.ui.workspace.sidebar.options.menus.component-properties
  "The layer properties of a component: made from a layer of its main, listed
  in the main and used in its copies."
  (:require-macros [app.main.style :as stl])
  (:require
   [app.common.logic.component-properties :as clcp]
   [app.common.types.components-list :as ctkl]
   [app.common.types.container :as ctn]
   [app.common.types.variant :as ctv]
   [app.main.data.workspace.component-properties :as dwcp]
   [app.main.data.workspace.shapes :as dwsh]
   [app.main.refs :as refs]
   [app.main.store :as st]
   [app.main.ui.components.title-bar :refer [title-bar*]]
   [app.main.ui.ds.buttons.button :refer [button*]]
   [app.main.ui.ds.buttons.icon-button :refer [icon-button*]]
   [app.main.ui.ds.controls.switch :refer [switch*]]
   [app.main.ui.ds.foundations.assets.icon :as i]
   [app.main.ui.ds.product.input-with-meta :refer [input-with-meta*]]
   [app.util.dom :as dom]
   [app.util.i18n :refer [tr]]
   [rumext.v2 :as mf]))

(mf/defc property-row*
  "A property in the main: its name, to edit it, and its removal."
  {::mf/private true}
  [{:keys [component-id property layer-name]}]
  (let [property-id (:id property)
        on-rename
        (mf/use-fn
         (mf/deps component-id property-id)
         #(st/emit! (dwcp/rename-property component-id property-id (dom/get-target-val %))))

        on-remove
        (mf/use-fn
         (mf/deps component-id property-id)
         #(st/emit! (dwcp/remove-property component-id property-id)))]

    [:li {:class (stl/css :property-row)}
     [:> input-with-meta* {:value (:name property)
                           :meta layer-name
                           :max-length ctv/property-max-length
                           :on-blur on-rename}]
     [:> icon-button* {:variant "ghost"
                       :icon i/remove
                       :aria-label (tr "workspace.options.component.properties.remove" (:name property))
                       :on-click on-remove
                       :tooltip-placement "top-left"}]]))

(mf/defc component-main-properties*
  "The layer properties of the selected main."
  [{:keys [component data]}]
  (let [objects    (mf/deref refs/workspace-page-objects)
        properties (mf/with-memo [component data]
                     (clcp/get-properties data component))]
    (when (seq properties)
      [:ul {:class (stl/css :properties)
            :aria-label (tr "workspace.options.component.properties")}
       (for [property properties]
         [:> property-row* {:key (str (:id property))
                            :component-id (:id component)
                            :property property
                            :layer-name (:name (get objects (:shape-id property)))}])])))

(mf/defc layer-properties*
  "The section of a layer of a main: makes the properties linked to it."
  [{:keys [shape]}]
  (let [shape-id     (:id shape)
        shape-name   (:name shape)
        data         (mf/deref refs/workspace-data)
        objects      (mf/deref refs/workspace-page-objects)
        component-id (mf/with-memo [objects shape-id]
                       (:component-id (clcp/get-layer-main objects (get objects shape-id))))
        component    (ctkl/get-component data component-id)
        properties   (mf/with-memo [component data shape-id]
                       (filterv #(= shape-id (:shape-id %)) (clcp/get-properties data component)))
        types        (into #{} (map :type) properties)

        open*        (mf/use-state true)
        open?        (deref open*)

        toggle-open
        (mf/use-fn #(swap! open* not))

        on-add-boolean
        (mf/use-fn
         (mf/deps shape-id shape-name)
         #(st/emit! (dwcp/add-property shape-id :boolean (tr "workspace.options.component.properties.boolean-name" shape-name))))]

    (when (some? component)
      [:div {:class (stl/css :layer-properties)}
       [:> title-bar* {:collapsable  true
                       :collapsed    (not open?)
                       :on-collapsed toggle-open
                       :title        (tr "workspace.options.component.properties")}]
       (when open?
         [:div {:class (stl/css :layer-properties-content)}
          (when (seq properties)
            [:ul {:class (stl/css :properties)}
             (for [property properties]
               [:> property-row* {:key (str (:id property))
                                  :component-id component-id
                                  :property property
                                  :layer-name shape-name}])])
          (when-not (contains? types :boolean)
            [:> button* {:variant "secondary"
                         :type "button"
                         :class (stl/css :add-property)
                         :on-click on-add-boolean}
             (tr "workspace.options.component.properties.add-boolean")])])])))

(mf/defc copy-property*
  "A property in a copy: the control that changes its layer."
  {::mf/private true}
  [{:keys [property shape]}]
  (let [shape-id (:id shape)
        name     (:name property)

        on-toggle
        (mf/use-fn
         (mf/deps shape-id)
         #(st/emit! (dwsh/update-shape-flags #{shape-id} {:hidden (not %)})))]

    [:li {:class (stl/css :copy-property)}
     [:span {:class (stl/css :copy-property-name) :title name} name]
     [:div {:class (stl/css :copy-property-value)}
      (case (:type property)
        :boolean [:> switch* {:aria-label name
                              :default-checked (not (:hidden shape))
                              :on-change on-toggle}])]]))

(mf/defc component-copy-properties*
  "The layer properties of the selected copy."
  [{:keys [shape-id libraries]}]
  (let [objects    (mf/deref refs/workspace-page-objects)
        page-id    (mf/deref refs/current-page-id)
        properties (mf/with-memo [objects libraries page-id shape-id]
                     (clcp/get-copy-properties (ctn/make-container {:id page-id :objects objects} :page)
                                               libraries
                                               (get objects shape-id)))]
    (when (seq properties)
      [:ul {:class (stl/css :properties)
            :aria-label (tr "workspace.options.component.properties")}
       (for [{:keys [property shape]} properties]
         [:> copy-property* {:key (str (:id property))
                             :property property
                             :shape shape}])])))
