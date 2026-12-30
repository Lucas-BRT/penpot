;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.main.ui.workspace.sidebar.options.menus.component-overrides
  (:require-macros [app.main.style :as stl])
  (:require
   [app.common.types.container :as ctn]
   [app.common.uuid :as uuid]
   [app.main.data.workspace.libraries :as dwl]
   [app.main.refs :as refs]
   [app.main.store :as st]
   [app.main.ui.components.title-bar :refer [title-bar*]]
   [app.main.ui.ds.buttons.icon-button :refer [icon-button*]]
   [app.main.ui.ds.foundations.assets.icon :as i]
   [app.util.dom :as dom]
   [app.util.i18n :refer [tr]]
   [rumext.v2 :as mf]))

(defn override-label
  "What an override group changes, in the words of the design tab."
  [group]
  (case group
    :name-group (tr "workspace.options.component.overrides.name")
    (:fill-group :text-content-fills) (tr "workspace.options.component.overrides.fill")
    :stroke-group (tr "workspace.options.component.overrides.stroke")
    :radius-group (tr "workspace.options.component.overrides.radius")
    :shadow-group (tr "workspace.options.component.overrides.shadow")
    :blur-group (tr "workspace.options.component.overrides.blur")
    :layer-effects-group (tr "workspace.options.component.overrides.opacity")
    :visibility-group (tr "workspace.options.component.overrides.visibility")
    :modifiable-group (tr "workspace.options.component.overrides.lock")
    :geometry-group (tr "workspace.options.component.overrides.size")
    :flip-group (tr "workspace.options.component.overrides.flip")
    :content-group (tr "workspace.options.component.overrides.content")
    :mask-group (tr "workspace.options.component.overrides.mask")
    :constraints-group (tr "workspace.options.component.overrides.constraints")
    :exports-group (tr "workspace.options.component.overrides.export")
    :grids-group (tr "workspace.options.component.overrides.guides")
    :interactions-group (tr "workspace.options.component.overrides.interactions")
    :show-content (tr "workspace.options.component.overrides.clip")
    :token-theme (tr "workspace.options.component.overrides.theme")
    :component-slot (tr "workspace.options.component.slot")
    :layout-container (tr "workspace.options.component.overrides.layout")
    (:layout-align-content :layout-align-items :layout-justify-content :layout-justify-items) (tr "workspace.options.component.overrides.layout-align")
    (:layout-flex-dir :layout-grid-dir) (tr "workspace.options.component.overrides.layout-direction")
    :layout-gap (tr "workspace.options.component.overrides.gap")
    :layout-wrap-type (tr "workspace.options.component.overrides.wrap")
    :layout-padding (tr "workspace.options.component.overrides.padding")
    :layout-grid-rows (tr "workspace.options.component.overrides.grid-rows")
    :layout-grid-columns (tr "workspace.options.component.overrides.grid-columns")
    :layout-grid-cells (tr "workspace.options.component.overrides.grid-cells")
    :layout-item-margin (tr "workspace.options.component.overrides.margin")
    :layout-item-h-sizing (tr "workspace.options.component.overrides.width-sizing")
    :layout-item-v-sizing (tr "workspace.options.component.overrides.height-sizing")
    :layout-item-min-w (tr "workspace.options.component.overrides.min-width")
    :layout-item-max-w (tr "workspace.options.component.overrides.max-width")
    :layout-item-min-h (tr "workspace.options.component.overrides.min-height")
    :layout-item-max-h (tr "workspace.options.component.overrides.max-height")
    :layout-item-absolute (tr "workspace.options.component.overrides.absolute")
    :layout-item-z-index (tr "workspace.options.component.overrides.z-index")
    :layout-item-align-self (tr "workspace.options.component.overrides.align-self")
    :swap-group (tr "workspace.options.component.overrides.component")
    :text-content-text (tr "workspace.options.component.overrides.text")
    :text-content-family (tr "workspace.options.component.overrides.font-family")
    :text-content-weight (tr "workspace.options.component.overrides.font-weight")
    :text-content-size (tr "workspace.options.component.overrides.font-size")
    :text-content-line-height (tr "workspace.options.component.overrides.line-height")
    :text-content-spacing (tr "workspace.options.component.overrides.letter-spacing")
    :text-content-decoration (tr "workspace.options.component.overrides.text-decoration")
    :text-content-case (tr "workspace.options.component.overrides.text-case")
    :text-content-typography (tr "workspace.options.component.overrides.typography")
    (:text-content-align :text-content-valign) (tr "workspace.options.component.overrides.text-align")
    :text-content-direction (tr "workspace.options.component.overrides.text-direction")
    (:text-font-group :text-display-group) (tr "workspace.options.component.overrides.text-style")
    :text-truncate-group (tr "workspace.options.text-options.truncate")
    (name group)))

(mf/defc component-overrides*
  "What the selected copy changes of its main, layer by layer, each one with
   its reset."
  [{:keys [shape-id]}]
  (let [objects   (mf/deref refs/workspace-page-objects)
        overrides (mf/with-memo [objects shape-id]
                    (ctn/get-copy-overrides objects shape-id))

        open*     (mf/use-state false)
        open?     (deref open*)

        toggle-open
        (mf/use-fn #(swap! open* not))

        on-reset
        (mf/use-fn
         (fn [event]
           (let [target (dom/get-current-target event)]
             (st/emit! (dwl/reset-override (uuid/uuid (dom/get-data target "shape-id"))
                                           (keyword (dom/get-data target "group")))))))]

    (when (seq overrides)
      [:div {:class (stl/css :overrides)}
       [:> title-bar* {:collapsable  true
                       :collapsed    (not open?)
                       :on-collapsed toggle-open
                       :title        (tr "workspace.options.component.overrides" (count overrides))}]
       (when open?
         [:ul {:class (stl/css :overrides-list)}
          (for [{:keys [shape-id group]} overrides]
            (let [shape-name (:name (get objects shape-id))
                  label      (override-label group)]
              [:li {:key   (str shape-id "-" (name group))
                    :class (stl/css :override)}
               [:span {:class (stl/css :override-layer) :title shape-name} shape-name]
               [:span {:class (stl/css :override-property) :title label} label]
               [:> icon-button* {:variant "ghost"
                                 :icon i/reload
                                 :aria-label (tr "workspace.options.component.overrides.reset" label shape-name)
                                 :data-shape-id (str shape-id)
                                 :data-group (name group)
                                 :tooltip-placement "top-left"
                                 :on-click on-reset}]]))])])))
