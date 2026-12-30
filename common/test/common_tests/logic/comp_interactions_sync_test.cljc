;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.comp-interactions-sync-test
  (:require
   [app.common.data :as d]
   [app.common.files.changes-builder :as pcb]
   [app.common.files.validate :as cfv]
   [app.common.geom.point :as gpt]
   [app.common.logic.duplicate :as cld]
   [app.common.logic.instances :as cli]
   [app.common.logic.libraries :as cll]
   [app.common.logic.shapes :as cls]
   [app.common.logic.variants :as clv]
   [app.common.test-helpers.components :as thc]
   [app.common.test-helpers.compositions :as tho]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.test-helpers.variants :as thv]
   [app.common.types.container :as ctn]
   [app.common.types.shape.interactions :as ctsi]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

;; ---- Helpers

(defn- shape-of [file label] (ths/get-shape file label))

(defn- check
  "Applies `changes`. Checks that the file is valid and the undo restores it."
  [file changes]
  (let [file'  (thf/apply-changes file changes)
        file'' (thf/apply-undo-changes file' changes)]
    (t/is (nil? (cfv/validate-file file' {(:id file) file'})))
    (t/is (= (get-in file [:data :pages-index]) (get-in file'' [:data :pages-index])))
    file'))

(defn- page-changes
  [file]
  (let [page (thf/current-page file)]
    (-> (pcb/empty-changes nil (:id page))
        (pcb/with-page page)
        (pcb/with-objects (:objects page))
        (pcb/with-library-data (:data file)))))

(defn- navigate-to
  "Gives the shape `label` one interaction that opens the board `dest`."
  [dest]
  #(assoc % :interactions [(-> ctsi/default-interaction
                               (ctsi/set-destination (thi/id dest))
                               (assoc :position-relative-to (:id %)))]))

(defn- edit
  "Changes the shape `label` as an edit of the workspace, with the sync of
   the copies of its main."
  [file label f]
  (check file (-> (page-changes file)
                  (pcb/update-shapes [(thi/id label)] f)
                  (cll/generate-main-propagation (:id file) {(:id file) file}))))

(defn- sync-component
  [file component-label]
  (check file (cll/generate-sync-file-changes (pcb/empty-changes) nil :components (:id file) (thi/id component-label)
                                              (:id file) {(:id file) file} (:id file))))

(defn- update-main
  "Updates the main from the copy `label`, with the sync of its other copies."
  [file label]
  (check file (-> (page-changes file)
                  (cll/generate-sync-shape-inverse {(:id file) file} (ctn/make-container (thf/current-page file) :page)
                                                   (thi/id label))
                  (update :redo-changes (partial mapv #(dissoc % :local-change?)))
                  (update :undo-changes (partial map #(dissoc % :local-change?)))
                  (cll/generate-main-propagation (:id file) {(:id file) file}))))

(defn- targets
  "Where the interactions of a shape lead."
  [file label]
  (mapv :destination (:interactions (shape-of file label))))

(defn- groups [file label] (or (:touched (shape-of file label)) #{}))

(defn- overrides
  [file label]
  (mapv (juxt :shape-id :group)
        (ctn/get-copy-overrides (:objects (thf/current-page file)) (thi/id label))))

(defn- swap
  "Swaps or, with `keep-touched?`, switches the copy `label`."
  [file label component-label keep-touched?]
  (let [page          (thf/current-page file)
        [_ changes _] (clv/generate-component-swap-in-place (pcb/empty-changes nil (:id page)) page
                                                            {(:id file) file} (:data file) (shape-of file label)
                                                            (thi/id component-label) keep-touched?)]
    (check file (cll/generate-main-propagation changes (:id file) {(:id file) file}))))

(defn- setup
  "A Card with a link, a popup and a copy of Button; its copy; and two boards
   out of them."
  []
  (-> (thf/sample-file :file1)
      (ths/add-sample-shape :home {:type :frame :name "Home"})
      (ths/add-sample-shape :other {:type :frame :name "Other"})
      (tho/add-simple-component :button :button-main :button-child)
      (tho/add-simple-component :link :link-main :link-child)
      (tho/add-frame :main :name "Card")
      (ths/add-sample-shape :trigger {:type :rect :name "Trigger" :parent-label :main})
      (ths/add-sample-shape :popup {:type :frame :name "Popup" :parent-label :main})
      (thc/instantiate-component :button :nested :parent-label :main)
      (thc/make-component :card :main)
      (thc/instantiate-component :card :copy :children-labels [:copy-trigger :copy-popup :copy-nested])))

(defn- setup-variants
  "Two variants, each with a trigger and a popup, and a copy of the first."
  []
  (-> (thf/sample-file :file1)
      (ths/add-sample-shape :home {:type :frame :name "Home"})
      (ths/add-sample-shape :other {:type :frame :name "Other"})
      (thv/add-variant :variants :card-a :root-a :card-b :root-b)
      (ths/add-sample-shape :trigger-a {:type :rect :name "Trigger" :parent-label :root-a})
      (ths/add-sample-shape :popup-a {:type :frame :name "Popup" :parent-label :root-a})
      (ths/add-sample-shape :trigger-b {:type :rect :name "Trigger" :parent-label :root-b})
      (ths/add-sample-shape :popup-b {:type :frame :name "Popup" :parent-label :root-b})
      (thc/instantiate-component :card-a :copy :children-labels [:copy-trigger :copy-popup])))

(defn- label-as
  "Labels the child of `parent-label` with the given name."
  [file label parent-label child-name]
  (let [objects (:objects (thf/current-page file))]
    (thi/set-id! label (d/seek #(= child-name (:name (get objects %))) (:shapes (shape-of file parent-label))))
    file))

(defn- label-children
  "Labels the trigger and the popup a switched copy has now."
  [file]
  (-> file
      (label-as :new-trigger :copy "Trigger")
      (label-as :new-popup :copy "Popup")))

;; ---- Inheritance

(t/deftest a-new-copy-has-the-interactions-of-its-main
  (let [file (-> (setup)
                 (tho/change-shape :main (navigate-to :home))
                 (tho/change-shape :trigger (navigate-to :popup))
                 (thc/instantiate-component :card :copy-2 :children-labels [:trigger-2 :popup-2]))]
    (t/is (= [(thi/id :home)] (targets file :copy-2)))
    (t/is (= [(thi/id :popup-2)] (targets file :trigger-2)))
    (t/is (= (thi/id :trigger-2) (:position-relative-to (first (:interactions (shape-of file :trigger-2))))))
    (t/is (= [] (overrides file :copy-2)))))

(t/deftest a-new-copy-of-a-main-whose-interactions-were-removed-has-none
  (let [file    (-> (setup)
                    (edit :main (navigate-to :home))
                    (edit :trigger (navigate-to :popup))
                    (edit :main #(update % :interactions ctsi/remove-interaction 0))
                    (edit :trigger #(update % :interactions ctsi/remove-interaction 0)))
        page    (thf/current-page file)
        [shape changes]
        (cli/generate-instantiate-component (-> (pcb/empty-changes nil (:id page))
                                                (pcb/with-page page)
                                                (pcb/with-objects (:objects page))
                                                (pcb/with-library-data (:data file)))
                                            (:objects page) (:id file) (thi/id :card) (gpt/point 500 500)
                                            page {(:id file) file})
        objects (:objects (thf/current-page (check file changes)))]
    (t/is (= [] (:interactions (shape-of file :main))))
    (t/is (every? #(not (contains? (get objects %) :interactions))
                  (cons (:id shape) (:shapes (get objects (:id shape))))))))

(t/deftest an-interaction-added-to-the-main-reaches-its-copies
  (let [file (-> (setup)
                 (edit :trigger (navigate-to :popup))
                 (edit :main (navigate-to :home)))]
    (t/is (= [(thi/id :copy-popup)] (targets file :copy-trigger)))
    (t/is (= [(thi/id :home)] (targets file :copy)))
    (t/is (= [] (overrides file :copy)))))

(t/deftest an-interaction-changed-or-removed-in-the-main-reaches-its-copies
  (let [file    (edit (setup) :trigger (navigate-to :home))
        changed (edit file :trigger (navigate-to :other))
        removed (edit changed :trigger #(dissoc % :interactions))]
    (t/is (= [(thi/id :other)] (targets changed :copy-trigger)))
    (t/is (= [] (targets removed :copy-trigger)))))

(t/deftest the-interactions-go-through-nested-copies
  (let [file  (edit (setup) :button-child (navigate-to :button-main))
        child #(thi/set-id! %2 (first (:shapes (shape-of file %1))))]
    (child :nested :nested-child)
    (child :copy-nested :copy-nested-child)
    (t/is (= [(thi/id :nested)] (targets file :nested-child)))
    (t/is (= [(thi/id :copy-nested)] (targets file :copy-nested-child)))))

(t/deftest a-layer-added-to-the-main-brings-its-interactions
  (let [file (-> (setup)
                 (ths/add-sample-shape :late {:type :rect :name "Late" :parent-label :main})
                 (tho/change-shape :late (navigate-to :popup))
                 (sync-component :card))
        late (->> (vals (:objects (thf/current-page file)))
                  (filter #(= (thi/id :late) (:shape-ref %)))
                  (first))]
    (t/is (= [(thi/id :copy-popup)] (mapv :destination (:interactions late))))))

;; ---- Overrides

(t/deftest a-copy-overrides-its-interactions-and-resets-them
  (let [file  (-> (setup)
                  (edit :trigger (navigate-to :popup))
                  (tho/change-shape :copy-trigger (navigate-to :other)))
        file' (edit file :trigger (navigate-to :home))
        reset (cll/generate-reset-override (pcb/empty-changes) file' {(:id file) file'}
                                           (ctn/make-container (thf/current-page file') :page)
                                           (thi/id :copy-trigger) :interactions-group)
        after (check file' reset)]
    (t/is (= #{:interactions-group} (groups file :copy-trigger)))
    (t/is (= [(thi/id :other)] (targets file' :copy-trigger)))
    (t/is (= [[(thi/id :copy-trigger) :interactions-group]] (overrides file' :copy)))
    (t/is (= [(thi/id :home)] (targets after :copy-trigger)))
    (t/is (= [] (overrides after :copy)))
    (t/is (= [(thi/id :other)] (targets (edit after :trigger (navigate-to :other)) :copy-trigger)))))

(t/deftest a-copy-without-the-interactions-of-its-main-stays-so
  (let [file (-> (setup)
                 (edit :trigger (navigate-to :home))
                 (tho/change-shape :copy-trigger #(dissoc % :interactions))
                 (edit :trigger (navigate-to :other)))]
    (t/is (= [] (targets file :copy-trigger)))
    (t/is (= [[(thi/id :copy-trigger) :interactions-group]] (overrides file :copy)))))

(t/deftest the-reset-of-a-copy-brings-its-interactions-back
  (let [file (-> (setup)
                 (edit :trigger (navigate-to :popup))
                 (tho/change-shape :copy-trigger (navigate-to :other)))
        file (check file (cll/generate-reset-component (pcb/empty-changes) file {(:id file) file}
                                                       (ctn/make-container (thf/current-page file) :page)
                                                       (thi/id :copy)))]
    (t/is (= [(thi/id :copy-popup)] (targets file :copy-trigger)))
    (t/is (= [] (overrides file :copy)))))

(t/deftest an-update-of-the-main-takes-the-interactions-of-the-copy
  (let [file (-> (setup)
                 (tho/change-shape :copy-trigger (navigate-to :copy-popup))
                 (update-main :copy))]
    (t/is (= [(thi/id :popup)] (targets file :trigger)))
    (t/is (= [(thi/id :copy-popup)] (targets file :copy-trigger)))
    (t/is (= [] (overrides file :copy)))
    (t/is (= [(thi/id :home)] (targets (edit file :trigger (navigate-to :home)) :copy-trigger)))))

(t/deftest an-update-of-the-main-leaves-the-interactions-the-copy-inherits
  (let [file (-> (setup)
                 (edit :trigger (navigate-to :popup))
                 (tho/change-shape :copy-trigger #(assoc % :opacity 0.5))
                 (update-main :copy))]
    (t/is (= [(thi/id :popup)] (targets file :trigger)))
    (t/is (empty? (:interactions-group (groups file :trigger))))))

(t/deftest an-update-of-the-main-takes-a-swapped-child-with-its-interactions
  (let [file (-> (setup)
                 (edit :link-main (navigate-to :home))
                 (swap :copy-nested :link false)
                 (tho/change-shape :copy-nested (navigate-to :copy-popup))
                 (tho/change-shape :copy-popup (navigate-to :copy-nested))
                 (update-main :copy))
        file (label-as file :main-nested :main (:name (shape-of file :copy-nested)))]
    (t/is (= [(thi/id :popup)] (targets file :main-nested)))
    (t/is (= [(thi/id :main-nested)] (targets file :popup)))
    (t/is (= [(thi/id :copy-popup)] (targets file :copy-nested)))
    (t/is (= [(thi/id :copy-nested)] (targets file :copy-popup)))
    (t/is (= [] (overrides file :copy)))))

(t/deftest the-reset-of-a-nested-copy-brings-the-interactions-the-outer-main-gives-it
  (let [file (-> (setup)
                 (edit :nested (navigate-to :popup))
                 (tho/change-shape :copy-nested (navigate-to :other)))
        file (check file (cll/generate-reset-component (pcb/empty-changes) file {(:id file) file}
                                                       (ctn/make-container (thf/current-page file) :page)
                                                       (thi/id :copy-nested)))]
    (t/is (= [(thi/id :copy-popup)] (targets file :copy-nested)))
    (t/is (= [] (overrides file :copy)))))

(t/deftest a-copy-of-a-library-component-leads-to-its-own-layers
  (let [library (edit (setup) :trigger (navigate-to :popup))
        file    (-> (thf/sample-file :consumer)
                    (thc/instantiate-component :card :far-copy :library library
                                               :children-labels [:far-trigger :far-popup]))]
    (t/is (= [(thi/id :far-popup)] (targets file :far-trigger)))
    (let [library' (edit library :trigger #(-> ((navigate-to :popup) %) (assoc-in [:interactions 0 :event-type] :mouse-press)))
          file'    (check file (cll/generate-sync-file-changes (pcb/empty-changes) nil :components (:id file) (thi/id :card)
                                                               (:id library') {(:id library') library' (:id file) file}
                                                               (:id file)))]
      (t/is (= [(thi/id :far-popup)] (targets file' :far-trigger)))
      (t/is (= [:mouse-press] (map :event-type (:interactions (shape-of file' :far-trigger))))))))

;; ---- Files from before interactions synced

(t/deftest the-interactions-of-an-older-copy-stay
  ;; the helper writes them as those versions did, with no mark at all
  (let [file  (-> (setup)
                  (ths/add-interaction :copy-trigger :other))
        file' (edit file :trigger (navigate-to :home))]
    (t/is (= [(thi/id :other)] (targets file' :copy-trigger)))
    (t/is (= [[(thi/id :copy-trigger) :interactions-group]] (overrides file' :copy)))
    (let [reset (cll/generate-reset-override (pcb/empty-changes) file' {(:id file) file'}
                                             (ctn/make-container (thf/current-page file') :page)
                                             (thi/id :copy-trigger) :interactions-group)]
      (t/is (= [(thi/id :home)] (targets (check file' reset) :copy-trigger))))))

(t/deftest an-older-copy-with-the-interactions-of-its-main-inherits-them
  ;; those versions cloned them as they were, also where they led
  (let [file (-> (setup)
                 (ths/add-interaction :trigger :popup)
                 (as-> file (tho/change-shape file :copy-trigger
                                              #(assoc % :interactions (:interactions (shape-of file :trigger)))))
                 (tho/change-shape :copy-trigger #(dissoc % :touched))
                 (sync-component :card))]
    (t/is (= [(thi/id :copy-popup)] (targets file :copy-trigger)))
    (t/is (= [(thi/id :home)] (targets (edit file :trigger (navigate-to :home)) :copy-trigger)))))

(t/deftest an-older-copy-of-a-main-that-holds-a-copy-inherits-them-too
  ;; each level cloned the interactions of the first main
  (let [file (-> (setup)
                 (label-as :nested-child :nested "Rect1")
                 (label-as :copy-nested-child :copy-nested "Rect1")
                 (ths/add-interaction :button-child :button-main)
                 (ths/add-interaction :nested-child :button-main)
                 (ths/add-interaction :copy-nested-child :button-main)
                 (sync-component :button)
                 (sync-component :card))]
    (t/is (= [(thi/id :nested)] (targets file :nested-child)))
    (t/is (= [(thi/id :copy-nested)] (targets file :copy-nested-child)))
    (t/is (= [] (overrides file :copy)))))

(t/deftest a-switch-keeps-the-interactions-of-an-older-copy
  (let [file (-> (setup-variants)
                 (ths/add-interaction :copy-trigger :other)
                 (swap :copy :card-b true)
                 (label-children))]
    (t/is (= [(thi/id :other)] (targets file :new-trigger)))))

;; ---- Swap, switch and the rest

(t/deftest a-switch-takes-the-interactions-of-the-new-variant
  (let [file (-> (setup-variants)
                 (edit :trigger-a (navigate-to :home))
                 (edit :trigger-b (navigate-to :popup-b))
                 (swap :copy :card-b true)
                 (label-children))]
    (t/is (= [(thi/id :new-popup)] (targets file :new-trigger)))
    (t/is (= [] (overrides file :copy)))))

(t/deftest a-switch-to-a-variant-whose-interactions-were-removed-leaves-none
  (let [file (-> (setup-variants)
                 (edit :trigger-a (navigate-to :home))
                 (edit :trigger-b (navigate-to :home))
                 (edit :trigger-b #(update % :interactions ctsi/remove-interaction 0))
                 (swap :copy :card-b true)
                 (label-children))]
    (t/is (= [] (:interactions (shape-of file :trigger-b))))
    (t/is (empty? (targets file :new-trigger)))
    (t/is (= [] (overrides file :copy)))))

(t/deftest a-switch-keeps-the-interactions-the-copy-overrides
  (let [file (-> (setup-variants)
                 (edit :trigger-b (navigate-to :home))
                 (tho/change-shape :copy-trigger (navigate-to :copy-popup))
                 (tho/change-shape :copy (navigate-to :other))
                 (swap :copy :card-b true)
                 (label-children))]
    (t/is (= [(thi/id :new-popup)] (targets file :new-trigger)))
    (t/is (= [(thi/id :other)] (targets file :copy)))
    (t/is (= #{[(thi/id :new-trigger) :interactions-group] [(thi/id :copy) :interactions-group]}
             (set (overrides file :copy))))))

(t/deftest a-switch-inside-a-main-keeps-the-interactions-its-copies-override
  (let [file (-> (setup-variants)
                 (tho/add-frame :page-main :name "Page")
                 (thc/instantiate-component :card-a :inner :parent-label :page-main
                                            :children-labels [:inner-trigger :inner-popup])
                 (thc/make-component :page :page-main)
                 (tho/change-shape :inner-trigger (navigate-to :inner-popup))
                 (thc/instantiate-component :page :page-copy :children-labels [:copy-inner])
                 (label-as :copy-inner-trigger :copy-inner "Trigger"))
        file' (swap file :inner :card-b true)]
    (t/is (= [(thi/id :inner-popup)] (targets file' :inner-trigger)))
    (t/is (= #{:interactions-group} (groups file' :inner-trigger)))
    (t/is (= 1 (count (targets file' :copy-inner-trigger))))
    (t/is (= [] (overrides file' :page-copy)))))

(t/deftest a-switch-keeps-the-interactions-of-a-swapped-child
  (let [file (-> (thf/sample-file :file1)
                 (tho/add-simple-component :button :button-main :button-child)
                 (tho/add-simple-component :link :link-main :link-child)
                 (thv/add-variant :variants :card-a :root-a :card-b :root-b)
                 (ths/add-sample-shape :popup-a {:type :frame :name "Popup" :parent-label :root-a})
                 (thc/instantiate-component :button :nested-a :parent-label :root-a)
                 (ths/add-sample-shape :popup-b {:type :frame :name "Popup" :parent-label :root-b})
                 (thc/instantiate-component :button :nested-b :parent-label :root-b)
                 (thc/instantiate-component :card-a :copy :children-labels [:copy-popup :copy-nested])
                 (swap :copy-nested :link false)
                 (tho/change-shape :copy-nested (navigate-to :copy-popup))
                 (swap :copy :card-b true)
                 (label-as :new-popup :copy "Popup"))]
    (t/is (= (thi/id :link) (:component-id (shape-of file :copy-nested))))
    (t/is (= [(thi/id :new-popup)] (targets file :copy-nested)))))

(t/deftest a-swap-keeps-only-the-interactions-the-copy-overrides
  (let [file (-> (setup)
                 (edit :button-main (navigate-to :home))
                 (edit :link-main (navigate-to :other)))]
    (t/is (= [(thi/id :other)] (targets (swap file :copy-nested :link false) :copy-nested)))
    (t/is (= [(thi/id :popup)]
             (-> (tho/change-shape file :copy-nested (navigate-to :popup))
                 (swap :copy-nested :link false)
                 (targets :copy-nested))))))

(t/deftest a-swapped-copy-follows-the-interactions-the-outer-main-gives-its-place
  (let [file    (-> (setup)
                    (edit :nested (navigate-to :home))
                    (edit :link-main (navigate-to :other))
                    (swap :copy-nested :link false))
        changed (edit file :nested (navigate-to :popup))
        back    (swap changed :copy-nested :button false)
        ;; the outer main takes the ones of the component again
        reset   (check changed (-> (page-changes changed)
                                   (cll/generate-reset-override changed {(:id changed) changed}
                                                                (ctn/make-container (thf/current-page changed) :page)
                                                                (thi/id :nested) :interactions-group)
                                   (cll/generate-main-propagation (:id changed) {(:id changed) changed})))]
    (t/is (= [(thi/id :home)] (targets file :copy-nested)))
    (t/is (= [[(thi/id :copy-nested) :swap-group]] (overrides file :copy)))
    (t/is (= [(thi/id :home)] (targets (sync-component file :link) :copy-nested)))
    (t/is (= [(thi/id :copy-popup)] (targets changed :copy-nested)))
    (t/is (= [(thi/id :copy-popup)] (targets back :copy-nested)))
    (t/is (= [] (targets reset :nested)))
    (t/is (= [(thi/id :other)] (targets reset :copy-nested)))
    (t/is (= [] (overrides back :copy)))))

(t/deftest a-swapped-copy-that-leaves-its-place-keeps-its-interactions
  (let [file      (-> (setup)
                      (edit :nested (navigate-to :home))
                      (swap :copy-nested :link false))
        detached  (check file (-> (page-changes file)
                                  (cli/generate-detach-component (thi/id :copy) (:data file)
                                                                 (:id (thf/current-page file)) {(:id file) file})))
        updated   (update-main file :copy)
        updated   (label-as updated :main-nested :main (:name (shape-of updated :copy-nested)))]
    (t/is (= [(thi/id :home)] (targets (sync-component detached :link) :copy-nested)))
    (t/is (= [(thi/id :home)] (targets updated :main-nested)))
    (t/is (= [(thi/id :home)] (targets (sync-component updated :link) :main-nested)))
    (t/is (= [] (overrides updated :copy)))))

(t/deftest a-detached-copy-leaves-its-nested-copies-with-their-interactions
  (let [file      (edit (setup) :nested (navigate-to :home))
        container (ctn/make-container (thf/current-page file) :page)
        file      (check file (-> (page-changes file)
                                  (cli/generate-detach-component (thi/id :copy) (:data file)
                                                                 (:id container) {(:id file) file})))
        file      (sync-component file :button)]
    (t/is (= [(thi/id :home)] (targets file :copy-nested)))
    (t/is (contains? (groups file :copy-nested) :interactions-group))))

(t/deftest a-deleted-destination-is-no-override-of-the-copies
  (let [file        (edit (setup) :trigger (navigate-to :home))
        page        (thf/current-page file)
        [_ changes] (cls/generate-delete-shapes (page-changes file) file page (:objects page) #{(thi/id :home)} {})
        file        (check file (cll/generate-main-propagation changes (:id file) {(:id file) file}))]
    (t/is (= [] (targets file :trigger)))
    (t/is (= [] (targets file :copy-trigger)))
    (t/is (= [] (overrides file :copy)))))

(t/deftest a-duplicated-component-leads-to-its-own-layers
  (let [file        (edit (setup) :trigger (navigate-to :popup))
        [_ changes] (cld/generate-duplicate-component (page-changes file) file (thi/id :card) (thi/new-id! :card-2))
        file        (thf/apply-changes file changes)
        objects     (:objects (thf/current-page file))
        main-2      (some #(when (= (thi/id :card-2) (:component-id %)) %) (vals objects))
        by-name     (into {} (map (juxt :name identity)) (map objects (:shapes main-2)))]
    (t/is (= [(:id (get by-name "Popup"))]
             (mapv :destination (:interactions (get by-name "Trigger")))))))
