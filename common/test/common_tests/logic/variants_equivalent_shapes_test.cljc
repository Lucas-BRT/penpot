;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.variants-equivalent-shapes-test
  (:require
   [app.common.logic.variants :as clv]
   [app.common.test-helpers.components :as thc]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.test-helpers.variants :as thv]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

(defn- add-layers
  "Adds to the main a board `Box` with a rect `Label`, and a rect `Label` out
  of it, labelled with the suffix `n`."
  [file main n & {:keys [without-box?]}]
  (let [label #(keyword (str % n))]
    (cond-> (ths/add-sample-shape file (label "label") :type :rect :name "Label" :parent-label main)
      (not without-box?)
      (-> (ths/add-sample-shape (label "box") :type :frame :name "Box" :parent-label main)
          (ths/add-sample-shape (label "box-label") :type :rect :name "Label" :parent-label (label "box"))))))

(defn- setup
  []
  (-> (thf/sample-file :file1)
      (thv/add-variant :v01 :c01 :m01 :c02 :m02)
      (ths/add-sample-shape :m03 :type :frame :parent-label :v01
                            :variant-id (thi/id :v01) :variant-name "Value3")
      (thc/make-component :c03 :m03)
      (thc/update-component :c03 :variant-id (thi/id :v01)
                            :variant-properties [{:name "Property 1" :value "Value3"}])
      (add-layers :m01 1)
      (add-layers :m02 2)
      (add-layers :m03 3 :without-box? true)))

(defn- equivalents
  [file & shape-labels]
  (mapv thi/label
        (clv/find-equivalent-shapes (:objects (thf/current-page file)) (map thi/id shape-labels))))

(t/deftest equivalent-shapes-have-the-same-name-and-path
  (let [file (setup)]
    (t/is (= [:label1 :label2 :label3] (sort (equivalents file :label1))))
    (t/testing "from any variant, with the given shape first"
      (t/is (= :label2 (first (equivalents file :label2))))
      (t/is (= [:label1 :label2 :label3] (sort (equivalents file :label2)))))))

(t/deftest variants-without-the-shape-are-left-out
  (let [file (setup)]
    (t/is (= [:box-label1 :box-label2] (sort (equivalents file :box-label1))))
    (t/testing "a shape with the same name and another type is not equivalent"
      (let [file (ths/add-sample-shape file :box3 :type :rect :name "Box" :parent-label :m03)]
        (t/is (= [:box1 :box2] (sort (equivalents file :box1))))))))

(t/deftest equivalent-shapes-of-several-shapes
  (let [file (setup)]
    (t/is (= [:box1 :box2 :label1 :label2 :label3] (sort (equivalents file :label1 :box1))))
    (t/testing "already selected in several variants"
      (t/is (= [:label1 :label2 :label3] (sort (equivalents file :label1 :label2)))))))

(t/deftest repeated-names-match-by-order
  (let [file (-> (setup)
                 (ths/add-sample-shape :second1 :type :rect :name "Label" :parent-label :m01)
                 (ths/add-sample-shape :second2 :type :rect :name "Label" :parent-label :m02))]
    ;; Counted from the top, as in a switch: the only one of m03 is the first
    (t/is (= [:second1 :second2 :label3] (equivalents file :second1)))
    (t/is (= [:label1 :label2] (equivalents file :label1)))
    (t/is (= 5 (count (equivalents file :label1 :second1))))))

(t/deftest mains-are-equivalent
  (t/is (= [:m01 :m02 :m03] (sort (equivalents (setup) :m01)))))

(t/deftest shapes-out-of-a-variant-have-no-equivalents
  (let [file (-> (setup)
                 (ths/add-sample-shape :outside :type :rect :name "Label")
                 (thc/instantiate-component :c01 :copy1))]
    (t/is (= [] (equivalents file :outside)))
    (t/is (= [] (equivalents file :v01)))
    (t/is (= [] (equivalents file :copy1)))
    (t/is (= [] (equivalents file :label1 :outside)))))
