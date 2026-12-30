;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.comp-main-moves-layer-test
  "A layer that changes its parent inside a main moves in the copies too, with
  its id and its overrides, instead of being deleted and created again."
  (:require
   [app.common.files.changes :as cfc]
   [app.common.files.changes-builder :as pcb]
   [app.common.files.helpers :as cfh]
   [app.common.files.shapes-helpers :as cfsh]
   [app.common.files.validate :as cfv]
   [app.common.geom.point :as gpt]
   [app.common.geom.shapes :as gsh]
   [app.common.logic.groups :as clg]
   [app.common.logic.libraries :as cll]
   [app.common.logic.shapes :as cls]
   [app.common.math :as mth]
   [app.common.test-helpers.components :as thc]
   [app.common.test-helpers.compositions :as tho]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.types.component :as ctk]
   [app.common.types.modifiers :as ctm]
   [app.common.types.text :as txt]
   [app.common.uuid :as uuid]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

;; ---- Edits of a main, as the workspace makes them

(defn- page-changes
  [file]
  (let [page (thf/current-page file)]
    (-> (pcb/empty-changes nil (:id page))
        (pcb/with-page page)
        (pcb/with-file-data (:data file)))))

(defn- group
  [labels]
  (fn [file]
    (let [page    (thf/current-page file)
          objects (:objects page)
          [_ changes]
          (clg/prepare-create-group (page-changes file) (thi/new-id! :new-group) objects (:id page)
                                    (clg/shapes-for-group-or-mask objects (into #{} (map thi/id) labels))
                                    "Group" false)]
      changes)))

(defn- mask-layers
  [labels]
  (fn [file]
    (let [page    (thf/current-page file)
          objects (:objects page)
          [_ changes]
          (clg/generate-mask-changes nil (thi/new-id! :new-group) (:id page) objects
                                     (clg/shapes-for-group-or-mask objects (into #{} (map thi/id) labels)))]
      changes)))

(defn- ungroup
  [label]
  (fn [file]
    (let [page (thf/current-page file)]
      (clg/generate-ungroup-changes nil (:id page) (:objects page) [(thi/id label)]
                                    (get-in file [:data :pages-index])))))

(defn- wrap-in-board
  [labels]
  (fn [file]
    (let [objects (:objects (thf/current-page file))
          parent  (:parent-id (ths/get-shape file (first labels)))
          [_ changes]
          (cfsh/prepare-create-artboard-from-selection
           (page-changes file) (thi/new-id! :new-group) parent objects
           (into #{} (map thi/id) labels) nil "Board" false)]
      changes)))

(defn- relocate
  [labels parent-label index]
  (fn [file]
    (cls/generate-relocate (page-changes file) (thi/id parent-label) index
                           (into #{} (map thi/id) labels))))

;; ---- Checks

(defn- valid?
  [file]
  (nil? (cfv/validate-file file {(:id file) file})))

(defn- sync-component
  [file component-label]
  (cll/generate-sync-file-changes (pcb/empty-changes) nil :components (:id file) (thi/id component-label)
                                  (:id file) {(:id file) file} (:id file)))

(defn- edit
  "Applies the edit `edit-fn` of a main with the sync of its copies. Checks
   that the file is valid, that syncing again changes nothing, and that the
   undo brings back the file as it was."
  [file edit-fn component-label]
  (let [changes (cll/generate-main-propagation (edit-fn file) (:id file) {(:id file) file})
        file'   (thf/apply-changes file changes)
        file''  (thf/apply-undo-changes file' changes)]
    (t/is (valid? file'))
    (t/is (= (get-in file' [:data :pages-index])
             (get-in (thf/apply-changes file' (sync-component file' component-label)) [:data :pages-index])))
    (t/is (= (get-in file [:data :pages-index])
             (get-in file'' [:data :pages-index])))
    file'))

(defn- color
  [file label]
  (let [shape (ths/get-shape file label)]
    (-> shape :fills first :fill-color)))

(defn- letters
  [file label]
  (txt/content->text (:content (ths/get-shape file label))))

(defn- parent-of
  [file label]
  (let [objects (:objects (thf/current-page file))]
    (get objects (:parent-id (ths/get-shape file label)))))

(defn- structure
  "The names of the tree under the shape `label`."
  [file label]
  (let [objects (:objects (thf/current-page file))]
    (letfn [(node [id]
              (let [{:keys [name shapes]} (get objects id)]
                (if (seq shapes) [name (mapv node shapes)] name)))]
      (second (node (thi/id label))))))

(defn- places
  "Where each shape under the shape `label` is in it, by name."
  [file label]
  (let [objects (:objects (thf/current-page file))
        root    (ths/get-shape file label)]
    (into {}
          (map (fn [shape]
                 (let [{:keys [x y width height]} (gsh/shape->rect shape)]
                   [(:name shape) (mapv #(double (mth/precision % 2)) [(- x (:x root)) (- y (:y root)) width height])])))
          (cfh/get-children objects (:id root)))))

(defn- follows-main?
  [file main copy]
  (and (= (structure file main) (structure file copy))
       (= (places file main) (places file copy))))

;; ---- Setup

(defn- red [shape] (assoc shape :fills (ths/sample-fills-color :fill-color "#ff0000")))

(defn- type-letters
  [text]
  #(update % :content txt/change-text text))

(defn- label-by-name
  "Labels the shapes under the shape `label` by their names."
  [file label labels]
  (doseq [{:keys [id name]} (cfh/get-children (:objects (thf/current-page file)) (thi/id label))
          :when (contains? labels name)]
    (thi/set-id! (get labels name) id))
  file)

(defn- setup
  "Component :c with a text, a box and two boards, the first one with a dot,
   and its copy at another place, with its own letters and colors."
  []
  (-> (thf/sample-file :file1)
      (tho/add-frame :main :name "Main" :x 1000 :y 1000 :width 200 :height 200)
      (ths/add-sample-shape :label {:type :text :name "Label" :parent-label :main
                                    :x 1010 :y 1010 :width 40 :height 20
                                    :content (txt/change-text nil "Ok")})
      (ths/add-sample-shape :box {:type :rect :name "Box" :parent-label :main
                                  :x 1060 :y 1010 :width 20 :height 20})
      (ths/add-sample-shape :left {:type :frame :name "Left" :parent-label :main
                                   :x 1010 :y 1100 :width 80 :height 80})
      (ths/add-sample-shape :dot {:type :rect :name "Dot" :parent-label :left
                                  :x 1020 :y 1110 :width 10 :height 10})
      (ths/add-sample-shape :right {:type :frame :name "Right" :parent-label :main
                                    :x 1100 :y 1100 :width 80 :height 80})
      (thc/make-component :c :main)
      (thc/instantiate-component :c :copy)
      (label-by-name :copy {"Label" :copy-label "Box" :copy-box "Left" :copy-left "Dot" :copy-dot "Right" :copy-right})
      (tho/change-shape :copy-label (type-letters "Save"))
      (tho/change-shape :copy-box red)
      (tho/change-shape :copy-dot red)))

;; ---- Tests

(t/deftest group-in-main-keeps-the-overrides-of-the-copy
  (let [file (edit (setup) (group [:label :box]) :c)]
    (t/is (= "Save" (letters file :copy-label)))
    (t/is (= "#ff0000" (color file :copy-box)))
    (t/is (= (thi/id :new-group) (:shape-ref (parent-of file :copy-label))))
    (t/is (= (thi/id :new-group) (:shape-ref (parent-of file :copy-box))))
    (t/is (follows-main? file :main :copy))))

(t/deftest nested-groups-in-main-keep-the-overrides-of-the-copy
  ;; both groups reach the copy in one sync
  (let [file  (setup)
        inner (thf/apply-changes file ((group [:label]) file) :validate? false)
        _     (thi/set-id! :inner-group (thi/id :new-group))
        file' (edit inner (group [:inner-group :box]) :c)]
    (t/is (= "Save" (letters file' :copy-label)))
    (t/is (= "#ff0000" (color file' :copy-box)))
    (t/is (= (thi/id :inner-group) (:shape-ref (parent-of file' :copy-label))))
    (t/is (= (thi/id :new-group) (:shape-ref (parent-of file' :copy-box))))
    (t/is (follows-main? file' :main :copy))))

(t/deftest ungroup-in-main-keeps-the-overrides-of-the-copy
  (let [file (-> (setup)
                 (edit (group [:label :box]) :c)
                 (edit (ungroup :new-group) :c))]
    (t/is (= "Save" (letters file :copy-label)))
    (t/is (= "#ff0000" (color file :copy-box)))
    (t/is (= (thi/id :copy) (:id (parent-of file :copy-label))))
    (t/is (follows-main? file :main :copy))))

(t/deftest ungroup-reaching-the-copy-by-sync-keeps-its-overrides
  ;; as in a copy of another file, which the ungroup does not see
  (let [file    (edit (setup) (group [:label :box]) :c)
        page    (thf/current-page file)
        changes (clg/generate-ungroup-changes nil (:id page) (:objects page) [(thi/id :new-group)])
        file    (thf/apply-changes file changes :validate? false)
        file    (thf/apply-changes file (sync-component file :c))]
    (t/is (valid? file))
    (t/is (= "Save" (letters file :copy-label)))
    (t/is (= "#ff0000" (color file :copy-box)))
    (t/is (= (thi/id :copy) (:id (parent-of file :copy-label))))
    (t/is (follows-main? file :main :copy))))

(t/deftest board-in-main-keeps-the-overrides-of-the-copy
  (let [file (edit (setup) (wrap-in-board [:label :box]) :c)]
    (t/is (= "Save" (letters file :copy-label)))
    (t/is (= "#ff0000" (color file :copy-box)))
    (t/is (= (thi/id :new-group) (:shape-ref (parent-of file :copy-label))))
    (t/is (= (:id (parent-of file :copy-label)) (:frame-id (ths/get-shape file :copy-label))))
    (t/is (follows-main? file :main :copy))))

(t/deftest mask-in-main-keeps-the-overrides-of-the-copy
  (let [file (edit (setup) (mask-layers [:label :box]) :c)]
    (t/is (= "Save" (letters file :copy-label)))
    (t/is (= "#ff0000" (color file :copy-box)))
    (t/is (:masked-group (parent-of file :copy-label)))
    (t/is (follows-main? file :main :copy))))

(t/deftest move-between-boards-of-main-keeps-the-overrides-of-the-copy
  (let [file (edit (setup) (relocate [:dot] :right 0) :c)]
    (t/is (= "#ff0000" (color file :copy-dot)))
    (t/is (= (thi/id :copy-right) (:id (parent-of file :copy-dot))))
    (t/is (= (thi/id :copy-right) (:frame-id (ths/get-shape file :copy-dot))))
    (t/is (follows-main? file :main :copy))))

(t/deftest move-out-of-a-group-that-goes-away-keeps-the-overrides-of-the-copy
  (let [file  (edit (setup) (group [:box]) :c)
        file' (edit file (relocate [:box] :right 0) :c)]
    (t/is (nil? (ths/get-shape file' :new-group)))
    (t/is (= "#ff0000" (color file' :copy-box)))
    (t/is (= (thi/id :copy-right) (:id (parent-of file' :copy-box))))
    (t/is (follows-main? file' :main :copy))))

(t/deftest board-that-changes-places-with-its-parent-keeps-the-overrides-of-the-copy
  ;; Left holds the dot; Left goes into Right, and Right into a new board
  (let [file (-> (setup)
                 (edit (relocate [:left] :right 0) :c)
                 (edit (relocate [:left] :main 0) :c)
                 (edit (relocate [:right] :left 0) :c))]
    (t/is (= "#ff0000" (color file :copy-dot)))
    (t/is (= (thi/id :copy-left) (:id (parent-of file :copy-dot))))
    (t/is (= (thi/id :copy-left) (:id (parent-of file :copy-right))))
    (t/is (follows-main? file :main :copy))))

(t/deftest inverted-parents-reaching-the-copy-in-one-sync-keep-its-overrides
  (let [file    (edit (setup) (relocate [:left] :right 0) :c)
        apply-edit #(thf/apply-changes %1 (%2 %1) :validate? false)
        file    (-> file
                    (apply-edit (relocate [:left] :main 0))
                    (apply-edit (relocate [:right] :left 0)))
        file    (thf/apply-changes file (sync-component file :c))]
    (t/is (valid? file))
    (t/is (= "#ff0000" (color file :copy-dot)))
    (t/is (= (thi/id :copy-left) (:id (parent-of file :copy-right))))
    (t/is (follows-main? file :main :copy))))

(t/deftest layer-out-of-the-main-leaves-the-copy
  (let [file (edit (setup) #(cls/generate-relocate (page-changes %) uuid/zero 0 #{(thi/id :box)}) :c)]
    (t/is (nil? (ths/get-shape file :copy-box)))
    (t/is (= "Save" (letters file :copy-label)))
    (t/is (follows-main? file :main :copy))))

(t/deftest group-in-main-keeps-the-overrides-of-a-copy-with-its-own-size
  (let [file (-> (setup)
                 (tho/change-shape :copy-left #(gsh/transform-shape % (ctm/change-size % 160 80)))
                 (edit (group [:dot]) :c))]
    (t/is (= "#ff0000" (color file :copy-dot)))
    (t/is (== 160 (:width (ths/get-shape file :copy-left))))
    (t/is (= (structure file :main) (structure file :copy)))))

(t/deftest group-in-main-leaves-a-layer-the-copy-moved-in-its-place
  (let [file  (tho/change-shape (setup) :copy-box #(gsh/move % (gpt/point 7 5)))
        file' (edit file (group [:label :box]) :c)]
    (t/is (= (select-keys (ths/get-shape file :copy-box) [:x :y :width :height])
             (select-keys (ths/get-shape file' :copy-box) [:x :y :width :height])))
    (t/is (= (structure file' :main) (structure file' :copy)))))

(t/deftest move-in-main-lays-out-the-boards-the-layer-leaves-and-enters
  (let [file    (setup)
        changes (cll/generate-main-propagation ((relocate [:dot] :right 0) file) (:id file) {(:id file) file})
        frames  (into #{} (mapcat #(map :id (cfc/frames-changed (:data file) %)))
                      (filter #(and (= :mov-objects (:type %)) (= [(thi/id :copy-dot)] (:shapes %)))
                              (:redo-changes changes)))]
    (t/is (contains? frames (thi/id :copy-left)))
    (t/is (contains? frames (thi/id :copy-right)))))

(t/deftest group-in-main-reaches-a-copy-nested-in-another-component
  (let [file (-> (setup)
                 (tho/add-frame :card-main :name "Card")
                 (thc/instantiate-component :c :card-c :parent-label :card-main)
                 (label-by-name :card-c {"Label" :card-label "Box" :card-box})
                 (thc/make-component :card :card-main)
                 (thc/instantiate-component :card :card-copy)
                 (label-by-name :card-copy {"Main" :nested-c "Label" :nested-label "Box" :nested-box})
                 (tho/change-shape :card-label (type-letters "Card"))
                 (tho/change-shape :nested-label (type-letters "Nested"))
                 (tho/change-shape :nested-box red)
                 (edit (group [:label :box]) :c))]
    (t/is (= "Card" (letters file :card-label)))
    (t/is (= "Nested" (letters file :nested-label)))
    (t/is (= "#ff0000" (color file :nested-box)))
    (t/is (= (:id (parent-of file :card-label)) (:shape-ref (parent-of file :nested-label))))
    (t/is (follows-main? file :main :card-c))
    (t/is (follows-main? file :main :nested-c))))

(t/deftest group-in-main-keeps-the-swap-of-the-copy
  (let [file  (-> (thf/sample-file :file1)
                  (tho/add-simple-component :icon :icon-main :icon-child)
                  (tho/add-simple-component :star :star-main :star-child)
                  (tho/add-frame :main :name "Main")
                  (thc/instantiate-component :icon :main-icon :parent-label :main)
                  (ths/add-sample-shape :box {:type :rect :name "Box" :parent-label :main})
                  (thc/make-component :c :main)
                  (thc/instantiate-component :c :copy :children-labels [:copy-icon])
                  (tho/swap-component-in-shape :copy-icon :star {:new-shape-label :copy-star}))
        file' (edit file (group [:main-icon :box]) :c)
        star  (ths/get-shape file' :copy-star)]
    (t/is (= (thi/id :star) (:component-id star)))
    (t/is (ctk/swapped? star))
    (t/is (= (thi/id :main-icon) (:shape-ref star)))
    (t/is (= (thi/id :new-group) (:shape-ref (parent-of file' :copy-star))))
    (t/is (= (:shapes (ths/get-shape file :copy-star)) (:shapes star)))))

(t/deftest layer-out-of-a-layout-of-main-leaves-its-layout-item-values
  (let [file  (-> (setup)
                  (tho/change-shape :main #(assoc % :layout :flex :layout-flex-dir :row))
                  (tho/change-shape :box #(assoc % :layout-item-h-sizing :fix
                                                 :layout-item-margin {:m1 5 :m2 5 :m3 5 :m4 5}))
                  (tho/propagate-component-changes :c))
        file' (edit file (group [:box]) :c)]
    (t/is (some? (:layout-item-margin (ths/get-shape file :copy-box))))
    (t/is (nil? (:layout-item-margin (ths/get-shape file' :box))))
    (t/is (nil? (:layout-item-margin (ths/get-shape file' :copy-box))))
    (t/is (= "#ff0000" (color file' :copy-box)))))

(t/deftest layer-out-of-a-layout-of-main-keeps-the-layout-item-overrides-of-the-copy
  (let [file  (-> (thf/sample-file :file1)
                  (tho/add-frame :main {:name "Row" :layout :flex})
                  (tho/add-frame :box {:name "Box" :parent-label :main})
                  (ths/add-sample-shape :rect {:type :rect :parent-label :main :layout-item-v-sizing :fill})
                  (thc/make-component :row :main)
                  (thc/instantiate-component :row :copy :children-labels [:copy-box :copy-rect])
                  (tho/change-shape :copy-rect #(assoc % :layout-item-h-sizing :fill
                                                       :applied-tokens {:layout-item-max-w "size.max"}
                                                       :layout-item-max-w 200)))
        rect  (ths/get-shape file :copy-rect)
        file' (edit file (relocate [:rect] :box 0) :row)
        rect' (ths/get-shape file' :copy-rect)]
    (t/is (= (thi/id :copy-box) (:id (parent-of file' :copy-rect))))
    (t/is (= (:touched rect) (:touched rect')))
    (t/is (= :fill (:layout-item-h-sizing rect')))
    (t/is (= 200 (:layout-item-max-w rect')))
    (t/is (= {:layout-item-max-w "size.max"} (:applied-tokens rect')))
    (t/is (nil? (:layout-item-v-sizing rect')))))

(t/deftest board-in-a-grid-main-keeps-the-overrides-of-the-copy
  (let [file  (setup)
        file  (thf/apply-changes file (pcb/update-shapes (page-changes file) [(thi/id :main)]
                                                         (cls/layout-initializer :grid true true)
                                                         {:with-objects? true}))
        file  (tho/propagate-component-changes file :c)
        file' (edit file (wrap-in-board [:label :box]) :c)
        copy' (ths/get-shape file' :copy)]
    (t/is (= "Save" (letters file' :copy-label)))
    (t/is (= "#ff0000" (color file' :copy-box)))
    (t/is (= (structure file' :main) (structure file' :copy)))
    (t/is (= (set (:shapes copy'))
             (into #{} (mapcat :shapes) (vals (:layout-grid-cells copy')))))))
