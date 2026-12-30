;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.comp-token-overrides-test
  "A token applied to a copy is an override, as a raw value is."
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
   [app.common.types.container :as ctn]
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

;; ---- Layout item tokens
;;
;; The layout item values pass from a layout to its children, so the ones of
;; a component root stay in the main, and those of its children in any other
;; parent too. Their tokens go where the values go.

(defn- setup-layout-child
  "A copy of a component whose root, a layout or not, holds `:main-child`."
  [root-params]
  (tho/add-simple-component-with-copy (thf/sample-file :file1)
                                      :component :main :main-child :copy
                                      :main-root-params root-params
                                      :main-child-params {:type :frame}
                                      :copy-root-params {:children-labels [:copy-child]}))

(defn- update-main
  "`file` with the overrides of the copy `label` pushed to its main."
  [file label]
  (let [container (ctn/make-container (thf/current-page file) :page)]
    (thf/apply-changes file
                       (-> (pcb/empty-changes)
                           (pcb/with-container container)
                           (cll/generate-sync-shape-inverse {(:id file) file} container
                                                            (thi/id label))))))

(defn- apply-min-width
  [file label]
  (apply-token file label "size.min" #{:layout-item-min-w} #(assoc % :layout-item-min-w 200)))

(defn- min-width
  "The minimum width of a shape and the name of its token."
  [file label]
  (let [shape (ths/get-shape file label)]
    [(:layout-item-min-w shape) (get-in shape [:applied-tokens :layout-item-min-w])]))

(t/deftest test-unmarked-margin-token-on-copy-root-survives-a-sync
  (let [value  {:m1 30 :m2 30 :m3 30 :m4 30}
        tokens {:m1 "space.lg" :m2 "space.lg" :m3 "space.lg" :m4 "space.lg"}
        file'  (-> (setup-board)
                   ;; older files hold the token without its override
                   (tho/change-shape :copy
                                     #(assoc % :layout-item-margin value :applied-tokens tokens)
                                     {:ignore-touched true})
                   (change-color :main)
                   (tho/propagate-component-changes :component))
        copy'  (ths/get-shape file' :copy)]
    (t/is (= "#fabada" (first-color file' :copy)))
    (t/is (= value (:layout-item-margin copy')))
    (t/is (= tokens (:applied-tokens copy')))))

(t/deftest test-min-width-token-of-the-main-root-stays-in-the-main
  (let [file' (-> (setup-board)
                  (apply-min-width :main)
                  (tho/propagate-component-changes :component))]
    (t/is (= [200 "size.min"] (min-width file' :main)))
    (t/is (= [nil nil] (min-width file' :copy)))))

(t/deftest test-min-width-token-of-a-layout-child-reaches-the-copy
  (let [file' (-> (setup-layout-child flex-params)
                  (apply-min-width :main-child)
                  (tho/propagate-component-changes :component))]
    (t/is (= [200 "size.min"] (min-width file' :copy-child)))))

(t/deftest test-min-width-token-out-of-a-layout-stays-in-the-main
  (let [file' (-> (setup-layout-child {})
                  (apply-min-width :main-child)
                  (tho/propagate-component-changes :component))]
    (t/is (= [nil nil] (min-width file' :copy-child)))))

(t/deftest test-update-main-leaves-the-margin-token-of-the-copy-root
  (let [value {:m1 24 :m2 24 :m3 24 :m4 24}
        file' (-> (setup-board)
                  (apply-token :copy "space.lg" #{:m1 :m2 :m3 :m4} #(assoc % :layout-item-margin value))
                  (update-main :copy))
        main' (ths/get-shape file' :main)
        copy' (ths/get-shape file' :copy)]
    (t/is (nil? (:layout-item-margin main')))
    (t/is (empty? (:applied-tokens main')))
    (t/is (= value (:layout-item-margin copy')))
    (t/is (= "space.lg" (get-in copy' [:applied-tokens :m1])))))

(t/deftest test-reset-of-a-nested-copy-brings-back-its-layout-item-token
  (let [file  (-> (thf/sample-file :file1)
                  (tho/add-simple-component :icon :icon-main :icon-child)
                  (tho/add-frame :main flex-params)
                  (thc/instantiate-component :icon :main-icon :parent-label :main)
                  (apply-min-width :main-icon)
                  (thc/make-component :component :main)
                  (thc/instantiate-component :component :copy :children-labels [:copy-icon])
                  (tho/change-shape :copy-icon #(assoc % :layout-item-min-w 50)))
        file' (tho/reset-overrides file (ths/get-shape file :copy-icon))]
    (t/is (= [50 nil] (min-width file :copy-icon)))
    (t/is (= [200 "size.min"] (min-width file' :copy-icon)))))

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

(defn- applied-tokens
  [file label]
  (:applied-tokens (ths/get-shape file label)))

(t/deftest test-text-case-token-on-main-reaches-the-copy
  (let [file' (-> (setup-text)
                  (apply-token :main-text "case.upper" #{:text-case}
                               (set-text-attrs {:text-transform "uppercase"}))
                  (tho/propagate-component-changes :component))]
    (t/is (= "uppercase" (text-attr file' :copy-text :text-transform)))
    (t/is (= {:text-case "case.upper"} (applied-tokens file' :copy-text)))))

(t/deftest test-text-decoration-token-on-main-reaches-the-copy
  (let [file' (-> (setup-text)
                  (apply-token :main-text "text.underline" #{:text-decoration}
                               (set-text-attrs {:text-decoration "underline"}))
                  (tho/propagate-component-changes :component))]
    (t/is (= "underline" (text-attr file' :copy-text :text-decoration)))
    (t/is (= {:text-decoration "text.underline"} (applied-tokens file' :copy-text)))))

(t/deftest test-raw-text-case-on-copy-takes-no-token-from-the-main
  (let [file' (-> (setup-text)
                  (tho/change-shape :copy-text (set-text-attrs {:text-transform "lowercase"}))
                  (apply-token :main-text "case.upper" #{:text-case}
                               (set-text-attrs {:text-transform "uppercase"}))
                  (tho/propagate-component-changes :component))]
    (t/is (= "lowercase" (text-attr file' :copy-text :text-transform)))
    (t/is (empty? (applied-tokens file' :copy-text)))))

(t/deftest test-update-main-pushes-the-text-case-token-of-the-copy
  (let [file' (-> (setup-text)
                  (apply-token :copy-text "case.upper" #{:text-case}
                               (set-text-attrs {:text-transform "uppercase"}))
                  (update-main :copy))]
    (t/is (= "uppercase" (text-attr file' :main-text :text-transform)))
    (t/is (= {:text-case "case.upper"} (applied-tokens file' :main-text)))))

(t/deftest test-update-main-pushes-the-font-size-token-of-the-copy
  (let [file' (-> (setup-text)
                  (apply-token :copy-text "size.lg" #{:font-size} (set-text-attrs {:font-size "24"}))
                  (update-main :copy))]
    (t/is (= "24" (text-attr file' :main-text :font-size)))
    (t/is (= {:font-size "size.lg"} (applied-tokens file' :main-text)))))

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

(defn- setup-text-variants
  "Two variants with the text `:text1` and `:text2`, both with the token
   `token-name`, and `:copy` of the first one with its text `:copy-text`."
  [token-name token-attrs attrs]
  (-> (thf/sample-file :file1)
      (thv/add-variant-with-text :v :c1 :m1 :c2 :m2 :text1 :text2 "Save" "Save"
                                 {:text1-params {:name "Label"} :text2-params {:name "Label"}})
      (apply-token :text1 token-name token-attrs (set-text-attrs attrs))
      (apply-token :text2 token-name token-attrs (set-text-attrs attrs))
      (thc/instantiate-component :c1 :copy :children-labels [:copy-text])))

(defn- type-text-attrs
  "Sets styles by hand in the text `label`, which detaches their tokens."
  [file label attrs]
  (let [page (thf/current-page file)]
    (thf/apply-changes file
                       (cls/generate-update-shapes (pcb/empty-changes nil (:id page))
                                                   #{(thi/id label)}
                                                   (set-text-attrs attrs)
                                                   (:objects page) {}))))

(defn- switch-and-sync
  "Switches `:copy` to the second variant and syncs it with the variant, as
   the workspace does after a switch. The new text is `:switched-text`."
  [file]
  (let [file (tho/swap-component-in-shape file :copy :c2 {:keep-touched? true :new-shape-label :switched})]
    (thi/set-id! :switched-text (first (:shapes (ths/get-shape file :switched))))
    (-> file
        (tho/change-shape :m2 #(assoc % :opacity 0.5))
        (tho/propagate-component-changes :c2))))

(def ^:private ink (ths/sample-fills-color :fill-color "#111111"))
(def ^:private red (ths/sample-fills-color :fill-color "#ff0000"))

(defn- text-color
  [file label]
  (:fill-color (first (text-attr file label :fills))))

(t/deftest test-switch-keeps-the-raw-color-of-the-copy-without-the-token-of-the-main
  (let [file' (-> (setup-text-variants "color.ink" #{:fill} {:fills ink})
                  (type-text-attrs :copy-text {:fills red})
                  (switch-and-sync))]
    (t/is (= "#ff0000" (text-color file' :switched-text)))
    (t/is (empty? (applied-tokens file' :switched-text)))))

(t/deftest test-switch-keeps-the-color-token-of-the-copy
  (let [file' (-> (setup-text-variants "color.ink" #{:fill} {:fills ink})
                  (apply-token :copy-text "color.red" #{:fill} (set-text-attrs {:fills red}))
                  (switch-and-sync))]
    (t/is (= "#ff0000" (text-color file' :switched-text)))
    (t/is (= {:fill "color.red"} (applied-tokens file' :switched-text)))))

(t/deftest test-switch-leaves-the-color-token-of-a-copy-with-its-own-size
  (let [file' (-> (setup-text-variants "color.ink" #{:fill} {:fills ink})
                  (type-text-attrs :copy-text {:font-size "28"})
                  (switch-and-sync))]
    (t/is (= "28" (text-attr file' :switched-text :font-size)))
    (t/is (= "#111111" (text-color file' :switched-text)))
    (t/is (= {:fill "color.ink"} (applied-tokens file' :switched-text)))))

(t/deftest test-switch-keeps-the-raw-size-of-the-copy-without-the-typography-token-of-the-main
  (let [file' (-> (setup-text-variants "text.md" #{:typography} {:font-size "14" :line-height "1.2"})
                  (type-text-attrs :copy-text {:font-size "28"})
                  (switch-and-sync))]
    (t/is (= "28" (text-attr file' :switched-text :font-size)))
    (t/is (= "1.2" (text-attr file' :switched-text :line-height)))
    (t/is (empty? (applied-tokens file' :switched-text)))))

(t/deftest test-switch-keeps-the-typography-token-of-the-copy
  (let [file'  (-> (setup-text-variants "size.md" #{:font-size} {:font-size "14"})
                   (tho/change-shape :copy-text #(cto/unapply-tokens-from-shape % #{:font-size}))
                   (apply-token :copy-text "text.lg" #{:typography}
                                (set-text-attrs {:font-size "28" :line-height "1.2"}))
                   (switch-and-sync))
        file'' (-> file'
                   (tho/change-shape :text2 (set-text-attrs {:letter-spacing "3"}))
                   (tho/propagate-component-changes :c2))]
    (t/is (= "28" (text-attr file' :switched-text :font-size)))
    (t/is (= {:typography "text.lg"} (applied-tokens file' :switched-text)))
    ;; the token sets every style of a typography, equal ones too
    (t/is (= {:typography "text.lg"} (applied-tokens file'' :switched-text)))
    (t/is (not= "3" (text-attr file'' :switched-text :letter-spacing)))))

(t/deftest test-switch-keeps-the-text-decoration-token-of-the-copy
  (let [file' (-> (setup-text-variants "color.ink" #{:fill} {:fills ink})
                  (apply-token :copy-text "text.underline" #{:text-decoration}
                               (set-text-attrs {:text-decoration "underline"}))
                  (switch-and-sync))]
    (t/is (= "underline" (text-attr file' :switched-text :text-decoration)))
    (t/is (= {:text-decoration "text.underline" :fill "color.ink"}
             (applied-tokens file' :switched-text)))))

(t/deftest test-switch-drops-a-typography-token-the-copy-keeps-in-part
  (let [file' (-> (setup-text-variants "color.ink" #{:fill} {:fills ink})
                  (tho/change-shape :text2 (set-text-attrs {:font-size "20"}))
                  (apply-token :copy-text "text.lg" #{:typography}
                               (set-text-attrs {:font-size "28" :line-height "2"}))
                  (switch-and-sync))]
    ;; the variants differ in the size, so it is the new one's
    (t/is (= "20" (text-attr file' :switched-text :font-size)))
    (t/is (= "2" (text-attr file' :switched-text :line-height)))
    (t/is (= {:fill "color.ink"} (applied-tokens file' :switched-text)))))

(t/deftest test-raw-size-on-copy-takes-no-typography-token-from-the-main
  (let [file' (-> (setup-text)
                  (tho/change-shape :copy-text (set-text-attrs {:font-size "28"}))
                  (apply-token :main-text "text.md" #{:typography}
                               (set-text-attrs {:font-size "14" :line-height "2"}))
                  (tho/propagate-component-changes :component))]
    (t/is (= "28" (text-attr file' :copy-text :font-size)))
    (t/is (= "2" (text-attr file' :copy-text :line-height)))
    (t/is (empty? (applied-tokens file' :copy-text)))))
