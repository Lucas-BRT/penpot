;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.data.changes-test
  (:require
   [app.common.files.changes-builder :as pcb]
   [app.common.test-helpers.composable.comp.setups :as setup]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.uuid :as uuid]
   [app.main.data.changes :as dch]
   [app.main.store :as st]
   [app.plugins.reflow :as pwrf]
   [app.render-wasm.shape :as wasm.shape]
   [cljs.test :as t :include-macros true]
   [frontend-tests.composable-tests.interpreter :as ftm]))

(t/use-fixtures :each ftm/fixture)

(t/deftest change-without-page-leaves-the-pages-alone
  (t/async done
    (ftm/install-situation (setup/simple-component-with-copy))
    (let [file    (ftm/current-file)
          pages   (set (keys (get-in file [:data :pages-index])))
          changes (-> (pcb/empty-changes)
                      (pcb/with-library-data (:data file))
                      (pcb/update-component (thi/id :component1)
                                            #(assoc % :annotation "Note")))]
      (st/emit! (dch/commit-changes {:redo-changes (:redo-changes changes)
                                     :undo-changes (:undo-changes changes)}))
      (-> (pwrf/wait-for-layout-update nil 2000)
          (.then (fn []
                   (let [data (:data (ftm/current-file))]
                     (t/is (= "Note" (get-in data [:components (thi/id :component1) :annotation])))
                     (t/is (= pages (set (keys (:pages-index data))))))))
          (.catch #(t/is false (str "the commit did not settle: " %)))
          (.finally done)))))

(t/deftest undo-footprint-tracks-mod-obj-and-reg-objects-with-shape-proxies
  (let [file-id  (uuid/custom 1 1)
        page-id  (uuid/custom 1 2)
        comp-id  (uuid/custom 1 3)
        frame-id (uuid/custom 1 4)
        group-id (uuid/custom 1 5)
        rect-id  (uuid/custom 1 6)
        root     (wasm.shape/create-shape {:id uuid/zero :type :frame :name "Root"
                                           :parent-id uuid/zero :frame-id uuid/zero
                                           :shapes [frame-id]})
        frame    (wasm.shape/create-shape {:id frame-id :type :frame :name "Card"
                                           :parent-id uuid/zero :frame-id uuid/zero
                                           :main-instance true :component-id comp-id
                                           :shapes [group-id]})
        group    (wasm.shape/create-shape {:id group-id :type :group :name "Group"
                                           :parent-id frame-id :frame-id frame-id
                                           :shapes [rect-id]})
        rect     (wasm.shape/create-shape {:id rect-id :type :rect :name "Rect"
                                           :parent-id group-id :frame-id frame-id})
        data     {:pages-index {page-id {:id page-id :objects {uuid/zero root
                                                               frame-id  frame
                                                               group-id  group
                                                               rect-id   rect}}}}
        redo     [{:type :mod-obj :page-id page-id :id rect-id
                   :operations [{:type :set :attr :x :val 10}
                                {:type :set :attr :y :val 20}]}
                  {:type :reg-objects :page-id page-id :shapes [rect-id]}]
        undo     [{:type :mod-obj :page-id page-id :id rect-id
                   :operations [{:type :set :attr :x :val 0}
                                {:type :set :attr :y :val 0}]}
                  {:type :reg-objects :page-id page-id :shapes [rect-id]}]
        fp       (#'dch/get-undo-footprint data {:file-id file-id
                                                 :redo-changes redo
                                                 :undo-changes undo}
                                           nil #{})]
    (t/is (contains? (:reads fp) [file-id :page page-id :exists]))
    (t/is (contains? (:reads fp) [file-id :page page-id :object uuid/zero :tree]))
    (t/is (contains? (:reads fp) [file-id :page page-id :object frame-id :tree]))
    (t/is (contains? (:reads fp) [file-id :page page-id :object group-id :children]))
    (t/is (contains? (:reads fp) [file-id :page page-id :object rect-id :attr :geometry]))
    (t/is (contains? (:reads fp) [file-id :component comp-id]))
    (t/is (contains? (:writes fp) [file-id :page page-id :object rect-id]))
    (t/is (contains? (:writes fp) [file-id :page page-id :object rect-id :attr :touched]))
    (t/is (contains? (:writes fp) [file-id :page page-id :object group-id :attr :geometry]))
    (t/is (= #{[file-id :component comp-id]} (:order-writes fp)))
    (t/is (empty? (:order-uncertain fp)))
    (t/is (= #{file-id} (:unproved fp)))))

(t/deftest undo-footprint-handles-missing-and-cyclic-parents
  (let [file-id  (uuid/custom 2 1)
        page-id  (uuid/custom 2 2)
        a-id     (uuid/custom 2 3)
        b-id     (uuid/custom 2 4)
        missing  (uuid/custom 2 5)
        data     {:pages-index {page-id {:id page-id
                                         :objects {a-id {:id a-id :type :rect :parent-id b-id}
                                                   b-id {:id b-id :type :rect :parent-id a-id}}}}}
        changes  [{:type :mod-obj :page-id page-id :id a-id
                   :operations [{:type :set :attr :name :val "Renamed"}]}
                  {:type :reg-objects :page-id page-id :shapes [missing]}]
        fp       (#'dch/get-undo-footprint data {:file-id file-id
                                                 :redo-changes changes
                                                 :undo-changes []}
                                           nil #{})]
    (t/is (= #{[file-id :page page-id :object]} (:order-uncertain fp)))
    (t/is (= #{file-id} (:unproved fp)))))
