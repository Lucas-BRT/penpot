;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.main.data.workspace.slots
  "The slots of the components (see `app.common.logic.slots`)."
  (:require
   [app.common.data :as d]
   [app.common.files.changes-builder :as pcb]
   [app.common.logic.slots :as slots]
   [app.common.types.container :as ctn]
   [app.main.data.helpers :as dsh]
   [app.main.data.workspace.main-propagation :as dwmp]
   [app.main.data.workspace.selection :as dws]
   [app.main.data.workspace.shapes :as dwsh]
   [app.main.data.workspace.undo :as dwu]
   [beicon.v2.core :as rx]
   [potok.v2.core :as ptk]))

(defn set-component-slot
  "Make the boards `ids` of a main slots, or plain boards again."
  [ids slot?]
  (ptk/reify ::set-component-slot
    ptk/WatchEvent
    (watch [_ _ _]
      (rx/of (dwsh/update-shapes ids #(if slot?
                                        (assoc % :component-slot true)
                                        (dissoc % :component-slot)))))))

(defn fill-slot
  "Leave the slot `slot-id` of a copy empty and ready for other content, and
  select the board that holds it."
  [slot-id]
  (ptk/reify ::fill-slot
    ptk/WatchEvent
    (watch [it state _]
      (let [page-id (:current-page-id state)
            objects (dsh/lookup-page-objects state page-id)]
        (when (ctn/component-slot? (get objects slot-id))
          (let [[changes content-id]
                (-> (pcb/empty-changes it page-id)
                    (pcb/with-page-id page-id)
                    (pcb/with-objects objects)
                    (pcb/with-library-data (dsh/lookup-file-data state))
                    (slots/generate-fill slot-id))

                {:keys [changes layout-ids follow-up]}
                (dwmp/propagate-main-changes state changes page-id)

                undo-id (js/Symbol)]
            (rx/of
             (dwu/start-undo-transaction undo-id)
             (dwmp/commit-with-follow-up
              changes
              (fn [commit]
                (rx/concat
                 (follow-up commit)
                 (rx/of (dwmp/layout-update commit {:page-id page-id
                                                    :ids (into [slot-id] layout-ids)})))))
             (dws/select-shapes (d/ordered-set content-id))
             (dwu/commit-undo-transaction undo-id))))))))

(defn clear-slot
  "Delete what a copy has in the slot `slot-id`, that shows again what its
  main has."
  [slot-id]
  (ptk/reify ::clear-slot
    ptk/WatchEvent
    (watch [_ state _]
      (let [objects (dsh/lookup-page-objects state)]
        (when-let [content (ctn/get-slot-content objects (get objects slot-id))]
          (rx/of (dwsh/delete-shapes #{(:id content)})
                 (dws/select-shapes (d/ordered-set slot-id))))))))
