;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.preferred-swaps-test
  (:require
   [app.common.files.helpers :as cfh]
   [app.common.test-helpers.components :as thc]
   [app.common.test-helpers.compositions :as tho]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.types.component :as ctk]
   [app.common.types.file :as ctf]
   [app.common.types.shape :as cts]
   [app.common.uuid :as uuid]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

(defn- setup
  "The main of Row holds a copy of Icon A (:row-icon); the main of Card holds
  a copy of Row (:card-row), and there are copies of Row and of Card."
  []
  (-> (thf/sample-file :file1)
      (tho/add-simple-component :icon-a :main-a :child-a)
      (tho/add-simple-component :icon-b :main-b :child-b)
      (tho/add-simple-component :icon-c :main-c :child-c)
      (tho/add-frame :main-row)
      (thc/instantiate-component :icon-a :row-icon :parent-label :main-row)
      (thc/make-component :row :main-row)
      (tho/add-frame :main-card)
      (thc/instantiate-component :row :card-row :parent-label :main-card :children-labels [:card-icon])
      (thc/make-component :card :main-card)
      (thc/instantiate-component :row :row-copy :children-labels [:row-copy-icon])
      (thc/instantiate-component :card :card-copy :children-labels [:card-copy-row])))

(defn- preferred
  [file label]
  {:file-id (:id file) :component-id (thi/id label)})

(defn- prefer
  [file shape-label & component-labels]
  (ths/update-shape file shape-label :preferred-swaps (mapv #(preferred file %) component-labels)))

(defn- labels
  "The labels of the components preferred for the shape."
  [file shape]
  (->> (ctf/get-preferred-swaps (thf/current-page file) {(:id file) file} shape)
       (mapv (comp thi/label :component-id))))

(defn- nested-icon
  [file label]
  (first (keep #(when (ctk/instance-head? %) %)
               (rest (cfh/get-children-with-self (:objects (thf/current-page file)) (thi/id label))))))

(t/deftest preferred-swaps-of-a-main-reach-its-copies
  (let [file (prefer (setup) :row-icon :icon-b :icon-c)]
    (t/testing "the head in the main"
      (t/is (= [:icon-b :icon-c] (labels file (ths/get-shape file :row-icon)))))
    (t/testing "the copy, although it was made before"
      (t/is (= [:icon-b :icon-c] (labels file (ths/get-shape file :row-copy-icon)))))
    (t/testing "the copy inside the main of another component"
      (t/is (= [:icon-b :icon-c] (labels file (ths/get-shape file :card-icon)))))
    (t/testing "a head without any"
      (t/is (= [] (labels file (ths/get-shape file :card-row)))))))

(t/deftest preferred-swaps-of-the-nearest-main-win
  (let [file (-> (setup)
                 (prefer :row-icon :icon-b)
                 (prefer :card-icon :icon-c))
        card-copy-icon (nested-icon file :card-copy-row)]
    (t/is (= [:icon-c] (labels file (ths/get-shape file :card-icon))))
    (t/is (= [:icon-c] (labels file card-copy-icon)))
    (t/is (= [:icon-b] (labels file (ths/get-shape file :row-copy-icon))))
    (t/testing "an empty list of the nearest main means none"
      (let [file (prefer file :card-icon)]
        (t/is (= [] (labels file (ths/get-shape file :card-icon))))))))

(t/deftest preferred-swaps-of-a-copy-are-the-ones-of-its-main
  (let [file (-> (setup)
                 (prefer :row-icon :icon-b)
                 (prefer :row-copy-icon :icon-c))]
    (t/is (= [:icon-b] (labels file (ths/get-shape file :row-copy-icon))))))

(t/deftest preferred-swaps-survive-a-swap
  (let [file (prefer (setup) :row-icon :icon-b)]
    (t/testing "in the copy, that takes the position of the main"
      (let [file' (tho/swap-component-in-shape file :row-copy-icon :icon-b)
            icon  (nested-icon file' :row-copy)]
        (t/is (= (thi/id :icon-b) (:component-id icon)))
        (t/is (= [:icon-b] (labels file' icon)))))
    (t/testing "in the main"
      (let [file' (tho/swap-component-in-shape file :row-icon :icon-c)
            icon  (nested-icon file' :main-row)]
        (t/is (= (thi/id :icon-c) (:component-id icon)))
        (t/is (= [:icon-b] (labels file' icon)))))))

(t/deftest resolve-preferred-swaps-ignores-the-missing-ones
  (let [file      (thc/update-component (setup) :icon-c :deleted true)
        libraries {(:id file) file}
        resolved  (fn [refs]
                    (mapv (juxt :file-id (comp thi/label :id :component))
                          (ctf/resolve-preferred-swaps (:id file) libraries refs)))]
    (t/is (= [[(:id file) :icon-b]]
             (resolved [(preferred file :icon-b)
                        (preferred file :icon-c)
                        {:file-id (:id file) :component-id (uuid/next)}
                        {:file-id (uuid/next) :component-id (uuid/next)}])))
    (t/testing "a component absorbed from a library that is gone is the local one"
      (t/is (= [[(:id file) :icon-b]]
               (resolved [{:file-id (uuid/next) :component-id (thi/id :icon-b)}]))))))

(t/deftest toggle-preferred-swap-adds-and-removes
  (let [a {:file-id (uuid/next) :component-id (uuid/next)}
        b {:file-id (uuid/next) :component-id (uuid/next)}]
    (t/is (= [a] (ctk/toggle-preferred-swap nil a)))
    (t/is (= [a b] (ctk/toggle-preferred-swap [a] b)))
    (t/is (= [b] (ctk/toggle-preferred-swap [a b] a)))))

(t/deftest preferred-swaps-are-valid-and-relinked
  (let [file   (prefer (setup) :row-icon :icon-b)
        new-id (uuid/next)
        shape  (ths/get-shape file :row-icon)]
    (thf/validate-file! file)
    (t/is (cts/valid-shape? shape))
    (t/is (not (cts/valid-shape? (assoc shape :preferred-swaps [{:component-id (uuid/next)}]))))
    (t/is (= [{:file-id new-id :component-id (thi/id :icon-b)}]
             (:preferred-swaps (cfh/relink-refs shape {(:id file) new-id}))))))

(t/deftest preferred-swaps-of-other-files-are-detached-on-export
  (let [file (setup)
        file (ths/update-shape file :row-icon :preferred-swaps
                               [(preferred file :icon-b)
                                {:file-id (uuid/next) :component-id (uuid/next)}])]
    (t/is (= [(preferred file :icon-b)]
             (-> (ctf/detach-external-references file (:id file))
                 (ths/get-shape :row-icon)
                 :preferred-swaps)))))
