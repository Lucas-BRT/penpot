;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.main.data.workspace.tokens.board-themes
  "Boards that show the tokens with a theme of their own (see
  `app.common.logic.board-themes`).

  When the shapes don't keep the values of their tokens (see `dwta/lazy?`)
  nothing tells the ones that an edit leaves out of date, so the shapes
  that change of theme, or that take values from shapes with another one,
  are set again after the commits, in the same undo step. Otherwise
  `app.main.data.workspace.tokens.correction` does it."
  (:require
   [app.common.data.macros :as dm]
   [app.common.files.helpers :as cfh]
   [app.main.data.changes :as dch]
   [app.main.data.helpers :as dsh]
   [app.main.data.workspace.shapes :as dwsh]
   [app.main.data.workspace.tokens.application :as dwta]
   [app.main.data.workspace.tokens.lookup :as lookup]
   [app.main.data.workspace.tokens.propagation :as dwtp]
   [beicon.v2.core :as rx]
   [potok.v2.core :as ptk]))

(defn set-board-theme
  "Give the tokens of the boards `ids`, and of their children, the values
  they have with the theme `theme-id`; the ones of the file when it is
  nil."
  [ids theme-id]
  (ptk/reify ::set-board-theme
    ptk/WatchEvent
    (watch [_ _ _]
      (rx/of (dwsh/update-shapes ids #(if (some? theme-id)
                                        (assoc % :token-theme theme-id)
                                        (dissoc % :token-theme)))))))

;; --- Watcher

(def ^:private token-value-attrs
  "Attributes that a sync copies from a main with the value of a token."
  #{:fills :strokes :shadow :opacity :content :r1 :r2 :r3 :r4
    :layout-padding :layout-gap :layout-item-margin})

(defn- sets-values?
  "True when `operation` may leave a shape with a value of another theme."
  [{:keys [type attr ignore-touched]}]
  (and (= :set type)
       (or (= :token-theme attr)
           (= :applied-tokens attr)
           (and ignore-touched (contains? token-value-attrs attr)))))

(defn- changed-ids
  "Ids of the shapes that `change` adds, moves or sets."
  [{:keys [type id shapes operations]}]
  (case type
    :add-obj     [id]
    :mov-objects shapes
    :mod-obj     (when (some sets-values? operations) [id])
    nil))

(defn- theme-change?
  [{:keys [operations]}]
  (boolean (some #(= :token-theme (:attr %)) operations)))

(defn- file-uses-themes?
  "True when a board of the file of `state`, or of its libraries, has a
  theme."
  [state]
  (boolean
   (some (fn [file]
           (some #(seq (lookup/used-themes (:objects %)))
                 (vals (dm/get-in file [:data :pages-index]))))
         (vals (:files state)))))

(defn- applies-tokens?
  [objects id]
  (some #(seq (:applied-tokens (get objects %)))
        (cfh/get-children-ids-with-self objects id)))

(defn- out-of-date-roots
  "Map of page id to the shapes of `state` to set again after `changes`."
  [state file-id changes]
  (let [data (dsh/lookup-file-data state file-id)]
    (into {}
          (keep (fn [[page-id changes]]
                  (let [objects (:objects (dsh/get-page data page-id))
                        ids     (into #{}
                                      (comp (mapcat changed-ids)
                                            (filter #(contains? objects %)))
                                      changes)
                        roots   (into []
                                      (comp (remove (fn [id]
                                                      (some ids (cfh/get-parent-ids objects id))))
                                            (filter #(applies-tokens? objects %)))
                                      ids)]
                    (when (seq roots) [page-id roots]))))
          (group-by :page-id (filter :page-id changes)))))

(defn- has-changed-ids?
  [changes]
  (boolean (some #(and (:page-id %) (seq (changed-ids %))) changes)))

(defn- set-changed
  "Set again the shapes that the commit left with values of another theme."
  [{:keys [file-id redo-changes undo-group]}]
  (ptk/reify ::set-changed
    ptk/WatchEvent
    (watch [_ state _]
      (when (and (= file-id (:current-file-id state))
                 (not (dwta/lazy? state))
                 (has-changed-ids? redo-changes)
                 (or (some theme-change? redo-changes)
                     (file-uses-themes? state)))
        (->> (rx/from (out-of-date-roots state file-id redo-changes))
             (rx/map (fn [[page-id root-ids]]
                       (dwtp/propagate-workspace-tokens
                        {:page-id page-id
                         :root-ids root-ids
                         :undo-group undo-group
                         :tags #{::propagation}}))))))))

(defn- edit?
  "True for the commits of this session that the user can undo, other than
  the ones that set token values."
  [{:keys [source tags save-undo? undo-changes]}]
  (and (= :local source)
       save-undo?
       (seq undo-changes)
       (not (contains? tags :token-propagation))
       (not (contains? tags ::propagation))))

(defn initialize
  "Watch the commits of `file-id` and set again the shapes that they leave
  with the values of another theme."
  [file-id]
  (ptk/reify ::initialize
    ptk/WatchEvent
    (watch [_ _ stream]
      (->> stream
           (rx/filter dch/commit?)
           (rx/map deref)
           (rx/filter #(and (= file-id (:file-id %)) (edit? %)))
           (rx/observe-on :async)
           (rx/map set-changed)
           (rx/take-until
            (rx/filter #(or (ptk/type? ::finalize %)
                            (ptk/type? ::initialize %))
                       stream))))))

(defn finalize
  []
  (ptk/data-event ::finalize))
