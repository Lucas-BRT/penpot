;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.variant-interactions-test
  "The interactions that change a copy to other variant."
  (:require
   [app.common.files.changes-builder :as pcb]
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
   [app.common.types.shape.interactions :as ctsi]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

(defn- change-to
  [label & {:keys [event-type] :or {event-type :click}}]
  {:event-type event-type
   :action-type :change-to-variant
   :destination (thi/id label)})

(defn- setup
  "A set with the variants Off, whose layer changes to On on click, and On,
  that changes itself to Off. The main of Card holds a copy of Off."
  []
  (-> (thf/sample-file :file1)
      (thv/add-variant-with-child :v01 :off :main-off :on :main-on :knob-off :knob-on)
      (ths/update-shape :knob-off :interactions [(change-to :main-on)])
      (ths/update-shape :main-on :interactions [(change-to :main-off)])
      (thc/instantiate-component :off :copy :children-labels [:copy-knob])
      (tho/add-frame :main-card)
      (thc/instantiate-component :off :card-toggle :parent-label :main-card :children-labels [:card-knob])
      (thc/make-component :card :main-card)
      (thc/instantiate-component :card :card-copy :children-labels [:copy-toggle :copy-toggle-knob])))

(defn- resolved
  "The interactions of the page, by the label of their shape."
  [file]
  (let [page      (thf/current-page file)
        libraries {(:id file) file}]
    (update-keys (clv/resolve-variant-interactions page libraries
                                                   (clv/find-variant-actions libraries)
                                                   (keys (:objects page)))
                 thi/label)))

(defn- targets
  "For each interaction, its event, the variant it changes to and the copy
  it changes."
  [interactions]
  (mapv (juxt :event-type
              (comp thi/label :component-id :variant)
              (comp thi/label :variant-head-id))
        interactions))

(t/deftest copies-take-the-variant-interactions-of-their-main
  (let [interactions (resolved (setup))]
    (t/is (= [[:click :on :copy]] (targets (:copy-knob interactions))))
    (t/testing "a copy inside other one changes alone"
      (t/is (= [[:click :on :copy-toggle]] (targets (:copy-toggle-knob interactions)))))
    (t/testing "the mains keep theirs without a copy to change"
      (t/is (nil? (:knob-off interactions)))
      (t/is (nil? (:main-on interactions))))))

(t/deftest a-switched-copy-takes-the-interactions-of-its-variant
  (let [file         (-> (setup)
                         (tho/swap-component-in-shape :copy :on :keep-touched? true)
                         (tho/swap-component-in-shape :copy-toggle :on :keep-touched? true))
        interactions (resolved file)]
    (t/is (= [[:click :off :copy]] (targets (:copy interactions))))
    (t/is (= [[:click :off :copy-toggle]] (targets (:copy-toggle interactions)))
          "and not the ones of the variant it replaced")
    (t/is (nil? (:copy-knob interactions)))))

(t/deftest a-copy-inside-a-variant-can-change-the-variant-that-holds-it
  (let [file (-> (setup)
                 (thv/add-variant-with-copy :v02 :closed :main-closed :open :main-open :toggle-closed :toggle-open :off)
                 (ths/update-shape :toggle-closed :interactions [(change-to :main-open)])
                 (thc/instantiate-component :closed :menu :children-labels [:menu-toggle :menu-knob]))]
    (t/is (= [[:click :open :menu]] (targets (:menu-toggle (resolved file)))))
    (t/is (= [[:click :on :menu-toggle]] (targets (:menu-knob (resolved file)))))
    (t/testing "also once the copy inside is switched"
      (let [interactions (resolved (tho/swap-component-in-shape file :menu-toggle :on :keep-touched? true))]
        (t/is (= [[:click :off :menu-toggle] [:click :open :menu]]
                 (targets (:menu-toggle interactions))))))))

(t/deftest interactions-to-a-missing-variant-are-left-out
  (let [file (setup)]
    (t/testing "deleted"
      (t/is (nil? (:copy-knob (resolved (thc/update-component file :on :deleted true))))))
    (t/testing "of other set"
      (t/is (nil? (:copy-knob (resolved (ths/update-shape file :knob-off :interactions
                                                          [(change-to :main-card)]))))))
    (t/testing "not chosen"
      (t/is (nil? (:copy-knob (resolved (ths/update-shape file :knob-off :interactions
                                                          [(dissoc (change-to :main-on) :destination)]))))))))

(t/deftest the-interactions-of-the-main-replace-the-ones-of-the-copy
  (let [navigate     (ctsi/set-destination ctsi/default-interaction (thi/new-id! :other))
        file         (setup)
        file         (ths/update-shape file :copy-knob :interactions [navigate (change-to :main-on)])
        interactions (:copy-knob (resolved file))]
    (t/is (= [navigate] (filterv (complement ctsi/change-to-variant?) interactions)))
    (t/is (= [[:click :on :copy]] (targets (filter ctsi/change-to-variant? interactions))))))

(t/deftest a-copy-overrides-the-interactions-of-its-main
  (let [override (fn [file label interactions]
                   (ths/update-shape file label
                                     :interactions interactions
                                     :touched #{:interactions-group}))
        file     (setup)]
    (t/testing "removed"
      (t/is (nil? (:copy-knob (resolved (override file :copy-knob []))))))
    (t/testing "changed"
      (t/is (= [[:mouse-enter :on :copy]]
               (targets (:copy-knob (resolved (override file :copy-knob
                                                        [(change-to :main-on :event-type :mouse-enter)])))))))
    (t/testing "by the copy that a main holds"
      (t/is (= [[:mouse-enter :on :copy-toggle]]
               (targets (:copy-toggle-knob (resolved (override file :card-knob
                                                               [(change-to :main-on :event-type :mouse-enter)])))))))))

(t/deftest copies-of-an-external-library-take-its-interactions
  (let [library   (setup)
        file      (-> (thf/sample-file :file2)
                      (thc/instantiate-component :off :far-copy :library library :children-labels [:far-knob]))
        page      (thf/current-page file)
        libraries {(:id file) file (:id library) library}
        found     (clv/resolve-variant-interactions page libraries (clv/find-variant-actions libraries)
                                                    (keys (:objects page)))]
    (t/is (= [[:click :on :far-copy]] (targets (get found (thi/id :far-knob)))))))

(t/deftest deleting-a-variant-removes-the-interactions-that-change-to-it
  (let [file    (setup)
        page    (thf/current-page file)
        [_ changes] (cls/generate-delete-shapes (-> (pcb/empty-changes nil (:id page))
                                                    (pcb/with-file-data (:data file))
                                                    (pcb/with-page-id (:id page)))
                                                file page (:objects page) #{(thi/id :main-on)} {})
        file'   (thf/apply-changes file changes)]
    (t/is (empty? (:interactions (ths/get-shape file' :knob-off))))))

(t/deftest the-duplicate-of-a-set-changes-to-its-own-variants
  (let [file    (setup)
        objects (:objects (thf/current-page file))
        file'   (tho/duplicate-shape file :v01)
        page'   (thf/current-page file')
        ;; the shapes of the duplicated mains, by the name of the variant
        news    (into {}
                      (comp (remove #(contains? objects (:id %)))
                            (filter ctk/is-variant-main?)
                            (map (juxt :variant-name identity)))
                      (vals (:objects page')))
        knob    (get-in page' [:objects (first (:shapes (get news "Value1")))])]
    (t/is (= #{"Value1" "Value2"} (set (keys news))))
    (t/is (= [(:id (get news "Value2"))] (mapv :destination (:interactions knob))))
    (t/is (= [(:id (get news "Value1"))] (mapv :destination (:interactions (get news "Value2")))))
    (t/is (= [(thi/id :main-on)] (mapv :destination (:interactions (ths/get-shape file' :knob-off)))))))

(t/deftest the-duplicate-of-a-variant-changes-to-the-same-ones
  (let [file   (setup)
        ids    (set (:shapes (ths/get-shape file :v01)))
        file'  (tho/duplicate-shape file :main-on)
        new-id (first (remove ids (:shapes (ths/get-shape file' :v01))))]
    (t/is (= [(thi/id :main-off)]
             (mapv :destination (:interactions (ths/get-shape-by-id file' new-id)))))))

(t/deftest the-interaction-is-valid
  (let [interaction (ctsi/set-action-type ctsi/default-interaction :change-to-variant)]
    (t/is (sm/validate ctsi/schema:interaction interaction))
    (t/is (sm/validate ctsi/schema:interaction (ctsi/set-destination interaction (thi/new-id! :main))))))
