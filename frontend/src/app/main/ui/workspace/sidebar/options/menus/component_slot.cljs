;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.main.ui.workspace.sidebar.options.menus.component-slot
  (:require-macros [app.main.style :as stl])
  (:require
   [app.common.logic.component-properties :as clcp]
   [app.common.logic.slots :as slots]
   [app.common.types.component :as ctk]
   [app.common.types.container :as ctn]
   [app.main.data.workspace.slots :as dwslots]
   [app.main.refs :as refs]
   [app.main.store :as st]
   [app.main.ui.ds.buttons.button :refer [button*]]
   [app.main.ui.ds.controls.switch :refer [switch*]]
   [app.util.i18n :refer [tr]]
   [rumext.v2 :as mf]))

(mf/defc component-slot-menu*
  "In a board of a main, whether it is a slot of the component. In a slot of
  a copy, or in its content, the buttons that fill it and clear it."
  [{:keys [shape]}]
  (let [objects  (mf/deref refs/workspace-page-objects)
        shape-id (:id shape)

        ;; a board of its own in a main: not one of a nested copy
        in-main? (and (not (ctk/instance-head? shape))
                      (not (ctk/in-component-copy? shape))
                      (some? (clcp/get-layer-main objects shape)))

        slot-id  (slots/slot-to-fill objects shape-id)
        filled?  (some? (ctn/get-slot-content objects (get objects slot-id)))

        on-toggle
        (mf/use-fn
         (mf/deps shape-id)
         #(st/emit! (dwslots/set-component-slot #{shape-id} %)))

        on-fill
        (mf/use-fn
         (mf/deps slot-id)
         #(st/emit! (dwslots/fill-slot slot-id)))

        on-clear
        (mf/use-fn
         (mf/deps slot-id)
         #(st/emit! (dwslots/clear-slot slot-id)))]

    (when (or in-main? (some? slot-id))
      [:section {:class (stl/css :component-slot)
                 :aria-label (tr "workspace.options.component.slot")}
       [:span {:class (stl/css :component-slot-title)
               :title (tr "workspace.options.component.slot.hint")}
        (tr "workspace.options.component.slot")]
       (cond
         in-main?
         [:> switch* {:key (str shape-id (:component-slot shape))
                      :class (stl/css :component-slot-switch)
                      :aria-label (tr "workspace.options.component.slot")
                      :default-checked (true? (:component-slot shape))
                      :on-change on-toggle}]

         filled?
         [:> button* {:variant "secondary"
                      :type "button"
                      :class (stl/css :component-slot-action)
                      :on-click on-clear}
          (tr "workspace.options.component.slot.clear")]

         :else
         [:> button* {:variant "secondary"
                      :type "button"
                      :class (stl/css :component-slot-action)
                      :on-click on-fill}
          (tr "workspace.options.component.slot.fill")])])))
