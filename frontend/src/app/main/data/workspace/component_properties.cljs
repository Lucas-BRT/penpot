;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.main.data.workspace.component-properties
  "The layer properties of the components of the current file."
  (:require
   [app.common.data.macros :as dm]
   [app.common.files.changes-builder :as pcb]
   [app.common.logic.component-properties :as clcp]
   [app.common.types.text :as txt]
   [app.common.uuid :as uuid]
   [app.main.data.changes :as dch]
   [app.main.data.helpers :as dsh]
   [app.main.data.workspace.shapes :as dwsh]
   [app.main.data.workspace.wasm-text :as dwwt]
   [app.main.features :as features]
   [beicon.v2.core :as rx]
   [potok.v2.core :as ptk]))

(defn- commit
  "Commits what `generate` makes of the empty changes of the current page."
  [it state generate]
  (let [page-id (:current-page-id state)
        data    (dsh/lookup-file-data state)
        changes (-> (pcb/empty-changes it page-id)
                    (pcb/with-library-data data)
                    (pcb/with-objects (:objects (dsh/get-page data page-id)))
                    (generate))]
    (when (seq (:redo-changes changes))
      (rx/of (dch/commit-changes changes)))))

(defn add-property
  "Add to the component of the main that holds the layer `shape-id` a
   property of type `type` linked to it."
  [shape-id type name]
  (dm/assert! (uuid? shape-id))
  (ptk/reify ::add-property
    ptk/WatchEvent
    (watch [it state _]
      (when-let [shape (dsh/lookup-shape state shape-id)]
        (commit it state #(clcp/generate-add-property % shape type name))))))

(defn rename-property
  [component-id property-id name]
  (dm/assert! (uuid? component-id))
  (dm/assert! (uuid? property-id))
  (ptk/reify ::rename-property
    ptk/WatchEvent
    (watch [it state _]
      (commit it state #(clcp/generate-rename-property % component-id property-id name)))))

(defn remove-property
  [component-id property-id]
  (dm/assert! (uuid? component-id))
  (dm/assert! (uuid? property-id))
  (ptk/reify ::remove-property
    ptk/WatchEvent
    (watch [it state _]
      (commit it state #(clcp/generate-remove-property % component-id property-id)))))

(defn change-text
  "Change the letters of the text `shape-id` of a copy, from its property. The
   text keeps its styles, and its name follows its letters as it did."
  [shape-id text]
  (dm/assert! (uuid? shape-id))
  (dm/assert! (string? text))
  (ptk/reify ::change-text
    ptk/WatchEvent
    (watch [_ state _]
      (let [undo-group (uuid/next)
            update-fn  (fn [{:keys [name content] :as shape}]
                         (let [content' (txt/change-letters content text)]
                           (cond-> (assoc shape :content content')
                             (txt/automatic-name? name content)
                             (assoc :name (or (txt/automatic-name content') name)))))]
        (rx/of (dwsh/update-shapes [shape-id] update-fn
                                   ;; the name follows the content: a derived write
                                   {:attrs #{:content :name} :undo-group undo-group :ignore-touched #{:name}})
               (when (features/active-feature? state "render-wasm/v1")
                 (dwwt/resize-wasm-text-debounce shape-id {:undo-group undo-group})))))))
