;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.comp-token-overrides-test
  "A token applied to a copy is an override, as a raw value is."
  (:require
   [app.common.data :as d]
   [app.common.test-helpers.components :as thc]
   [app.common.test-helpers.compositions :as tho]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.test-helpers.variants :as thv]
   [app.common.types.text :as txt]
   [app.common.types.token :as cto]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

;; ---- Helpers

(def ^:private flex-params
  {:layout :flex
   :layout-flex-dir :row
   :layout-gap {:row-gap 4 :column-gap 4}
   :layout-gap-type :multiple
   :layout-padding {:p1 6 :p2 6 :p3 6 :p4 6}
   :layout-padding-type :simple})

(defn- apply-token
  "Applies the token the way the workspace does: first the name, which marks the
   override, and then the value, which ignores it."
  [file label token-name token-attrs set-value]
  (-> file
      (tho/change-shape label #(cto/apply-token-to-shape {:shape %
                                                          :token {:name token-name}
                                                          :attributes token-attrs}))
      (tho/change-shape label set-value {:ignore-touched true})))

(defn- change-color
  [file label]
  (tho/change-shape file label #(assoc % :fills (ths/sample-fills-color :fill-color "#fabada"))))

(defn- first-color
  [file label]
  (-> (ths/get-shape file label) :fills first :fill-color))

(defn- setup-board
  []
  (tho/add-simple-component-with-copy (thf/sample-file :file1)
                                      :component :main :main-child :copy
                                      :main-root-params flex-params
                                      :copy-root-params {:children-labels [:copy-child]}))

(defn- set-text-attrs
  [attrs]
  (fn [shape]
    (txt/update-text-content shape txt/is-content-node? d/txt-merge attrs)))

(defn- text-attr
  [file label attr]
  (->> (:content (ths/get-shape file label))
       (txt/node-seq txt/is-text-node?)
       (some attr)))

(defn- setup-text
  []
  (-> (thf/sample-file :file1)
      (tho/add-frame :main)
      (ths/add-sample-shape :main-text {:type :text
                                        :name "Label"
                                        :parent-label :main
                                        :content (txt/change-text nil "Save")})
      (thc/make-component :component :main)
      (thc/instantiate-component :component :copy :children-labels [:copy-text])))

;; ---- Layout tokens

(def ^:private layout-cases
  [{:token-attrs #{:p1 :p2 :p3 :p4}
    :attr        :layout-padding
    :value       {:p1 24 :p2 24 :p3 24 :p4 24}}
   {:token-attrs #{:p1}
    :attr        :layout-padding
    :value       {:p1 24 :p2 6 :p3 6 :p4 6}}
   {:token-attrs #{:row-gap :column-gap}
    :attr        :layout-gap
    :value       {:row-gap 24 :column-gap 24}}
   {:token-attrs #{:m1 :m2 :m3 :m4}
    :attr        :layout-item-margin
    :value       {:m1 24 :m2 24 :m3 24 :m4 24}}])

(t/deftest test-layout-token-on-copy-survives-a-sync
  (doseq [{:keys [token-attrs attr value]} layout-cases]
    (t/testing (str token-attrs)
      (let [file' (-> (setup-board)
                      (apply-token :copy "space.lg" token-attrs #(assoc % attr value))
                      (change-color :main)
                      (tho/propagate-component-changes :component))
            copy' (ths/get-shape file' :copy)]
        (t/is (= #{attr} (:touched copy')))
        (t/is (= "#fabada" (first-color file' :copy)))
        (t/is (= value (get copy' attr)))
        (t/is (= (d/index-by identity (constantly "space.lg") token-attrs)
                 (:applied-tokens copy')))))))

(t/deftest test-layout-token-on-main-still-reaches-the-copy
  (doseq [{:keys [token-attrs attr value]} (remove #(= :layout-item-margin (:attr %)) layout-cases)]
    (t/testing (str token-attrs)
      (let [file' (-> (setup-board)
                      (apply-token :main "space.lg" token-attrs #(assoc % attr value))
                      (tho/propagate-component-changes :component))
            copy' (ths/get-shape file' :copy)]
        (t/is (empty? (:touched copy')))
        (t/is (= value (get copy' attr)))
        (t/is (= (d/index-by identity (constantly "space.lg") token-attrs)
                 (:applied-tokens copy')))))))

(t/deftest test-reset-removes-the-layout-token-of-the-copy
  (doseq [{:keys [token-attrs attr value]} (remove #(= :layout-item-margin (:attr %)) layout-cases)]
    (t/testing (str token-attrs)
      (let [file  (-> (setup-board)
                      (apply-token :copy "space.lg" token-attrs #(assoc % attr value)))
            file' (tho/reset-overrides file (ths/get-shape file :copy))
            copy' (ths/get-shape file' :copy)]
        (t/is (empty? (:touched copy')))
        (t/is (= (get flex-params attr) (get copy' attr)))
        (t/is (empty? (:applied-tokens copy')))))))

(t/deftest test-raw-gap-detaches-the-token
  (let [file' (-> (setup-board)
                  (apply-token :main "space.lg" #{:row-gap :column-gap}
                               #(assoc % :layout-gap {:row-gap 24 :column-gap 24}))
                  (tho/change-shape :main #(assoc-in % [:layout-gap :column-gap] 33)))]
    (t/is (empty? (:applied-tokens (ths/get-shape file' :main))))))

;; ---- Text tokens

(def ^:private text-cases
  [{:token-attrs #{:typography}      :attrs {:font-size "24" :letter-spacing "2"}}
   {:token-attrs #{:text-case}       :attrs {:text-transform "uppercase"}}
   {:token-attrs #{:text-decoration} :attrs {:text-decoration "underline"}}
   {:token-attrs #{:font-size}       :attrs {:font-size "24"}}])

(t/deftest test-text-token-on-copy-survives-a-sync
  (doseq [{:keys [token-attrs attrs]} text-cases]
    (t/testing (str token-attrs)
      (let [file' (-> (setup-text)
                      (apply-token :copy-text "text.lg" token-attrs (set-text-attrs attrs))
                      ;; The sync only updates the content of the copy when the main one changes
                      (tho/change-shape :main-text (set-text-attrs {:line-height "2"}))
                      (tho/propagate-component-changes :component))]
        (doseq [[attr value] attrs]
          (t/is (= value (text-attr file' :copy-text attr))))
        (t/is (= (d/index-by identity (constantly "text.lg") token-attrs)
                 (:applied-tokens (ths/get-shape file' :copy-text))))))))

;; ---- Variants

(t/deftest test-switch-keeps-the-padding-token-of-the-copy
  (let [value {:p1 24 :p2 24 :p3 24 :p4 24}
        file' (-> (thf/sample-file :file1)
                  (thv/add-variant :v :c1 :m1 :c2 :m2
                                   {:variant1-params flex-params
                                    :variant2-params flex-params})
                  (thc/instantiate-component :c1 :copy)
                  (apply-token :copy "space.lg" #{:p1 :p2 :p3 :p4} #(assoc % :layout-padding value))
                  (tho/swap-component-in-shape :copy :c2 {:keep-touched? true
                                                          :new-shape-label :switched}))
        copy' (ths/get-shape file' :switched)]
    (t/is (= value (:layout-padding copy')))
    (t/is (= {:p1 "space.lg" :p2 "space.lg" :p3 "space.lg" :p4 "space.lg"}
             (:applied-tokens copy')))))
