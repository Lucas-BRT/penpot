;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.component-properties-test
  (:require
   [app.common.files.changes :as cfc]
   [app.common.files.changes-builder :as pcb]
   [app.common.files.helpers :as cfh]
   [app.common.files.validate :as cfv]
   [app.common.logic.component-properties :as clcp]
   [app.common.logic.duplicate :as cld]
   [app.common.logic.libraries :as cll]
   [app.common.logic.shapes :as cls]
   [app.common.logic.variants :as clv]
   [app.common.schema :as sm]
   [app.common.test-helpers.components :as thc]
   [app.common.test-helpers.compositions :as tho]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.test-helpers.variants :as thv]
   [app.common.types.component :as ctk]
   [app.common.types.components-list :as ctkl]
   [app.common.types.container :as ctn]
   [app.common.types.text :as txt]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

;; ---- Helpers

(defn- changes-of
  [file]
  (let [page (thf/current-page file)]
    (-> (pcb/empty-changes nil (:id page))
        (pcb/with-page page)
        (pcb/with-objects (:objects page))
        (pcb/with-library-data (:data file)))))

(defn- check
  "Applies `changes`. Checks that the file is valid and the undo restores it."
  [file changes]
  (let [file'  (thf/apply-changes file changes)
        file'' (thf/apply-undo-changes file' changes)
        state  (fn [file]
                 [(get-in file [:data :pages-index])
                  (update-vals (get-in file [:data :components]) #(dissoc % :modified-at))])]
    (t/is (nil? (cfv/validate-file file' {(:id file) file'})))
    (t/is (= (state file) (state file'')))
    file'))

(defn- shape-of [file label] (ths/get-shape file label))
(defn- component [file label] (ctkl/get-component (:data file) (thi/id label)))
(defn- component-props [file label] (clcp/get-properties (:data file) (component file label)))

(defn- add-property
  [file label type name]
  (check file (clcp/generate-add-property (changes-of file) (shape-of file label) type name)))

(defn- property-id
  [file component-label name]
  (some #(when (= name (:name %)) (:id %)) (component-props file component-label)))

(defn- layer
  "The layer called `layer-name` under the shape `label`."
  [file label layer-name]
  (->> (cfh/get-children (:objects (thf/current-page file)) (thi/id label))
       (filter #(= layer-name (:name %)))
       (first)))

(defn- copy-props
  "The properties a copy shows: name -> name of its layer in the copy."
  [file label]
  (into {}
        (map (fn [{:keys [property shape]}] [(:name property) (:name shape)]))
        (clcp/get-copy-properties (ctn/make-container (thf/current-page file) :page)
                                  {(:id file) file} (shape-of file label))))

(defn- copy-layer
  "The layer of a copy linked to a property."
  [file label property-name]
  (some #(when (= property-name (:name (:property %))) (:shape %))
        (clcp/get-copy-properties (ctn/make-container (thf/current-page file) :page)
                                  {(:id file) file} (shape-of file label))))

(defn- change-from-property
  [file label property-name f]
  (thi/set-id! :changed-layer (:id (copy-layer file label property-name)))
  (tho/change-shape file :changed-layer f))

(defn- hide [shape] (assoc shape :hidden true))

(defn- setup
  "Component Button with a label and an icon, and its copy."
  []
  (-> (thf/sample-file :file1)
      (tho/add-frame :main :name "Button")
      (ths/add-sample-shape :label {:type :text :name "Label" :parent-label :main
                                    :content (txt/change-text nil "Ok")})
      (ths/add-sample-shape :glyph {:type :rect :name "Glyph" :parent-label :main})
      (thc/make-component :button :main)
      (thc/instantiate-component :button :copy)))

(defn- setup-variants
  "A Button with two variants, whose glyphs have different names, linked to
   properties of the same name; and a copy of the first one."
  []
  (let [add-variant (fn [file component-label root-label value glyph]
                      (-> file
                          (ths/add-sample-shape root-label {:type :frame :name "Button" :parent-label :variants
                                                            :variant-id (thi/id :variants) :variant-name value})
                          (ths/add-sample-shape (keyword (str "label-" value))
                                                {:type :text :name (str "Label " value) :parent-label root-label
                                                 :content (txt/change-text nil "Ok")})
                          (ths/add-sample-shape (keyword glyph) {:type :rect :name glyph :parent-label root-label})
                          (thc/make-component component-label root-label)
                          (thc/update-component component-label
                                                {:variant-id (thi/id :variants)
                                                 :variant-properties [{:name "Kind" :value value}]})))]
    (-> (thf/sample-file :file1)
        (ths/add-sample-shape :variants {:type :frame :name "Button" :is-variant-container true})
        (add-variant :button-a :root-a "a" "Star")
        (add-variant :button-b :root-b "b" "Moon")
        (thc/instantiate-component :button-a :copy))))

(defn- switch
  [file label component-label]
  (let [page          (thf/current-page file)
        [_ changes _] (clv/generate-component-swap-in-place (pcb/empty-changes nil (:id page)) page
                                                            {(:id file) file} (:data file) (shape-of file label)
                                                            (thi/id component-label) true)]
    (check file (cll/generate-main-propagation changes (:id file) {(:id file) file}))))

;; ---- The list of properties

(t/deftest a-layer-of-a-main-gets-a-property
  (let [file (add-property (setup) :glyph :boolean "Show icon")]
    (t/is (= [{:name "Show icon" :type :boolean :shape-id (thi/id :glyph)}]
             (map #(dissoc % :id) (component-props file :button))))
    (t/is (= {"Show icon" "Glyph"} (copy-props file :copy)))))

(t/deftest only-the-layers-of-a-main-get-properties
  (let [file (setup)]
    (doseq [shape [(shape-of file :main) (shape-of file :copy) (layer file :copy "Glyph")]]
      (t/is (empty? (:redo-changes (clcp/generate-add-property (changes-of file) shape :boolean "Show")))))))

(t/deftest a-layer-gets-one-property-of-each-type
  (let [file (add-property (setup) :glyph :boolean "Show icon")]
    (t/is (empty? (:redo-changes (clcp/generate-add-property (changes-of file) (shape-of file :glyph)
                                                             :boolean "Again"))))))

(t/deftest the-names-of-the-properties-are-unique
  (let [file (-> (setup)
                 (add-property :glyph :boolean "Show")
                 (add-property :label :boolean " Show "))]
    (t/is (= ["Show" "Show 1"] (map :name (component-props file :button))))))

(t/deftest a-property-is-renamed-and-removed
  (let [file    (add-property (setup) :glyph :boolean "Show icon")
        id      (property-id file :button "Show icon")
        renamed (check file (clcp/generate-rename-property (changes-of file) (thi/id :button) id "Icon"))
        removed (check renamed (clcp/generate-remove-property (changes-of renamed) (thi/id :button) id))]
    (t/is (= {"Icon" "Glyph"} (copy-props renamed :copy)))
    (t/is (empty? (:redo-changes (clcp/generate-rename-property (changes-of file) (thi/id :button) id "  "))))
    (t/is (= {} (copy-props removed :copy)))
    (t/is (not (contains? (component removed :button) :layer-properties)))))

(t/deftest the-property-of-a-deleted-layer-is-gone
  (let [file        (add-property (setup) :glyph :boolean "Show icon")
        page        (thf/current-page file)
        [_ changes] (cls/generate-delete-shapes (changes-of file) file page (:objects page) #{(thi/id :glyph)} {})
        file'       (check file (cll/generate-main-propagation changes (:id file) {(:id file) file}))]
    (t/is (= [] (component-props file' :button)))
    (t/is (= {} (copy-props file' :copy)))
    (t/is (= {"Show icon" "Glyph"} (copy-props (thf/apply-undo-changes file' changes) :copy)))))

(t/deftest other-edits-of-the-component-keep-its-properties
  (let [file  (add-property (setup) :glyph :boolean "Show icon")
        ;; a client that does not know the properties
        plain (update file :data cfc/process-changes
                      [{:type :mod-component :id (thi/id :button) :name "Other"}] false)]
    (t/is (= "Other" (:name (component plain :button))))
    (t/is (= {"Show icon" "Glyph"} (copy-props plain :copy)))))

(t/deftest a-duplicated-component-has-its-own-properties
  (let [file        (add-property (setup) :glyph :boolean "Show icon")
        [_ changes] (cld/generate-duplicate-component (changes-of file) file (thi/id :button)
                                                      (thi/new-id! :button-2))
        file'       (thf/apply-changes file changes)
        [before]    (component-props file' :button)
        [after]     (component-props file' :button-2)]
    (t/is (= "Show icon" (:name after)))
    (t/is (not= (:id before) (:id after)))
    (t/is (not= (:shape-id before) (:shape-id after)))))

(t/deftest the-properties-go-through-a-file-export
  (let [file      (add-property (setup) :glyph :boolean "Show icon")
        encode    (sm/encoder ctk/schema:component sm/json-transformer)
        decode    (sm/decoder ctk/schema:component sm/json-transformer)
        component (component file :button)
        decoded   (decode (update (encode component) :layer-properties
                                  (partial mapv #(-> % (update :type name) (update :id str) (update :shape-id str)))))]
    (t/is (ctk/check-component decoded))
    (t/is (= (:layer-properties component) (:layer-properties decoded)))))

;; ---- Boolean properties

(t/deftest a-boolean-property-hides-the-layer-of-the-copy
  (let [file  (-> (setup)
                  (add-property :glyph :boolean "Show icon")
                  (change-from-property :copy "Show icon" hide))
        file' (-> file
                  (tho/change-shape :glyph #(assoc % :opacity 0.5))
                  (tho/propagate-component-changes :button))
        glyph (copy-layer file' :copy "Show icon")]
    (t/is (true? (:hidden glyph)))
    (t/is (= 0.5 (:opacity glyph)))
    (t/is (= [{:shape-id (:id glyph) :group :visibility-group}]
             (ctn/get-copy-overrides (:objects (thf/current-page file')) (thi/id :copy))))))

(t/deftest a-copy-inside-another-main-shows-the-properties
  (let [file (-> (setup)
                 (add-property :glyph :boolean "Show icon")
                 (tho/add-frame :card-main :name "Card")
                 (thc/instantiate-component :button :nested :parent-label :card-main)
                 (thc/make-component :card :card-main)
                 (thc/instantiate-component :card :card-copy :children-labels [:nested-copy]))]
    (t/is (= {"Show icon" "Glyph"} (copy-props file :nested)))
    (t/is (= {"Show icon" "Glyph"} (copy-props file :nested-copy)))
    (t/is (= {} (copy-props file :card-copy)))))

(t/deftest a-switch-relates-the-properties-by-name
  (let [file (-> (setup-variants)
                 (add-property :Star :boolean "Show icon")
                 (add-property :Moon :boolean "Show icon")
                 (change-from-property :copy "Show icon" hide)
                 (switch :copy :button-b))]
    (t/is (= {"Show icon" "Moon"} (copy-props file :copy)))
    (t/is (true? (:hidden (copy-layer file :copy "Show icon"))))))

(t/deftest a-switch-without-that-property-shows-the-new-layer
  (let [file (-> (setup-variants)
                 (add-property :Star :boolean "Show icon")
                 (change-from-property :copy "Show icon" hide)
                 (switch :copy :button-b))]
    (t/is (= {} (copy-props file :copy)))
    (t/is (not (:hidden (layer file :copy "Moon"))))))

(t/deftest a-switch-inside-a-main-relates-the-properties-for-its-copies
  (let [file (-> (setup-variants)
                 (add-property :Star :boolean "Show icon")
                 (add-property :Moon :boolean "Show icon")
                 (tho/add-frame :card-main :name "Card")
                 (thc/instantiate-component :button-a :nested :parent-label :card-main)
                 (thc/make-component :card :card-main)
                 (thc/instantiate-component :card :card-copy :children-labels [:nested-copy])
                 (change-from-property :nested-copy "Show icon" hide)
                 (switch :nested :button-b))]
    (t/is (= {"Show icon" "Moon"} (copy-props file :nested-copy)))
    (t/is (true? (:hidden (copy-layer file :nested-copy "Show icon"))))))

;; ---- Text properties

(defn- type-text [text] #(update % :content txt/change-letters text))
(defn- text-of [shape] (txt/content->text (:content shape)))

(t/deftest only-a-text-gets-a-text-property
  (let [file (setup)]
    (t/is (empty? (:redo-changes (clcp/generate-add-property (changes-of file) (shape-of file :glyph)
                                                             :text "Label"))))
    (t/is (= {"Label" "Label"} (copy-props (add-property file :label :text "Label") :copy)))))

(t/deftest a-text-property-changes-the-letters-and-inherits-the-style
  (let [bold  #(txt/update-text-content % txt/is-text-node? merge {:font-weight "700"})
        file  (-> (setup)
                  (add-property :label :text "Label")
                  (change-from-property :copy "Label" (type-text "Save")))
        label (copy-layer file :copy "Label")
        file' (-> file
                  (tho/change-shape :label bold)
                  (tho/propagate-component-changes :button))
        text  (copy-layer file' :copy "Label")]
    (t/is (= #{:content-group :text-content-text} (:touched label)))
    (t/is (= "Save" (text-of text)))
    (t/is (= "700" (-> (txt/node-seq txt/is-text-node? (:content text)) first :font-weight)))))

(t/deftest new-letters-keep-the-styles-of-a-mixed-text
  (let [content (-> (txt/change-text nil "Hello world")
                    (assoc-in [:children 0 :children 0 :children]
                              [{:text "Hello " :font-weight "400"} {:text "world" :font-weight "700"}]))
        runs    #(map (juxt :text :font-weight) (txt/node-seq txt/is-text-node? %))]
    (t/is (= [["Hello " "400"] ["worlds" "700"]] (runs (txt/change-letters content "Hello worlds"))))
    (t/is (= #{:text-content-text} (txt/changed-groups content (txt/change-letters content "Hello worlds"))))
    (t/is (= content (txt/change-letters content "Hello world")))))

(t/deftest a-switch-keeps-the-text-of-a-property
  (let [file (-> (setup-variants)
                 (tho/change-shape :label-b (type-text "Cancel"))
                 (add-property :label-a :text "Label")
                 (add-property :label-b :text "Label")
                 (change-from-property :copy "Label" (type-text "Save"))
                 (switch :copy :button-b))
        text (copy-layer file :copy "Label")]
    (t/is (= "Save" (text-of text)))
    (t/is (= #{:content-group :text-content-text} (:touched text)))
    (t/is (= "Save" (text-of (copy-layer (switch file :copy :button-a) :copy "Label"))))))

;; ---- Exposed instances

(defn- setup-card
  "The Button of `setup-variants`, with a property to show the glyph of each
   variant, exposed by a Card; and a copy of the Card."
  []
  (-> (setup-variants)
      (add-property :Star :boolean "Show icon")
      (add-property :Moon :boolean "Show icon")
      (tho/add-frame :card-main :name "Card")
      (thc/instantiate-component :button-a :nested :parent-label :card-main)
      (thc/make-component :card :card-main)
      (thc/instantiate-component :card :card-copy :children-labels [:nested-copy])
      (add-property :nested :instance "Action")))

(t/deftest only-a-nested-copy-gets-an-instance-property
  (let [file (setup-card)]
    (t/is (= {"Action" "Button"} (copy-props file :card-copy)))
    (t/is (empty? (:redo-changes (clcp/generate-add-property (changes-of file) (shape-of file :Star)
                                                             :instance "Star"))))))

(t/deftest the-layers-of-an-exposed-instance-change-from-its-properties
  (let [file (-> (setup-card)
                 (change-from-property :nested-copy "Show icon" hide)
                 (tho/propagate-component-changes :card))]
    (t/is (= (thi/id :nested-copy) (:id (copy-layer file :card-copy "Action"))))
    (t/is (true? (:hidden (copy-layer file :nested-copy "Show icon"))))
    (t/is (not (:hidden (copy-layer file :nested "Show icon"))))))

(t/deftest a-switched-exposed-instance-stays-exposed
  (let [file (-> (setup-card)
                 (change-from-property :nested-copy "Show icon" hide)
                 (switch :nested-copy :button-b))]
    (t/is (= {"Action" "Button"} (copy-props file :card-copy)))
    (t/is (= (thi/id :nested-copy) (:id (copy-layer file :card-copy "Action"))))
    (t/is (= {"Show icon" "Moon"} (copy-props file :nested-copy)))
    (t/is (true? (:hidden (copy-layer file :nested-copy "Show icon"))))))

(t/deftest a-switch-relates-the-exposed-instances-by-name
  (let [nested-in (fn [file label root-label name]
                    (-> file
                        (thc/instantiate-component :button-a label :parent-label root-label)
                        (tho/change-shape label #(assoc % :name name))))
        file     (-> (setup-variants)
                     (add-property :Star :boolean "Show icon")
                     (thv/add-variant :cards :card-a :card-root-a :card-b :card-root-b)
                     (nested-in :nested-a :card-root-a "Accept")
                     (nested-in :nested-b :card-root-b "Confirm")
                     (thc/instantiate-component :card-a :card-copy :children-labels [:nested-copy])
                     (add-property :nested-a :instance "Action")
                     (add-property :nested-b :instance "Action")
                     (change-from-property :nested-copy "Show icon" hide)
                     (switch :card-copy :card-b))
        nested   (copy-layer file :card-copy "Action")]
    (t/is (= (thi/id :nested-b) (:shape-ref nested)))
    (thi/set-id! :nested-after (:id nested))
    (t/is (true? (:hidden (copy-layer file :nested-after "Show icon"))))))
