;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns common-tests.logic.comp-reset-override-test
  "The overrides of a copy are listed one by one, and each one can be reset
  without the others."
  (:require
   [app.common.data :as d]
   [app.common.files.changes-builder :as pcb]
   [app.common.files.validate :as cfv]
   [app.common.geom.point :as gpt]
   [app.common.geom.shapes :as gsh]
   [app.common.logic.libraries :as cll]
   [app.common.test-helpers.components :as thc]
   [app.common.test-helpers.compositions :as tho]
   [app.common.test-helpers.files :as thf]
   [app.common.test-helpers.ids-map :as thi]
   [app.common.test-helpers.shapes :as ths]
   [app.common.types.container :as ctn]
   [app.common.types.modifiers :as ctm]
   [app.common.types.text :as txt]
   [app.common.types.token :as cto]
   [clojure.test :as t]))

(t/use-fixtures :each thi/test-fixture)

(defn- overrides
  "The overrides of the copy `label`: the name of each shape and its group."
  [file label]
  (let [objects (:objects (thf/current-page file))]
    (mapv (fn [{:keys [shape-id group]}] [(:name (get objects shape-id)) group])
          (ctn/get-copy-overrides objects (thi/id label)))))

(defn- reset
  "`file` with one override reset. Checks that the file is valid and that
   the undo restores it."
  [file label group]
  (let [container (ctn/make-container (thf/current-page file) :page)
        changes   (cll/generate-reset-override (pcb/empty-changes) file {(:id file) file} container
                                               (thi/id label) group)
        file'     (thf/apply-changes file changes)]
    (t/is (nil? (cfv/validate-file file' {(:id file) file'})))
    (t/is (= (get-in file [:data :pages-index])
             (get-in (thf/apply-undo-changes file' changes) [:data :pages-index])))
    file'))

(defn- shape-of [file label] (ths/get-shape file label))
(defn- fill-color [file label] (-> (shape-of file label) :fills first :fill-color))
(defn- filled [color] #(assoc % :fills (ths/sample-fills-color :fill-color color)))

(defn- with-token
  [attrs token-name]
  #(cto/apply-token-to-shape {:shape % :token {:name token-name} :attributes attrs}))

(defn- text-attrs
  [attrs]
  #(txt/update-text-content % txt/is-content-node? d/txt-merge attrs))

(defn- text-attr
  [file label attr]
  (->> (:content (shape-of file label)) (txt/node-seq txt/is-text-node?) (some attr)))

(defn- resized
  [width height]
  (fn [shape]
    (gsh/transform-shape shape (ctm/change-size shape width height))))

(defn- setup
  "Component Card, a flex board with an Icon copy, a board with a box in it
   and a label; and a copy of Card."
  []
  (-> (thf/sample-file :file1)
      (tho/add-simple-component :icon :icon-main :icon-child :root-params {:name "Icon"})
      (tho/add-simple-component :other-icon :other-main :other-child :root-params {:name "Other icon"})
      (tho/add-frame :main :name "Card" :x 1000 :y 1000 :width 200 :height 200
                     :layout :flex :layout-flex-dir :row
                     :layout-gap {:row-gap 4 :column-gap 4} :layout-gap-type :multiple)
      (thc/instantiate-component :icon :main-icon :parent-label :main)
      (ths/add-sample-shape :board {:type :frame :name "Board" :parent-label :main
                                    :x 1100 :y 1000 :width 80 :height 80})
      (ths/add-sample-shape :box {:type :rect :name "Box" :parent-label :board
                                  :x 1110 :y 1010 :width 20 :height 20})
      (ths/add-sample-shape :label {:type :text :name "Label" :parent-label :main
                                    :content (txt/change-text nil "Ok")})
      (tho/change-shape :box (filled "#111111"))
      (thc/make-component :card :main)
      (thc/instantiate-component :card :copy
                                 :children-labels [:copy-icon :copy-board :copy-label])
      (as-> file
            (do (thi/set-id! :copy-box (first (:shapes (shape-of file :copy-board))))
                file))))

(t/deftest a-copy-without-changes-lists-no-overrides
  (t/is (= [] (overrides (setup) :copy))))

(t/deftest the-overrides-are-listed-by-layer
  (let [file (-> (setup)
                 (tho/change-shape :copy (comp #(assoc % :opacity 0.5) (filled "#ff0000")))
                 (tho/change-shape :copy-box #(assoc % :hidden true))
                 (tho/change-shape :copy-label (text-attrs {:font-size "30"})))]
    (t/is (= #{["Card" :fill-group] ["Card" :layer-effects-group] ["Box" :visibility-group]
               ["Label" :text-content-size]}
             (set (overrides file :copy))))
    (t/is (= 4 (count (overrides file :copy))))))

(t/deftest what-the-copy-root-does-not-inherit-is-not-listed
  (let [file (tho/change-shape (setup) :copy #(assoc % :layout-item-margin {:m1 1 :m2 1 :m3 1 :m4 1}))]
    (t/is (= #{:layout-item-margin} (:touched (shape-of file :copy))))
    (t/is (= [] (overrides file :copy)))))

(t/deftest reset-of-a-fill-leaves-the-other-overrides
  (let [file (-> (setup)
                 (tho/change-shape :copy-box (comp #(assoc % :opacity 0.5) (filled "#ff0000")))
                 (tho/change-shape :copy-icon (filled "#00ff00"))
                 (reset :copy-box :fill-group))]
    (t/is (= "#111111" (fill-color file :copy-box)))
    (t/is (= 0.5 (:opacity (shape-of file :copy-box))))
    (t/is (= #{:layer-effects-group} (:touched (shape-of file :copy-box))))
    (t/is (= "#00ff00" (fill-color file :copy-icon)))))

(t/deftest a-reset-property-follows-the-main-again
  (let [file (-> (setup)
                 (tho/change-shape :copy-box (filled "#ff0000"))
                 (reset :copy-box :fill-group)
                 (tho/change-shape :box (filled "#222222"))
                 (tho/propagate-component-changes :card))]
    (t/is (= "#222222" (fill-color file :copy-box)))))

(t/deftest reset-brings-back-the-token-of-the-main
  (let [file (-> (setup)
                 (tho/change-shape :box (with-token #{:fill} "color.main"))
                 (tho/propagate-component-changes :card)
                 (tho/change-shape :copy-box (comp (filled "#ff0000") (with-token #{:fill} "color.own")))
                 (tho/change-shape :copy-box (with-token #{:opacity} "opacity.own"))
                 (reset :copy-box :fill-group))]
    (t/is (= {:fill "color.main" :opacity "opacity.own"} (:applied-tokens (shape-of file :copy-box))))))

(t/deftest reset-removes-a-token-the-main-does-not-apply
  (let [file (-> (setup)
                 (tho/change-shape :copy (with-token #{:column-gap :row-gap} "space.lg"))
                 (tho/change-shape :copy #(assoc % :layout-gap {:row-gap 24 :column-gap 24}))
                 (reset :copy :layout-gap))]
    (t/is (= {:row-gap 4 :column-gap 4} (:layout-gap (shape-of file :copy))))
    (t/is (empty? (:applied-tokens (shape-of file :copy))))
    (t/is (empty? (:touched (shape-of file :copy))))))

(t/deftest reset-of-the-letters-keeps-the-style
  (let [file (-> (setup)
                 (tho/change-shape :copy-label #(update % :content txt/change-text "Save"))
                 (tho/change-shape :copy-label (text-attrs {:font-size "30"}))
                 (reset :copy-label :text-content-text))]
    (t/is (= "Ok" (txt/content->text (:content (shape-of file :copy-label)))))
    (t/is (= "30" (text-attr file :copy-label :font-size)))
    (t/is (= #{:content-group :text-content-size} (:touched (shape-of file :copy-label))))))

(t/deftest reset-of-a-text-style-keeps-the-letters
  (let [file (-> (setup)
                 (tho/change-shape :label (comp (text-attrs {:font-size "20"}) (with-token #{:font-size} "size.main")))
                 (tho/propagate-component-changes :card)
                 (tho/change-shape :copy-label #(update % :content txt/change-text "Save"))
                 (tho/change-shape :copy-label (comp (text-attrs {:font-size "30"})
                                                     (with-token #{:font-size} "size.own")))
                 (reset :copy-label :text-content-size))]
    (t/is (= "Save" (txt/content->text (:content (shape-of file :copy-label)))))
    (t/is (= "20" (text-attr file :copy-label :font-size)))
    (t/is (= {:font-size "size.main"} (:applied-tokens (shape-of file :copy-label))))
    (t/is (= #{:content-group :text-content-text} (:touched (shape-of file :copy-label))))))

(t/deftest reset-of-the-last-text-override-frees-the-content
  (let [file (-> (setup)
                 (tho/change-shape :copy-label (text-attrs {:font-size "30"}))
                 (reset :copy-label :text-content-size))]
    (t/is (empty? (:touched (shape-of file :copy-label))))))

(t/deftest reset-of-the-whole-content-of-a-text
  (let [file (-> (setup)
                 (tho/change-shape :copy-label #(update % :content txt/change-text "Save"))
                 (tho/change-shape :copy-label (text-attrs {:font-size "30"}))
                 (reset :copy-label :content-group))]
    (t/is (= "Ok" (txt/content->text (:content (shape-of file :copy-label)))))
    (t/is (not= "30" (text-attr file :copy-label :font-size)))
    (t/is (empty? (:touched (shape-of file :copy-label))))))

(t/deftest reset-of-a-layout-item-value
  (let [margin {:m1 8 :m2 8 :m3 8 :m4 8}
        file   (-> (setup)
                   (tho/change-shape :board (comp #(assoc % :layout-item-margin margin)
                                                  (with-token #{:m1 :m2 :m3 :m4} "space.main")))
                   (tho/propagate-component-changes :card)
                   (tho/change-shape :copy-board #(assoc % :layout-item-margin {:m1 1 :m2 1 :m3 1 :m4 1}))
                   (reset :copy-board :layout-item-margin))
        board  (shape-of file :copy-board)]
    (t/is (= margin (:layout-item-margin board)))
    (t/is (= "space.main" (get-in board [:applied-tokens :m1])))
    (t/is (empty? (:touched board)))))

(t/deftest reset-of-the-size-of-a-board-resizes-its-children-back
  (let [file  (-> (setup)
                  (tho/change-shape :box #(assoc % :constraints-h :leftright))
                  (tho/propagate-component-changes :card)
                  (tho/change-shape :copy-board (resized 160 80)))
        file' (reset file :copy-board :geometry-group)]
    (t/is (= 160.0 (double (:width (shape-of file :copy-board)))))
    (t/is (= 80 (:width (shape-of file' :copy-board))))
    (t/is (= 20 (:width (shape-of file' :copy-box))))
    (t/is (empty? (:touched (shape-of file' :copy-board))))))

(t/deftest reset-leaves-the-place-a-layout-gave
  ;; the copy has its own gap, so its layout moved the board and its box
  (let [moved #(gsh/move % (gpt/point 50 0))
        file  (-> (setup)
                  (tho/change-shape :copy #(assoc % :layout-gap {:row-gap 54 :column-gap 54}))
                  (tho/change-shape :copy-board moved {:ignore-touched true})
                  (tho/change-shape :copy-box moved {:ignore-touched true})
                  (tho/change-shape :copy-box (filled "#ff0000")))
        file' (reset file :copy-box :fill-group)
        own   (tho/change-shape file :copy-box #(gsh/move % (gpt/point 7 7)))
        own'  (reset own :copy-box :geometry-group)]
    (t/is (= (:selrect (shape-of file :copy-box)) (:selrect (shape-of file' :copy-box))))
    (t/is (gpt/close? (first (:points (shape-of file :copy-box))) (first (:points (shape-of own' :copy-box)))))
    (t/is (= #{:fill-group} (:touched (shape-of own' :copy-box))))))

(t/deftest reset-of-a-nested-copy-takes-the-value-of-the-outer-main
  ;; the outer main gives its icon a color its component does not have
  (let [file (-> (setup)
                 (tho/change-shape :main-icon (filled "#123456"))
                 (tho/propagate-component-changes :card)
                 (tho/change-shape :copy-icon (filled "#ff0000"))
                 (reset :copy-icon :fill-group))]
    (t/is (= "#123456" (fill-color file :copy-icon)))))

(t/deftest reset-of-a-swap-brings-the-component-back
  (let [file  (-> (setup)
                  (tho/swap-component-in-shape :copy-icon :other-icon :new-shape-label :copy-other))]
    (t/is (= [["Other icon" :swap-group]] (overrides file :copy)))
    (let [file' (reset file :copy-other :swap-group)]
      (t/is (= (thi/id :icon) (:component-id (shape-of file' :copy-other))))
      (t/is (= [] (overrides file' :copy))))))

(t/deftest reset-of-a-property-of-a-swapped-copy-takes-its-own-component
  (let [file (-> (setup)
                 (tho/change-shape :other-main (filled "#abcdef"))
                 (tho/swap-component-in-shape :copy-icon :other-icon :new-shape-label :copy-other)
                 (tho/change-shape :copy-other (filled "#ff0000"))
                 (reset :copy-other :fill-group))]
    (t/is (= "#abcdef" (fill-color file :copy-other)))
    (t/is (= #{:swap-group} (:touched (shape-of file :copy-other))))))
