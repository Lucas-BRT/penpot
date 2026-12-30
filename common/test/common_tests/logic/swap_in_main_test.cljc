;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.swap-in-main-test
  (:require
   [app.common.files.changes-builder :as pcb]
   [app.common.files.helpers :as cfh]
   [app.common.files.validate :as cfv]
   [app.common.logic.libraries :as cll]
   [app.common.logic.swap :as clsw]
   [app.common.logic.variants :as clv]
   [app.common.test-helpers.components :as thc]
   [app.common.test-helpers.compositions :as tho]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.types.component :as ctk]
   [app.common.types.text :as txt]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

;; Swapping a nested copy inside a component main must also update the copies
;; of that main (and the copies of the mains that contain them), in the same
;; change set. Otherwise the swap alone leaves them with a stale reference.

(defn- first-child-id
  [file shape-label & {:keys [page-label]}]
  (-> (ths/get-shape file shape-label :page-label page-label)
      :shapes
      first))

(defn- setup
  "Components A and B; main X holds a copy of A (:nested-a); main Y holds a
  copy of X (:nested-x). Copies of X on page 1 and page 2, and a copy of Y."
  []
  (-> (thf/sample-file :file1 :page-label :page-1)
      (tho/add-simple-component :comp-a :frame-a :child-a
                                :root-params {:name "a"})
      (tho/add-simple-component :comp-b :frame-b :child-b
                                :root-params {:name "b"})

      (tho/add-frame :frame-x :name "x")
      (thc/instantiate-component :comp-a :nested-a :parent-label :frame-x)
      (thc/make-component :comp-x :frame-x)

      (tho/add-frame :frame-y :name "y")
      (thc/instantiate-component :comp-x :nested-x :parent-label :frame-y)
      (thc/make-component :comp-y :frame-y)

      (thc/instantiate-component :comp-x :copy-x :children-labels [:copy-x-nested-a])
      (thc/instantiate-component :comp-y :copy-y :children-labels [:copy-y-nested-x])

      (thf/add-sample-page :page-2)
      (thc/instantiate-component :comp-x :copy-x-2 :children-labels [:copy-x-2-nested-a])
      (thf/switch-to-page :page-1)))

(defn- nested-component
  "Component id and file of the shape, to compare against the swapped one."
  [file shape-label & {:keys [page-label]}]
  (-> (ths/get-shape file shape-label :page-label page-label)
      (select-keys [:component-id :component-file])))

(defn- swap-changes
  "The swap of `shape-label` by `component-label`, as the workspace builds it,
  before any propagation to copies."
  [file shape-label component-label]
  (let [page      (thf/current-page file)
        shape     (ths/get-shape file shape-label)
        libraries {(:id file) file}

        [_new-shape _all-parents changes]
        (clsw/generate-component-swap (pcb/empty-changes nil (:id page))
                                      (:objects page)
                                      shape
                                      (:data file)
                                      page
                                      libraries
                                      (thi/id component-label)
                                      0
                                      nil
                                      (select-keys shape ctk/swap-keep-attrs)
                                      false)]
    changes))

(defn- propagate
  [file changes]
  (cll/generate-main-propagation changes (:id file) {(:id file) file}))

(defn- validation-codes
  [file]
  (->> (cfv/validate-file file {(:id file) file})
       (map :code)
       (set)))

(t/deftest swap-in-main-without-propagation-leaves-copies-stale
  (let [file     (setup)
        changes  (swap-changes file :nested-a :comp-b)
        file'    (thf/apply-changes file changes :validate? false)]
    (t/is (contains? (validation-codes file') :component-id-mismatch))))

(t/deftest swap-in-main-updates-copies-in-same-changes
  (let [file     (setup)
        changes  (propagate file (swap-changes file :nested-a :comp-b))
        file'    (thf/apply-changes file changes)
        expected {:component-id   (thi/id :comp-b)
                  :component-file (:id file)}]
    (t/is (nil? (cfv/validate-file file' {(:id file') file'})))
    (t/is (= expected (nested-component file' :nested-a)))
    (t/is (= expected (nested-component file' :copy-x-nested-a)))
    (t/is (= expected (nested-component file' :copy-x-2-nested-a :page-label :page-2)))))

(t/deftest swap-in-main-updates-copies-of-containing-mains
  (let [file      (setup)
        changes   (propagate file (swap-changes file :nested-a :comp-b))
        file'     (thf/apply-changes file changes)
        expected  {:component-id   (thi/id :comp-b)
                   :component-file (:id file)}
        nested-id (fn [file label]
                    (-> (ths/get-shape-by-id file (first-child-id file label))
                        (select-keys [:component-id :component-file])))]
    (t/is (nil? (cfv/validate-file file' {(:id file') file'})))
    (t/is (= expected (nested-id file' :nested-x)))
    (t/is (= expected (nested-id file' :copy-y-nested-x)))))

(t/deftest swap-in-main-undo-restores-all-copies
  (let [file     (setup)
        changes  (propagate file (swap-changes file :nested-a :comp-b))
        file'    (thf/apply-changes file changes)
        file''   (thf/apply-undo-changes file' changes)
        expected {:component-id   (thi/id :comp-a)
                  :component-file (:id file)}]
    (t/is (nil? (cfv/validate-file file'' {(:id file'') file''})))
    (t/is (= expected (nested-component file'' :nested-a)))
    (t/is (= expected (nested-component file'' :copy-x-nested-a)))
    (t/is (= expected (nested-component file'' :copy-x-2-nested-a :page-label :page-2)))))

(t/deftest swap-in-main-keeps-swapped-copy-override
  (let [file     (setup)
        ;; The copy of X swaps its nested shape to C, so it carries a swap slot
        file     (-> file
                     (tho/add-simple-component :comp-c :frame-c :child-c
                                               :root-params {:name "c"})
                     (tho/swap-component-in-shape :copy-x-nested-a :comp-c
                                                  :new-shape-label :copy-x-nested-c))
        changes  (propagate file (swap-changes file :nested-a :comp-b))
        file'    (thf/apply-changes file changes)]
    (t/is (nil? (cfv/validate-file file' {(:id file') file'})))
    (t/is (= {:component-id   (thi/id :comp-c)
              :component-file (:id file)}
             (nested-component file' :copy-x-nested-c)))
    ;; The copy on the other page follows the main
    (t/is (= (thi/id :comp-b)
             (:component-id (nested-component file' :copy-x-2-nested-a :page-label :page-2))))))

(t/deftest swap-in-copy-generates-no-propagation
  (let [file    (setup)
        changes (swap-changes file :copy-x-nested-a :comp-b)
        result  (propagate file changes)]
    (t/is (= (:redo-changes changes) (:redo-changes result)))
    (t/is (= (:undo-changes changes) (:undo-changes result)))))

(t/deftest swap-in-main-to-library-component
  (let [library   (-> (thf/sample-file :library-file)
                      (tho/add-simple-component :lib-comp-b :lib-frame-b :lib-child-b
                                                :root-params {:name "b"}))
        file      (setup)
        libraries {(:id file) file
                   (:id library) library}
        page      (thf/current-page file)
        shape     (ths/get-shape file :nested-a)

        [_new-shape _all-parents changes]
        (clsw/generate-component-swap (pcb/empty-changes nil (:id page))
                                      (:objects page)
                                      shape
                                      (:data library)
                                      page
                                      libraries
                                      (thi/id :lib-comp-b)
                                      0
                                      nil
                                      (select-keys shape ctk/swap-keep-attrs)
                                      false)
        changes   (cll/generate-main-propagation changes (:id file) libraries)
        file'     (thf/apply-changes file changes :validate? false)
        file''    (thf/apply-undo-changes file' changes)
        libs'     {(:id file') file' (:id library) library}
        libs''    {(:id file'') file'' (:id library) library}
        swapped   {:component-id   (thi/id :lib-comp-b)
                   :component-file (:id library)}
        original  {:component-id   (thi/id :comp-a)
                   :component-file (:id file)}]
    (t/is (nil? (cfv/validate-file file' libs')))
    (t/is (= swapped (nested-component file' :nested-a)))
    (t/is (= swapped (nested-component file' :copy-x-nested-a)))
    (t/is (= swapped (nested-component file' :copy-x-2-nested-a :page-label :page-2)))
    (t/is (nil? (cfv/validate-file file'' libs'')))
    (t/is (= original (nested-component file'' :nested-a)))
    (t/is (= original (nested-component file'' :copy-x-nested-a)))
    (t/is (= original (nested-component file'' :copy-x-2-nested-a :page-label :page-2)))))

;; Switching the variant of a nested copy inside a main: the copies of that
;; main keep what they changed in the layers both variants have.

(defn- add-variant
  "A variant `component-label` with a label, a box, a copy of the icon A and
   an own layer, named `own-name`."
  [file component-label root-label value label-color own-name]
  (-> file
      (ths/add-sample-shape root-label {:type :frame :name "Badge" :parent-label :variants
                                        :variant-id (thi/id :variants) :variant-name value
                                        :x 1000 :y (if (= value "A") 1000 1200) :width 100 :height 100})
      (ths/add-sample-shape (thi/new-id! :any) {:type :text :name "Label" :parent-label root-label
                                                :content (txt/change-text nil "Ok")
                                                :fills (ths/sample-fills-color :fill-color label-color)})
      (ths/add-sample-shape (thi/new-id! :any) {:type :rect :name "Box" :parent-label root-label
                                                :width (if (= value "A") 10 30) :height 10
                                                :fills (ths/sample-fills-color :fill-color label-color)})
      (ths/add-sample-shape (thi/new-id! :any) {:type :rect :name own-name :parent-label root-label})
      (thc/instantiate-component :icon-a (thi/new-id! :any) :parent-label root-label)
      (thc/make-component component-label root-label)
      (thc/update-component component-label {:variant-id (thi/id :variants)
                                             :variant-properties [{:name "Kind" :value value}]})))

(defn- layer
  "The layer called `layer-name` under the shape `label`."
  [file label layer-name]
  (->> (cfh/get-children (:objects (thf/current-page file)) (thi/id label))
       (filter #(= layer-name (:name %)))
       (first)))

(defn- change-layer
  [file label layer-name f]
  (thi/set-id! :changed-layer (:id (layer file label layer-name)))
  (tho/change-shape file :changed-layer f))

(defn- setup-variants
  "Component Card holds a Badge in its variant A; :copy is a copy of Card."
  []
  (-> (thf/sample-file :file1)
      (tho/add-simple-component :icon-a :icon-a-root :icon-a-child :root-params {:name "Icon"})
      (tho/add-simple-component :icon-b :icon-b-root :icon-b-child :root-params {:name "Other icon"})
      (ths/add-sample-shape :variants {:type :frame :name "Badge" :is-variant-container true :x 1000 :y 1000 :width 100 :height 300})
      (add-variant :badge-a :badge-a-root "A" "#111111" "Only A")
      (add-variant :badge-b :badge-b-root "B" "#222222" "Only B")
      (tho/add-frame :card-root :name "Card")
      (thc/instantiate-component :badge-a :badge :parent-label :card-root)
      (thc/make-component :card :card-root)
      (thc/instantiate-component :card :copy)))

(defn- switch-changes
  [file shape-label component-label]
  (let [page            (thf/current-page file)
        [_ changes _] (clv/generate-component-swap-in-place (pcb/empty-changes nil (:id page)) page
                                                            {(:id file) file} (:data file)
                                                            (ths/get-shape file shape-label)
                                                            (thi/id component-label) true)]
    (propagate file changes)))

(defn- switch
  "Switches `shape-label` and syncs its copies. Checks that the file is
   valid, that syncing again changes nothing and that the undo restores it."
  [file shape-label component-label]
  (let [changes (switch-changes file shape-label component-label)
        file'   (thf/apply-changes file changes)
        again   (cll/generate-sync-file-changes (pcb/empty-changes) nil :components (:id file) (thi/id :card)
                                                (:id file) {(:id file) file'} (:id file))]
    (t/is (nil? (cfv/validate-file file' {(:id file') file'})))
    (t/is (= (get-in file' [:data :pages-index])
             (get-in (thf/apply-changes file' again) [:data :pages-index])))
    (t/is (= (get-in file [:data :pages-index])
             (get-in (thf/apply-undo-changes file' changes) [:data :pages-index])))
    file'))

(defn- fill-color [shape] (-> shape :fills first :fill-color))
(defn- red [shape] (assoc shape :fills (ths/sample-fills-color :fill-color "#ff0000")))

(t/deftest switch-in-main-keeps-the-overrides-of-the-copies
  (let [file  (-> (setup-variants)
                  (change-layer :copy "Label" #(update % :content txt/change-text "Save"))
                  (change-layer :copy "Box" red))
        file' (switch file :badge :badge-b)]
    (t/is (= "Save" (txt/content->text (:content (layer file' :copy "Label")))))
    (t/is (= (:id (layer file :copy "Label")) (:id (layer file' :copy "Label"))))
    (t/is (= "#ff0000" (fill-color (layer file' :copy "Box"))))
    ;; what the copy did not change comes from the new variant
    (t/is (= 30 (:width (layer file' :copy "Box"))))
    (t/is (nil? (layer file' :copy "Only A")))
    (t/is (some? (layer file' :copy "Only B")))))

(t/deftest switch-in-main-changes-the-copies-without-overrides
  (let [file' (switch (setup-variants) :badge :badge-b)]
    (t/is (= "#222222" (fill-color (layer file' :badge "Box"))))
    (t/is (= "#222222" (fill-color (layer file' :copy "Box"))))
    (t/is (= 30 (:width (layer file' :copy "Box"))))))

(t/deftest switch-in-main-keeps-the-swaps-of-the-copies
  (let [file  (setup-variants)
        _     (thi/set-id! :copy-icon (:id (layer file :copy "Icon")))
        file  (tho/swap-component-in-shape file :copy-icon :icon-b :new-shape-label :copy-icon-b)
        file' (switch file :badge :badge-b)]
    (t/is (= (thi/id :icon-b) (:component-id (ths/get-shape file' :copy-icon-b))))
    (t/is (= (:id (layer file' :badge "Icon")) (:shape-ref (ths/get-shape file' :copy-icon-b))))))

(t/deftest switch-in-main-with-a-swap-of-the-main
  (let [file  (-> (setup-variants)
                  (change-layer :copy "Box" red))
        _     (thi/set-id! :main-icon (:id (layer file :badge "Icon")))
        file  (tho/swap-component-in-shape file :main-icon :icon-b :new-shape-label :main-icon-b)
        file' (switch file :badge :badge-b)]
    (t/is (= (thi/id :icon-b) (:component-id (ths/get-shape file' :main-icon-b))))
    (t/is (= (thi/id :icon-b) (:component-id (layer file' :copy "Other icon"))))
    (t/is (= "#ff0000" (fill-color (layer file' :copy "Box"))))))

(t/deftest switch-in-main-and-back-keeps-the-overrides-of-the-copies
  (let [file' (-> (setup-variants)
                  (change-layer :copy "Label" #(update % :content txt/change-text "Save"))
                  (switch :badge :badge-b)
                  (switch :badge :badge-a))]
    (t/is (= "Save" (txt/content->text (:content (layer file' :copy "Label")))))
    (t/is (some? (layer file' :copy "Only A")))))

(defn- setup-nested
  "Component Page holds a copy of Card (:page-card); :page-copy is a copy of
   Page, with its own letters."
  []
  (-> (setup-variants)
      (tho/add-frame :page-root :name "Page")
      (thc/instantiate-component :card :page-card :parent-label :page-root :children-labels [:page-badge])
      (thc/make-component :page :page-root)
      (thc/instantiate-component :page :page-copy)
      (change-layer :page-copy "Label" #(update % :content txt/change-text "Save"))))

(t/deftest switch-in-main-keeps-the-overrides-of-the-copies-that-nest-it
  (let [file' (switch (setup-nested) :badge :badge-b)]
    (t/is (= "Save" (txt/content->text (:content (layer file' :page-copy "Label")))))
    (t/is (= "#222222" (fill-color (layer file' :page-copy "Box"))))))

(t/deftest switch-in-a-copy-inside-a-main-keeps-the-overrides-of-its-copies
  (let [file' (switch (setup-nested) :page-badge :badge-b)]
    (t/is (= "Save" (txt/content->text (:content (layer file' :page-copy "Label")))))
    (t/is (= "#222222" (fill-color (layer file' :page-copy "Box"))))
    (t/is (= "#111111" (fill-color (layer file' :copy "Box"))))))
