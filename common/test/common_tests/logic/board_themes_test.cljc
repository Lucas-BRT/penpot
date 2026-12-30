;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.board-themes-test
  (:require
   [app.common.files.changes-builder :as pcb]
   [app.common.files.tokens :as cfo]
   [app.common.files.validate :as cfv]
   [app.common.logic.board-themes :as clbt]
   [app.common.logic.tokens-propagation :as cltp]
   [app.common.test-helpers.components :as thc]
   [app.common.test-helpers.compositions :as tho]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.test-helpers.tokens :as tht]
   [app.common.types.text :as txt]
   [app.common.types.tokens-lib :as ctob]
   [app.common.types.tokens-status :as ctos]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

;; ---- Helpers

(def ^:private dark (thi/new-id! :dark))

(defn- entries
  [values]
  (into {} (map (fn [[token-name value]] [token-name {:name token-name :resolved-value value}])) values))

(defn- resolved
  [file-values theme-values]
  (let [file-tokens (entries file-values)]
    (clbt/add-theme-tokens file-tokens dark file-tokens (entries theme-values))))

(def ^:private tokens
  (resolved {"bg" "#ffffff" "fg" "#000000" "radius" 4}
            {"bg" "#111111" "fg" "#eeeeee"}))

(defn- apply-tokens
  [file label applied]
  (ths/update-shape file label :applied-tokens applied))

(defn- set-theme
  [file label theme-id]
  (ths/update-shape file label :token-theme theme-id))

(defn- propagate
  [file resolved-tokens]
  (let [page (thf/current-page file)]
    (thf/apply-changes
     file
     (-> (pcb/empty-changes nil (:id page))
         (pcb/with-page page)
         (cltp/generate-token-propagation (:objects page)
                                          resolved-tokens
                                          (tht/applied-targets (:objects page))
                                          {})))))

(defn- color
  [file label]
  (-> (ths/get-shape file label) :fills first :fill-color))

(defn- text-color
  [file label]
  (->> (ths/get-shape file label) :content
       (txt/node-seq txt/is-text-node?)
       (first) :fills (first) :fill-color))

(defn- setup-boards
  []
  (-> (thf/sample-file :file1)
      (tho/add-frame :board)
      (tho/add-rect :rect :parent-label :board)
      (tho/add-frame :inner :parent-label :board)
      (tho/add-rect :inner-rect :parent-label :inner)
      (tho/add-rect :outside)
      (apply-tokens :board {:fill "bg"})
      (apply-tokens :rect {:fill "fg" :r1 "radius"})
      (apply-tokens :inner-rect {:fill "fg"})
      (apply-tokens :outside {:fill "fg"})))

(defn- setup-component
  "A component with a rect and a text that apply tokens, and a copy of it
  inside a board with a theme."
  []
  (-> (thf/sample-file :file1)
      (tho/add-frame :main)
      (tho/add-rect :main-rect :parent-label :main)
      (tho/add-text :main-text "Hello" :text-params {:parent-label :main})
      (apply-tokens :main-rect {:fill "fg"})
      (apply-tokens :main-text {:fill "fg"})
      (thc/make-component :component :main)
      (tho/add-frame :board)
      (set-theme :board dark)
      (thc/instantiate-component :component :copy
                                 :parent-label :board
                                 :children-labels [:copy-rect :copy-text])
      (propagate tokens)))

;; ---- Resolution

(t/deftest entry-names-keep-the-name-of-the-token
  (t/is (= "color.bg" (clbt/token-name "color.bg")))
  (t/is (= #{"bg" "fg" "radius"} (into #{} (map clbt/token-name) (keys tokens)))))

(t/deftest theme-sets-replace-the-ones-of-the-group
  (let [lib    (-> (ctob/make-tokens-lib)
                   (ctob/add-set (ctob/make-token-set :id (thi/new-id! :core) :name "core"))
                   (ctob/add-set (ctob/make-token-set :id (thi/new-id! :light-set) :name "light"))
                   (ctob/add-set (ctob/make-token-set :id (thi/new-id! :dark-set) :name "dark"))
                   (ctob/add-theme (ctob/make-token-theme :id (thi/new-id! :light-theme) :group "mode" :name "Light"
                                                          :sets #{"core" "light"}))
                   (ctob/add-theme (ctob/make-token-theme :id (thi/new-id! :dark-theme) :group "mode" :name "Dark"
                                                          :sets #{"core" "dark"})))
        status (cfo/activate-theme (ctos/make-tokens-status) lib (thi/id :light-theme))]
    (t/is (= [(thi/id :core) (thi/id :light-set)]
             (map first (cfo/get-active-token-sets status lib))))
    (t/is (= [(thi/id :core) (thi/id :dark-set)]
             (map first (cfo/get-theme-token-sets status lib (thi/id :dark-theme)))))
    (t/is (nil? (cfo/get-theme-token-sets status lib (thi/new-id! :other))))))

;; ---- Propagation

(t/deftest board-theme-sets-the-board-and-its-children
  (let [file (-> (setup-boards)
                 (set-theme :board dark)
                 (propagate tokens))]
    (t/is (= "#111111" (color file :board)))
    (t/is (= "#eeeeee" (color file :rect)))
    (t/is (= "#eeeeee" (color file :inner-rect)))
    (t/is (= "#000000" (color file :outside)))
    (t/is (= 4 (:r1 (ths/get-shape file :rect))) "a token the theme doesn't have is the one of the file")))

(t/deftest nearest-board-theme-decides
  (let [light (thi/new-id! :light)
        file-tokens (entries {"bg" "#ffffff" "fg" "#000000"})
        file  (-> (setup-boards)
                  (set-theme :board dark)
                  (set-theme :inner light)
                  (propagate (clbt/add-theme-tokens tokens light file-tokens (entries {"fg" "#222222"}))))]
    (t/is (= "#eeeeee" (color file :rect)))
    (t/is (= "#222222" (color file :inner-rect)))))

(t/deftest removing-the-theme-gives-the-values-of-the-file
  (let [file (-> (setup-boards)
                 (set-theme :board dark)
                 (propagate tokens)
                 (set-theme :board nil)
                 (propagate tokens))]
    (t/is (= "#ffffff" (color file :board)))
    (t/is (= "#000000" (color file :rect)))))

(t/deftest reader-without-the-theme-keeps-the-values
  (let [file    (-> (setup-boards)
                    (set-theme :board dark)
                    (propagate tokens))
        page    (thf/current-page file)
        objects (cltp/correct-objects page (entries {"bg" "#ff0000" "fg" "#00ff00"}) {})]
    (t/is (= "#eeeeee" (get-in objects [(thi/id :rect) :fills 0 :fill-color])))
    (t/is (= "#00ff00" (get-in objects [(thi/id :outside) :fills 0 :fill-color])))))

;; ---- Components

(t/deftest sync-keeps-the-values-of-the-theme-of-the-copy
  (let [file  (setup-component)
        file' (-> file
                  (tho/change-shape :main-rect #(assoc % :opacity 0.5))
                  (tho/change-shape :main-text #(assoc % :opacity 0.5))
                  (tho/propagate-component-changes :component))]
    (t/is (= "#eeeeee" (color file :copy-rect)))
    (t/is (= 0.5 (:opacity (ths/get-shape file' :copy-rect))))
    (t/is (= "#eeeeee" (color file' :copy-rect)))
    (t/is (= "#eeeeee" (text-color file' :copy-text)))
    (t/is (= "#000000" (color file' :main-rect)))
    (t/is (empty? (:touched (ths/get-shape file' :copy-rect))))
    (t/is (empty? (cfv/validate-file file' {})))))

(t/deftest sync-of-the-letters-keeps-the-color-of-the-theme
  (let [file' (-> (setup-component)
                  (tho/change-shape :main-text #(update % :content txt/change-text "Bye"))
                  (tho/propagate-component-changes :component))
        copy  (ths/get-shape file' :copy-text)]
    (t/is (= "Bye" (txt/content->text (:content copy))))
    (t/is (= "#eeeeee" (text-color file' :copy-text)))))

(t/deftest sync-copies-the-value-of-another-token
  (let [file' (-> (setup-component)
                  (tho/change-shape :main-rect #(assoc % :applied-tokens {:fill "bg"}))
                  (tho/change-shape :main-rect
                                    #(assoc % :fills (ths/sample-fills-color :fill-color "#ffffff"))
                                    {:ignore-touched true})
                  (tho/propagate-component-changes :component))]
    (t/is (= {:fill "bg"} (:applied-tokens (ths/get-shape file' :copy-rect))))
    (t/is (= "#111111" (color (propagate file' tokens) :copy-rect)))))

(t/deftest copies-inherit-the-theme-of-a-board-of-the-main
  (let [file' (-> (setup-component)
                  (tho/change-shape :main #(assoc % :token-theme dark))
                  (tho/propagate-component-changes :component))]
    (t/is (= dark (:token-theme (ths/get-shape file' :copy))))
    (t/is (empty? (:touched (ths/get-shape file' :copy))))
    (t/is (empty? (cfv/validate-file file' {})))))

(t/deftest theme-of-a-copy-is-an-override
  (let [other (thi/new-id! :other)
        file' (-> (setup-component)
                  (tho/change-shape :copy #(assoc % :token-theme other))
                  (tho/change-shape :main #(assoc % :token-theme dark))
                  (tho/propagate-component-changes :component))]
    (t/is (= other (:token-theme (ths/get-shape file' :copy))))
    (t/is (= #{:token-theme} (:touched (ths/get-shape file' :copy))))))
