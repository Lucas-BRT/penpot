;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.main.ui.workspace.sidebar.options.menus.board-theme
  (:require-macros [app.main.style :as stl])
  (:require
   [app.common.types.tokens-lib :as ctob]
   [app.common.uuid :as uuid]
   [app.main.data.workspace.tokens.board-themes :as dwtbt]
   [app.main.refs :as refs]
   [app.main.store :as st]
   [app.main.ui.ds.controls.select :refer [select*]]
   [app.util.i18n :refer [tr]]
   [rumext.v2 :as mf]))

(def ^:private file-option "file")

(mf/defc board-theme-menu*
  "Theme that gives the values to the tokens of the boards `ids` and of
  their children. Only for the files with themes, or for a board that keeps
  one that is gone."
  [{:keys [ids theme-id]}]
  (let [themes  (mf/deref refs/workspace-token-themes-no-hidden)

        gone?   (and (some? theme-id)
                     (not-any? #(= theme-id (ctob/get-id %)) themes))

        options (mf/with-memo [themes theme-id gone?]
                  (cond-> [{:id file-option :label (tr "workspace.options.board-theme.file")}]
                    gone?
                    (conj {:id (str theme-id) :label (tr "workspace.options.board-theme.gone")})
                    :always
                    (into (map (fn [theme]
                                 {:id (str (ctob/get-id theme))
                                  :label (ctob/get-theme-path theme)}))
                          themes)))

        on-change
        (mf/use-fn
         (mf/deps ids)
         (fn [id]
           (st/emit! (dwtbt/set-board-theme ids (when (not= id file-option) (uuid/parse id))))))]

    (when (or (seq themes) gone?)
      [:section {:class (stl/css :board-theme)
                 :aria-label (tr "workspace.options.board-theme")}
       [:span {:class (stl/css :board-theme-title)}
        (tr "workspace.options.board-theme")]
       [:> select* {:class (stl/css :board-theme-select)
                    :aria-label (tr "workspace.options.board-theme")
                    :default-selected (if (some? theme-id) (str theme-id) file-option)
                    :options options
                    :on-change on-change}]])))
