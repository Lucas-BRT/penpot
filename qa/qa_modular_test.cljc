;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.qa-modular-test
  "Expected behaviour of modular design work: each test names the cause (Gxx)
  of the live QA battery it reproduces."
  (:require
   [app.common.data :as d]
   [app.common.files.changes-builder :as pcb]
   [app.common.logic.libraries :as cll]
   [app.common.logic.shapes :as cls]
   [app.common.test-helpers.components :as thc]
   [app.common.test-helpers.compositions :as tho]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.test-helpers.variants :as thv]
   [app.common.types.text :as ctt]
   [app.common.types.token :as cto]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

;; ---- helpers

(defn- token
  [shape token-name attrs]
  (cto/apply-token-to-shape {:shape shape :token {:name token-name} :attributes attrs}))

(defn- text-attr
  [shape attr value]
  (ctt/update-text-content shape ctt/is-content-node? d/txt-merge {attr value}))

(defn- get-text-attr
  [shape attr]
  (->> (:content shape)
       (ctt/node-seq ctt/is-content-node?)
       (keep attr)
       (first)))

(defn- red [shape] (assoc shape :fills (ths/sample-fills-color :fill-color "#ff0000")))

(def ^:private flex
  {:layout :flex :layout-flex-dir :row :layout-gap {:row-gap 0 :column-gap 4}
   :layout-gap-type :multiple :layout-padding {:p1 6 :p2 6 :p3 6 :p4 6}
   :layout-padding-type :simple :layout-item-h-sizing :fix :layout-item-v-sizing :fix})

(defn- with-copy
  "Component :c with root :main and child :child, and its copy :copy with :copy-child."
  [& {:keys [root child]}]
  (tho/add-simple-component-with-copy (thf/sample-file :file1)
                                      :c :main :child :copy
                                      :main-root-params (or root {})
                                      :main-child-params (or child {})
                                      :copy-root-params {:children-labels [:copy-child]}))

(defn- sync-c [file] (tho/propagate-component-changes file :c))

(defn- with-text-copy
  []
  (-> (thf/sample-file :file1)
      (tho/add-frame :main)
      (ths/add-sample-shape :child {:type :text :name "Label" :parent-label :main
                                    :content (ctt/change-text nil "Save")})
      (thc/make-component :c :main)
      (thc/instantiate-component :c :copy :children-labels [:copy-child])))

(defn- text-variants
  []
  (-> (thf/sample-file :file1)
      (thv/add-variant-with-text :v :c1 :m1 :c2 :m2 :t1 :t2 "Save" "Save"
                                 {:text1-params {:name "Label"} :text2-params {:name "Label"}})))

(defn- variants
  []
  (thv/add-variant-with-child (thf/sample-file :file1) :v :c1 :m1 :c2 :m2 :r1 :r2
                              {:child1-params {:name "Icon" :width 20 :height 20}
                               :child2-params {:name "Icon" :width 20 :height 20}}))

(defn- switch
  [file]
  (tho/swap-component-in-shape file :copy :c2 {:keep-touched? true}))

(defn- first-child
  [file label]
  (ths/get-shape-by-id file (first (:shapes (ths/get-shape file label)))))

(defn- with-main-propagation
  "Versions that sync a structure change of a main together with the change
  itself (2.21) expose this function; older ones only sync afterwards."
  [changes file]
  #?(:clj  (if-let [f (resolve 'app.common.logic.libraries/generate-main-propagation)]
             (f changes (:id file) {(:id file) file})
             changes)
     :cljs changes))

;; ---- controls

(t/deftest control-fill-syncs
  (let [file' (-> (with-copy) (tho/change-shape :main red) sync-c)]
    (t/is (= "#ff0000" (-> (ths/get-shape file' :copy) :fills first :fill-color)))))

(t/deftest control-padding-token-name-syncs
  (let [file' (-> (with-copy :root flex) (tho/change-shape :main #(token % "sp" #{:p1 :p2 :p3 :p4})) sync-c)]
    (t/is (= "sp" (-> (ths/get-shape file' :copy) :applied-tokens :p1)))))

(t/deftest control-switch-keeps-raw-fill
  (let [file' (-> (variants) (thc/instantiate-component :c1 :copy :children-labels [:ch])
                  (tho/change-shape :ch red) switch)]
    (t/is (= "#ff0000" (-> (first-child file' :copy) :fills first :fill-color)))))

;; ---- causes

(t/deftest g01-gap-token-name-syncs
  (let [file' (-> (with-copy :root flex) (tho/change-shape :main #(token % "sp" #{:row-gap :column-gap})) sync-c)]
    (t/is (= "sp" (-> (ths/get-shape file' :copy) :applied-tokens :column-gap)))))

(t/deftest g01-typed-gap-detaches-token
  (let [file' (-> (with-copy :root flex)
                  (tho/change-shape :main #(token % "sp" #{:row-gap :column-gap}))
                  (tho/change-shape :main #(assoc-in % [:layout-gap :column-gap] 30)))]
    (t/is (nil? (-> (ths/get-shape file' :main) :applied-tokens :column-gap)))))

(t/deftest g02-text-case-token-name-syncs
  (let [file' (-> (with-text-copy) (tho/change-shape :child #(token % "tc" #{:text-case})) sync-c)]
    (t/is (= "tc" (-> (ths/get-shape file' :copy-child) :applied-tokens :text-case)))))

(t/deftest g03-padding-token-on-copy-is-an-override
  (let [file' (-> (with-copy :root flex)
                  (tho/change-shape :copy #(token % "sp" #{:p1 :p2 :p3 :p4}))
                  (tho/change-shape :copy #(assoc % :layout-padding {:p1 24 :p2 24 :p3 24 :p4 24}) {:ignore-touched true})
                  (tho/change-shape :main red)
                  sync-c)
        copy' (ths/get-shape file' :copy)]
    (t/is (= "sp" (-> copy' :applied-tokens :p1)))
    (t/is (= 24 (-> copy' :layout-padding :p1)))))

(t/deftest g04-switch-keeps-text-color-when-main-has-token
  (let [file' (-> (text-variants)
                  (tho/change-shape :t1 #(token % "ink" #{:fill}))
                  (tho/change-shape :t2 #(token % "ink" #{:fill}))
                  (thc/instantiate-component :c1 :copy :children-labels [:ct])
                  (tho/change-shape :ct #(text-attr % :fills (ths/sample-fills-color :fill-color "#ff0000")))
                  switch)
        text' (first-child file' :copy)]
    (t/is (= "#ff0000" (-> (get-text-attr text' :fills) first :fill-color)))
    (t/is (nil? (-> text' :applied-tokens :fill)))))

(t/deftest g05-switch-keeps-font-size-with-different-mains
  (let [file' (-> (text-variants)
                  (tho/change-shape :t2 #(text-attr % :font-size "20"))
                  (thc/instantiate-component :c1 :copy :children-labels [:ct])
                  (tho/change-shape :ct #(text-attr % :font-size "28"))
                  switch)]
    (t/is (= "28" (get-text-attr (first-child file' :copy) :font-size)))))

(t/deftest g06-later-main-token-respects-raw-text-override
  (let [file' (-> (with-text-copy)
                  (tho/change-shape :copy-child #(text-attr % :font-size "30"))
                  (tho/change-shape :child #(token % "fs" #{:font-size}))
                  sync-c)]
    (t/is (nil? (-> (ths/get-shape file' :copy-child) :applied-tokens :font-size)))))

(t/deftest g10-grid-child-sizing-syncs
  (let [file' (-> (with-copy :root {:layout :grid :layout-grid-dir :row :layout-grid-rows [] :layout-grid-columns []
                                    :layout-grid-cells {}}
                             :child {:layout-item-h-sizing :fix})
                  (tho/change-shape :child #(assoc % :layout-item-h-sizing :fill))
                  sync-c)]
    (t/is (= :fill (:layout-item-h-sizing (ths/get-shape file' :copy-child))))))

(t/deftest g16-reset-keeps-copy-root-fill
  (let [file  (-> (with-copy :root flex)
                  (tho/change-shape :copy #(assoc % :layout-item-h-sizing :fill))
                  (tho/change-shape :copy red))
        file' (tho/reset-overrides file (ths/get-shape file :copy))]
    (t/is (= :fill (:layout-item-h-sizing (ths/get-shape file' :copy))))))

(t/deftest g19-flip-syncs
  (let [file' (-> (with-copy) (tho/change-shape :child #(assoc % :flip-x true)) sync-c)]
    (t/is (true? (:flip-x (ths/get-shape file' :copy-child))))))

(t/deftest g20-interactions-sync
  (let [i     [{:event-type :click :action-type :prev-screen}]
        file' (-> (with-copy) (tho/change-shape :child #(assoc % :interactions i)) sync-c)]
    (t/is (= i (:interactions (ths/get-shape file' :copy-child))))))

(t/deftest g27-switch-keeps-inner-size
  (let [file' (-> (variants) (thc/instantiate-component :c1 :copy :children-labels [:ch])
                  (tho/change-shape :ch #(assoc % :width 50 :height 34)) switch)]
    (t/is (= 50 (:width (first-child file' :copy))))))

(t/deftest g28-switch-keeps-flip
  (let [file' (-> (variants) (thc/instantiate-component :c1 :copy :children-labels [:ch])
                  (tho/change-shape :ch #(assoc % :flip-x true)) switch)]
    (t/is (true? (:flip-x (first-child file' :copy))))))

(t/deftest g29-switch-keeps-inner-fill-sizing
  (let [file' (-> (variants) (thc/instantiate-component :c1 :copy :children-labels [:ch])
                  (tho/change-shape :ch #(assoc % :layout-item-h-sizing :fill)) switch)]
    (t/is (= :fill (:layout-item-h-sizing (first-child file' :copy))))))

(t/deftest g36-wrapping-in-main-keeps-copy-override
  (let [file  (-> (with-copy)
                  (tho/change-shape :copy-child red)
                  (ths/add-sample-shape :wrap {:type :frame :parent-label :main :name "Wrap"}))
        page  (thf/current-page file)
        file' (-> (thf/apply-changes file
                                     (-> (pcb/empty-changes nil)
                                         (pcb/with-page-id (:id page))
                                         (pcb/with-objects (:objects page))
                                         (pcb/with-file-data (:data file))
                                         (cls/generate-relocate (thi/id :wrap) 0 #{(thi/id :child)})
                                         (with-main-propagation file))
                                     :validate? false)
                  sync-c)
        objs  (:objects (thf/current-page file'))
        reds  (->> (tree-seq (comp seq :shapes) #(map objs (:shapes %)) (ths/get-shape file' :copy))
                   (filter #(= "#ff0000" (-> % :fills first :fill-color))))]
    (t/is (= 1 (count reds)))))

(t/deftest g15-library-color-change-is-not-an-override
  (let [ref   #(assoc % :fills [{:fill-color "#111111" :fill-opacity 1
                                 :fill-color-ref-id (thi/id :col) :fill-color-ref-file (thi/id :file1)}])
        _     (thi/new-id! :col)
        file  (-> (with-copy) (tho/change-shape :main ref) sync-c
                  (update-in [:data :colors] assoc (thi/id :col)
                             {:id (thi/id :col) :name "col" :color "#222222" :opacity 1}))
        id    (:id file)
        file' (thf/apply-changes file
                                 (cll/generate-sync-file-changes (pcb/empty-changes) nil :colors id (thi/id :col) id {id file} id)
                                 :validate? false)
        copy' (ths/get-shape file' :copy)]
    (t/is (= "#222222" (-> copy' :fills first :fill-color)))
    (t/is (not (contains? (or (:touched copy') #{}) :fill-group)))))

(t/deftest control-text-override-is-recorded
  (let [file (-> (with-text-copy) (tho/change-shape :copy-child #(text-attr % :font-size "30")))]
    (t/is (= "30" (get-text-attr (ths/get-shape file :copy-child) :font-size)))
    (t/is (seq (:touched (ths/get-shape file :copy-child))))))

(t/deftest g14-margin-token-on-copy-root-survives-sync
  (let [file' (-> (with-copy)
                  (tho/change-shape :copy #(-> % (token "mg" #{:m1 :m2 :m3 :m4})
                                               (assoc :layout-item-margin {:m1 9 :m2 9 :m3 9 :m4 9}))
                                    {:ignore-touched true})
                  (tho/change-shape :main red)
                  sync-c)
        copy' (ths/get-shape file' :copy)]
    (t/is (= 9 (-> copy' :layout-item-margin :m1)))
    (t/is (= "mg" (-> copy' :applied-tokens :m1)))))

(t/deftest s5-45-swapped-slot-keeps-fill-when-its-main-changes
  (let [file  (-> (thf/sample-file :file1)
                  (tho/add-simple-component :ca :ma :a-child :root-params flex)
                  (tho/add-simple-component :cx :mx :x-child :root-params flex)
                  (tho/add-frame :host flex)
                  (thc/instantiate-component :ca :slot :parent-label :host)
                  (tho/change-shape :slot #(assoc % :layout-item-h-sizing :fill))
                  (thc/make-component :ch :host)
                  (thc/instantiate-component :ch :copy :children-labels [:copy-slot])
                  (tho/swap-component-in-shape :copy-slot :cx {:new-shape-label :swapped}))
        file' (-> file (tho/change-shape :mx red) (tho/propagate-component-changes :cx))]
    (t/is (= :fill (:layout-item-h-sizing (ths/get-shape file :swapped))) "after the swap")
    (t/is (= :fill (:layout-item-h-sizing (ths/get-shape file' :swapped))) "after its main changes")))
