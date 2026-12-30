;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.slots-test
  (:require
   [app.common.files.changes-builder :as pcb]
   [app.common.files.helpers :as cfh]
   [app.common.files.validate :as cfv]
   [app.common.geom.point :as gpt]
   [app.common.logic.duplicate :as cld]
   [app.common.logic.instances :as cli]
   [app.common.logic.libraries :as cll]
   [app.common.logic.shapes :as cls]
   [app.common.logic.swap :as clsw]
   [app.common.test-helpers.components :as thc]
   [app.common.test-helpers.compositions :as tho]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.test-helpers.variants :as thv]
   [app.common.types.component :as ctk]
   [app.common.types.container :as ctn]
   [app.common.uuid :as uuid]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

;; ---- Helpers

(defn- objects
  [file]
  (:objects (thf/current-page file)))

(defn- by-ref
  "The shape under `root` that copies `ref-id`."
  [file root ref-id]
  (let [objects (objects file)]
    (->> (cfh/get-children-ids objects (:id root))
         (map #(get objects %))
         (filter #(= ref-id (:shape-ref %)))
         (first))))

(defn- slot-of
  [file copy]
  (let [objects (objects file)]
    (->> (cfh/get-children-ids objects (:id copy))
         (map #(get objects %))
         (filter ctn/component-slot?)
         (first))))

(defn- content-of
  [file copy]
  (ctn/get-slot-content (objects file) (slot-of file copy)))

(defn- default-of
  [file copy]
  (get (objects file) (first (:shapes (slot-of file copy)))))

(defn- content-names
  [file copy]
  (let [objects (objects file)]
    (mapv #(:name (get objects %)) (:shapes (content-of file copy)))))

(defn- errors
  [file]
  (->> (cfv/validate-file file {(:id file) file})
       (mapv (juxt :code :hint))))

(defn- builder
  [file]
  (-> (pcb/empty-changes nil (thf/current-page-id file))
      (pcb/with-page (thf/current-page file))
      (pcb/with-objects (objects file))
      (pcb/with-library-data (:data file))))

(defn- move-into
  "Drop the shape `id` on the shape `target-id`, as dragging it does."
  [file id target-id]
  (let [shapes        [(get (objects file) id)]
        [parent-id _] (ctn/find-valid-parent-and-frame-ids target-id (objects file) shapes
                                                           false {(:id file) file})]
    (thf/apply-changes file (cls/generate-relocate (builder file) parent-id nil [id]))))

(defn- drop-on-slot
  [file label copy]
  (move-into file (thi/id label) (:id (slot-of file copy))))

(defn- setup-card
  "A Card with a title and a slot that has a placeholder, a Button, a copy of
  Card and, on the page, a copy of Button and a rect."
  []
  (-> (thf/sample-file :file1)
      (tho/add-simple-component :button :button-main :button-label)
      (tho/add-frame :card-main :name "Card")
      (tho/add-rect :title :name "Title" :parent-label :card-main)
      (tho/add-frame :slot :name "Slot" :parent-label :card-main :component-slot true
                     :layout :flex :layout-flex-dir :column
                     :layout-gap {:row-gap 8 :column-gap 8})
      (tho/add-rect :placeholder :name "Placeholder" :parent-label :slot)
      (thc/make-component :card :card-main)
      (thc/instantiate-component :card :copy)
      (thc/instantiate-component :button :button-copy)
      (tho/add-rect :loose :name "Loose")))

(defn- copy
  [file]
  (ths/get-shape file :copy))

(defn- setup-filled
  []
  (let [file (setup-card)
        file (drop-on-slot file :button-copy (copy file))]
    (drop-on-slot file :loose (copy file))))

(defn- setup-screen
  "The filled copy of Card inside the main of Screen, and a copy of Screen."
  []
  (let [file (-> (setup-filled) (tho/add-frame :screen-main :name "Screen"))]
    (-> (move-into file (thi/id :copy) (thi/id :screen-main))
        (thc/make-component :screen :screen-main)
        (thc/instantiate-component :screen :screen-copy))))

(defn- card-in
  [file label]
  (get (objects file) (first (:shapes (ths/get-shape file label)))))

(defn- detach
  [file label]
  (thf/apply-changes file
                     (cli/generate-detach-instance (builder file)
                                                   (ctn/make-container (thf/current-page file) :page)
                                                   {(:id file) file}
                                                   (thi/id label))))

;; ---- Tests

(t/deftest a-slot-takes-copies-and-plain-shapes
  (let [file (setup-filled)]
    (t/is (= [] (errors file)))
    (t/is (= 2 (count (content-names file (copy file)))))
    (t/is (:hidden (default-of file (copy file))))
    (t/is (:component-root (ths/get-shape file :button-copy)))
    (t/is (nil? (:hidden (ths/get-shape file :placeholder))))
    (t/is (= {:row-gap 8 :column-gap 8} (:layout-gap (content-of file (copy file)))))))

(t/deftest a-shape-is-not-dropped-in-other-boards-of-a-copy
  (let [file          (setup-card)
        [parent-id _] (ctn/find-valid-parent-and-frame-ids (thi/id :copy) (objects file)
                                                           [(ths/get-shape file :loose)]
                                                           false {(:id file) file})]
    (t/is (not= (thi/id :copy) parent-id))))

(t/deftest a-main-does-not-go-into-a-slot
  (let [file  (setup-card)
        slot  (slot-of file (copy file))
        [parent-id _] (ctn/find-valid-parent-and-frame-ids (:id slot) (objects file)
                                                           [(ths/get-shape file :button-main)]
                                                           false {(:id file) file})]
    (t/is (not= (:id slot) parent-id))))

(t/deftest filling-a-slot-undoes-in-one-step
  (let [file    (setup-card)
        slot    (slot-of file (copy file))
        changes (cls/generate-relocate (builder file) (:id slot) nil [(thi/id :button-copy)])
        file'   (thf/apply-changes file changes)
        file''  (thf/apply-undo-changes file' changes)]
    (t/is (some? (content-of file' (copy file'))))
    (t/is (= (objects file) (objects file'')))))

(t/deftest a-sync-keeps-what-the-copy-has-in-the-slot
  (let [file  (-> (setup-filled)
                  (ths/update-shape :title :opacity 0.5)
                  (ths/update-shape :placeholder :opacity 0.4)
                  (ths/update-shape :slot :layout-gap {:row-gap 20 :column-gap 20}))
        names (content-names file (copy file))
        file' (tho/propagate-component-changes file :card)]
    (t/is (= [] (errors file')))
    (t/is (= names (content-names file' (copy file'))))
    (t/is (= 0.5 (:opacity (by-ref file' (copy file') (thi/id :title)))))
    (t/is (:hidden (default-of file' (copy file'))))
    (t/is (= {:row-gap 20 :column-gap 20} (:layout-gap (content-of file' (copy file')))))))

(t/deftest a-reset-brings-back-the-slot-of-the-main
  (let [file  (setup-filled)
        file' (tho/reset-overrides file (copy file))]
    (t/is (= [] (errors file')))
    (t/is (nil? (content-of file' (copy file'))))
    (t/is (not (:hidden (default-of file' (copy file')))))))

(t/deftest deleting-the-content-shows-the-one-of-the-main
  (let [file        (setup-filled)
        [_ changes] (cls/generate-delete-shapes (builder file)
                                                #{(:id (content-of file (copy file)))} {})
        file'       (thf/apply-changes file changes)]
    (t/is (= [] (errors file')))
    (t/is (nil? (content-of file' (copy file'))))
    (t/is (nil? (ths/get-shape file' :button-copy)))
    (t/is (not (:hidden (default-of file' (copy file')))))
    (t/is (empty? (:touched (default-of file' (copy file')))))
    (t/is (= (objects file) (objects (thf/apply-undo-changes file' changes))))))

(t/deftest shapes-in-the-content-are-deleted-not-hidden
  (let [file        (setup-filled)
        [_ changes] (cls/generate-delete-shapes (builder file) #{(thi/id :loose)} {})
        file'       (thf/apply-changes file changes)]
    (t/is (nil? (ths/get-shape file' :loose)))
    (t/is (some? (ths/get-shape file' :button-copy)))
    (t/is (= [] (errors file')))))

(t/deftest a-shape-leaves-the-slot
  (let [file  (setup-filled)
        file' (thf/apply-changes file (cls/generate-relocate (builder file) uuid/zero nil
                                                             [(thi/id :button-copy)]))]
    (t/is (= [] (errors file')))
    (t/is (= uuid/zero (:parent-id (ths/get-shape file' :button-copy))))
    (t/is (= 1 (count (content-names file' (copy file')))))))

(t/deftest updating-the-main-keeps-the-content-in-the-copy
  (let [file    (-> (setup-filled))
        title   (by-ref file (copy file) (thi/id :title))
        file    (-> file
                    (ths/update-shape-by-id (:id title) :opacity 0.3)
                    (ths/update-shape-by-id (:id title) :touched #{:layer-effects-group}))
        changes (cll/generate-sync-shape-inverse (builder file) {(:id file) file}
                                                 (ctn/make-container (thf/current-page file) :page)
                                                 (thi/id :copy))
        file'   (thf/apply-changes file changes)]
    (t/is (= [] (errors file')))
    (t/is (= 0.3 (:opacity (ths/get-shape file' :title))))
    (t/is (= 1 (count (:shapes (ths/get-shape file' :slot)))))
    (t/is (nil? (:hidden (ths/get-shape file' :placeholder))))
    (t/is (= 2 (count (content-names file' (copy file')))))))

(t/deftest a-duplicated-copy-has-the-same-content
  (let [file  (setup-filled)
        ids   (set (keys (objects file)))
        file' (tho/duplicate-shape file :copy)
        copy' (->> (vals (objects file'))
                   (remove #(contains? ids (:id %)))
                   (filter #(= (:component-id (copy file)) (:component-id %)))
                   (first))]
    (t/is (= [] (errors file')))
    (t/is (= 2 (count (content-names file' copy'))))))

(t/deftest a-detached-copy-keeps-the-content-as-plain-shapes
  (let [file  (setup-filled)
        id    (:id (content-of file (copy file)))
        file' (detach file :copy)]
    (t/is (= [] (errors file')))
    (t/is (nil? (:slot-content (get (objects file') id))))
    (t/is (ctk/instance-root? (ths/get-shape file' :button-copy)))
    (t/is (= [] (errors (thc/make-component file' :again :copy))))))

(t/deftest the-content-is-part-of-the-component-that-holds-the-copy
  (let [file    (setup-screen)
        card    (card-in file :screen-copy)
        slot    (slot-of file card)
        content (by-ref file card (:id (content-of file (card-in file :screen-main))))]
    (t/is (= [] (errors file)))
    (t/is (= (:id slot) (:parent-id content)))
    (t/is (= 2 (count (:shapes content))))
    (t/testing "a change of it reaches the copies"
      (let [file' (-> (ths/update-shape file :loose :opacity 0.2)
                      (tho/propagate-component-changes :screen))]
        (t/is (= [] (errors file')))
        (t/is (= 0.2 (:opacity (by-ref file' card (thi/id :loose)))))))
    (t/testing "a shape added to it reaches the copies"
      (let [file' (tho/add-rect file :more :name "More")
            file' (-> (move-into file' (thi/id :more) (:id (content-of file' (card-in file' :screen-main))))
                      (tho/propagate-component-changes :screen))]
        (t/is (= [] (errors file')))
        (t/is (some? (by-ref file' card (thi/id :more))))))
    (t/testing "content that goes from it goes from the copies"
      (let [[_ changes] (cls/generate-delete-shapes (builder file)
                                                    #{(:id (content-of file (card-in file :screen-main)))} {})
            file'       (-> (thf/apply-changes file changes)
                            (tho/propagate-component-changes :screen))]
        (t/is (= [] (errors file')))
        (t/is (nil? (get (objects file') (:id content))))))))

(t/deftest a-copy-overrides-the-content-that-its-main-has
  (let [file  (-> (setup-screen) (tho/add-rect :mine :name "Mine"))
        card  (card-in file :screen-copy)
        inner (by-ref file card (:id (content-of file (card-in file :screen-main))))
        file' (drop-on-slot file :mine card)]
    (t/is (= [] (errors file')))
    (t/is (= [(:name (ths/get-shape file' :mine))] (content-names file' card)))
    (t/is (:hidden (get (objects file') (:id inner))))
    (let [file'' (-> (ths/update-shape file' :loose :opacity 0.2)
                     (tho/propagate-component-changes :screen))]
      (t/is (= [] (errors file'')))
      (t/is (= 1 (count (content-names file'' card))))
      (t/is (:hidden (get (objects file'') (:id inner)))))))

(t/deftest detaching-the-outer-copy-leaves-the-content-to-the-inner-one
  (let [file  (setup-screen)
        card  (card-in file :screen-copy)
        file' (detach file :screen-copy)]
    (t/is (= [] (errors file')))
    (t/is (= 2 (count (content-names file' card))))
    (let [file'' (-> (ths/update-shape file' :title :opacity 0.5)
                     (tho/propagate-component-changes :card))]
      (t/is (= [] (errors file'')))
      (t/is (= 2 (count (content-names file'' card)))))))

(t/deftest duplicating-the-inner-copy-takes-the-content
  (let [file  (setup-screen)
        card  (card-in file :screen-copy)
        ids   (set (keys (objects file)))
        page  (thf/current-page file)
        file' (thf/apply-changes
               file
               (-> (pcb/empty-changes nil)
                   (cld/generate-duplicate-changes (:objects page) page #{(:id card)} (gpt/point 0 0)
                                                   {(:id file) file} (:data file) (:id file)
                                                   {:alt-duplication? true})
                   (cld/generate-duplicate-changes-update-indices (:objects page) #{(:id card)})))
        card' (->> (vals (objects file'))
                   (remove #(contains? ids (:id %)))
                   (filter #(and (ctk/instance-head? %) (= (:component-id card) (:component-id %))))
                   (first))]
    (t/is (= [] (errors file')))
    (t/is (= 2 (count (content-names file' card'))))))

(t/deftest a-swap-takes-the-content-to-the-slot-with-the-same-path
  (let [file  (-> (setup-filled)
                  (tho/add-frame :panel-main :name "Panel")
                  (tho/add-frame :panel-slot :name "Slot" :parent-label :panel-main :component-slot true)
                  (tho/add-rect :panel-placeholder :parent-label :panel-slot)
                  (thc/make-component :panel :panel-main))
        file' (tho/swap-component-in-shape file :copy :panel :new-shape-label :panel-copy)
        copy' (ths/get-shape file' :panel-copy)]
    (t/is (= [] (errors file')))
    (t/is (= 2 (count (content-names file' copy'))))
    (t/is (:hidden (default-of file' copy')))
    (t/is (some? (ths/get-shape file' :button-copy)))))

(t/deftest a-swap-for-a-component-with-no-slot-deletes-the-content
  (let [file  (setup-filled)
        file' (tho/swap-component-in-shape file :copy :button :new-shape-label :other)]
    (t/is (= [] (errors file')))
    (t/is (nil? (ths/get-shape file' :loose)))))

(t/deftest a-switch-of-variant-keeps-the-content
  (let [file  (-> (setup-card)
                  (thv/add-variant :set :small :small-main :large :large-main))
        file  (-> file
                  (tho/add-frame :small-slot :name "Slot" :parent-label :small-main :component-slot true)
                  (tho/add-rect :small-default :name "Default" :parent-label :small-slot)
                  (tho/add-frame :large-slot :name "Slot" :parent-label :large-main :component-slot true)
                  (tho/add-rect :large-default :name "Default" :parent-label :large-slot)
                  (thc/instantiate-component :small :small-copy))
        file  (drop-on-slot file :button-copy (ths/get-shape file :small-copy))
        file' (tho/swap-component-in-shape file :small-copy :large
                                           :new-shape-label :large-copy :keep-touched? true)
        copy' (ths/get-shape file' :large-copy)]
    (t/is (= [] (errors file')))
    (t/is (= 1 (count (content-names file' copy'))))
    (t/is (:hidden (default-of file' copy')))))

(t/deftest a-component-made-around-a-filled-copy-is-valid
  (let [file (-> (setup-filled) (tho/add-frame :outer))
        file (move-into file (thi/id :copy) (thi/id :outer))
        file (-> file (thc/make-component :outer-comp :outer)
                 (thc/instantiate-component :outer-comp :outer-copy))]
    (t/is (= [] (errors file)))
    (t/is (ctk/instance-root? (ths/get-shape file :button-copy)))))

(t/deftest undoing-a-swap-brings-back-the-copy-and-its-content
  (let [file    (-> (setup-filled)
                    (tho/add-frame :panel-main :name "Panel")
                    (tho/add-frame :panel-slot :name "Slot" :parent-label :panel-main :component-slot true)
                    (thc/make-component :panel :panel-main))
        page    (thf/current-page file)
        [_ _ changes]
        (clsw/generate-component-swap (builder file) (:objects page) (copy file) (:data file) page
                                      {(:id file) file} (:id (thc/get-component file :panel))
                                      0 nil {} false)
        file'   (thf/apply-changes file changes)
        file''  (thf/apply-undo-changes file' changes)
        tree    (fn [file]
                  (into {} (map (fn [[id shape]] [id (select-keys shape [:parent-id :frame-id :shapes :hidden :shape-ref :component-root :touched])]))
                        (dissoc (objects file) uuid/zero)))]
    (t/is (= [] (errors file')))
    (t/is (= [] (errors file'')))
    (t/is (= (tree file) (tree file'')))))

(t/deftest a-copy-of-a-library-component-has-its-slot
  (let [library (setup-card)
        file    (-> (thf/sample-file :file2)
                    (thc/instantiate-component :card :far-copy :library library)
                    (tho/add-rect :far-rect :name "Far"))
        libs    {(:id file) file (:id library) library}
        check   #(mapv :code (cfv/validate-file % (assoc libs (:id %) %)))
        slot    (slot-of file (ths/get-shape file :far-copy))
        file    (thf/apply-changes file (cls/generate-relocate (builder file) (:id slot) nil [(thi/id :far-rect)])
                                   :validate? false)
        library (ths/update-shape library :title :opacity 0.5)
        libs    {(:id file) file (:id library) library}
        file'   (thf/apply-changes file
                                   (cll/generate-sync-file-changes (pcb/empty-changes) nil :components (:id file) nil
                                                                   (:id library) libs (:id file))
                                   :validate? false)
        copy'   (ths/get-shape file' :far-copy)]
    (t/is (= [] (check file)))
    (t/is (= [] (check file')))
    (t/is (= 0.5 (:opacity (by-ref file' copy' (thi/id :title)))))
    (t/is (= ["Far"] (content-names file' copy')))))
