;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.tokens.logic.token-remapping-test
  (:require
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.test-helpers.tokens :as ctht]
   [app.common.types.token :as cto]
   [app.common.types.tokens-lib :as ctob]
   [app.common.types.tokens-status :as ctos]
   [app.common.uuid :as uuid]
   [app.config :as cf]
   [app.main.data.workspace.tokens.library-edit :as dwtl]
   [app.main.data.workspace.tokens.remapping :as dwtr]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.state :as ths]
   [potok.v2.core :as ptk]))

(defn setup-file-with-tokens
  "Setup a test file with tokens and shapes that use those tokens"
  []
  (let [color-token {:id (cthi/new-id! :color-primary)
                     :name "color.primary"
                     :value "#FF0000"
                     :type :color}
        alias-token {:id (cthi/new-id! :color-secondary)
                     :name "color.secondary"
                     :value "{color.primary}"
                     :type :color}]
    (-> (ctht/sample-file-with-tokens
         :lib-fn #(-> %
                      (ctob/add-set (ctob/make-token-set :id (cthi/new-id! :set-a)
                                                         :name "Set A"))
                      (ctob/add-theme (ctob/make-token-theme :id (cthi/new-id! :theme-a)
                                                             :name "Theme A"
                                                             :sets #{"Set A"}))
                      (ctob/add-token (cthi/id :set-a)
                                      (ctob/make-token color-token))
                      (ctob/add-token (cthi/id :set-a)
                                      (ctob/make-token alias-token)))
         :status-fn #(ctos/set-tokens-status % #{(cthi/id :theme-a)} #{(cthi/id :set-a)}))
        (ctho/add-rect :rect-1)
        (ctho/add-rect :rect-2)
        ;; Apply the token to rect-1
        (ctht/apply-token-to-shape :rect-1 "color.primary" [:fill] [:fill] "#FF0000"))))

(t/deftest test-scan-token-value-references
  (t/testing "should extract token references from alias values"
    (let [token {:id (cthi/id :color-primary)
                 :name "color.secondary"
                 :value "{color.primary}"
                 :type :color}
          references (dwtr/scan-token-value-references token "color.primary")]

      (t/is (= 1 (count references)))
      (let [ref (first references)]
        (t/is (= :token-alias (:type ref)))
        (t/is (= (cthi/id :color-secondary) (:source-token-id ref)))
        (t/is (= "color.primary" (:referenced-token-name ref)))))))

(t/deftest test-scan-workspace-token-references
  (t/testing "should find applied token references"
    (let [file (setup-file-with-tokens)
          file-data (:data file)
          scan-results (dwtr/scan-workspace-token-references file-data "color.primary")]

      (t/is (= 1 (count (:applied-tokens scan-results))))
      (t/is (= 1 (count (:token-aliases scan-results))))
      (t/is (= 2 (:total-references scan-results)))

      ;; Check applied token reference
      (let [applied-ref (first (:applied-tokens scan-results))]
        (t/is (= :applied-token (:type applied-ref)))
        (t/is (= "color.primary" (:token-name applied-ref)))
        (t/is (= :fill (:attribute applied-ref))))

      ;; Check alias reference
      (let [alias-ref (first (:token-aliases scan-results))]
        (t/is (= :token-alias (:type alias-ref)))
        (t/is (= (cthi/id :color-secondary) (:source-token-id alias-ref)))
        (t/is (= "color.primary" (:referenced-token-name alias-ref)))))))

(t/deftest test-update-token-value-references
  (t/testing "should update token references in alias values"
    (let [old-value "{color.primary}"
          new-value (cto/update-token-value-references old-value "color.primary" "brand.primary")]
      (t/is (= "{brand.primary}" new-value))))

  (t/testing "should update multiple references"
    (let [old-value "calc({spacing.base} + {spacing.base})"
          new-value (cto/update-token-value-references old-value "spacing.base" "spacing.foundation")]
      (t/is (= "calc({spacing.foundation} + {spacing.foundation})" new-value))))

  (t/testing "should not update partial matches"
    (let [old-value "{color.primary.light}"
          new-value (cto/update-token-value-references old-value "color.primary" "brand.primary")]
      (t/is (= "{color.primary.light}" new-value)))))

(t/deftest test-count-token-references
  (t/testing "should count total references to a token"
    (let [file (setup-file-with-tokens)
          file-data (:data file)
          count (dwtr/count-token-references file-data ["color.primary"])]
      (t/is (= 2 count)))))

(t/deftest test-validate-token-remapping
  (t/testing "should validate remapping parameters"
    (t/testing "empty name should be invalid"
      (let [result (dwtr/validate-token-remapping "color.primary" "")]
        (t/is (false? (:valid? result)))
        (t/is (= :invalid-name (:error result)))))

    (t/testing "same name should be invalid"
      (let [result (dwtr/validate-token-remapping "color.primary" "color.primary")]
        (t/is (false? (:valid? result)))
        (t/is (= :no-change (:error result)))))

    (t/testing "valid new name should be valid"
      (let [result (dwtr/validate-token-remapping "color.primary" "brand.primary")]
        (t/is (true? (:valid? result)))))))

(t/deftest test-remap-keeps-applied-attributes-per-shape
  (t/testing "renaming a token only renames the attributes each shape already had"
    (let [stroke-token {:id (cthi/new-id! :sw-10)
                        :name "sw-10"
                        :value "10"
                        :type :stroke-width}
          file         (-> (ctht/sample-file-with-tokens
                            :lib-fn #(-> %
                                         (ctob/add-set (ctob/make-token-set :id (cthi/new-id! :set-a)
                                                                            :name "Set A"))
                                         (ctob/add-token (cthi/id :set-a)
                                                         (ctob/make-token stroke-token))))
                           (ctho/add-rect :top-rect)
                           (ctho/add-rect :all-rect)
                           (ctht/apply-token-to-shape :top-rect "sw-10"
                                                      [:stroke-width-top] [] nil)
                           (ctht/apply-token-to-shape :all-rect "sw-10"
                                                      cto/stroke-width-keys [] nil)
                           ;; The production flow renames the token first,
                           ;; then remaps the shapes that use it.
                           (update-in [:data :tokens-lib]
                                      ctob/update-token (cthi/id :set-a) (cthi/id :sw-10)
                                      #(assoc % :name "sw-big")))
          changes      (dwtr/build-remap-changes (:data file) "sw-10" "sw-big")
          file'        (cthf/apply-changes file changes)
          top-rect'    (cths/get-shape file' :top-rect)
          all-rect'    (cths/get-shape file' :all-rect)]

      (t/is (= {:stroke-width-top "sw-big"}
               (:applied-tokens top-rect')))
      (t/is (= (zipmap cto/stroke-width-keys (repeat "sw-big"))
               (:applied-tokens all-rect'))))))

(defn- setup-file-with-component-copy-and-token
  "Create a file containing a component, an instance copy of it, and a single
   `color.primary` token already applied to both the main and the copy shape.
   Mirrors the in-app state right after a user applies a token to a main and
   component sync has propagated the applied-tokens map to the copy."
  []
  (let [color-primary   {:id (cthi/new-id! :color-primary)
                         :name "color.primary"
                         :value "#FF0000"
                         :type :color}
        color-secondary {:id (cthi/new-id! :color-secondary)
                         :name "color.secondary"
                         :value "#00FF00"
                         :type :color}]
    (-> (ctht/sample-file-with-tokens
         :lib-fn #(-> %
                      (ctob/add-set (ctob/make-token-set :id (cthi/new-id! :set-a)
                                                         :name "Set A"))
                      (ctob/add-theme (ctob/make-token-theme :id (cthi/new-id! :theme-a)
                                                             :name "Theme A"
                                                             :sets #{"Set A"}))
                      (ctob/add-token (cthi/id :set-a)
                                      (ctob/make-token color-primary))
                      (ctob/add-token (cthi/id :set-a)
                                      (ctob/make-token color-secondary)))
         :status-fn #(ctos/set-tokens-status % #{(cthi/id :theme-a)} #{(cthi/id :set-a)}))
        (ctho/add-simple-component-with-copy :component1
                                             :main-root
                                             :main-child
                                             :copy-root
                                             :copy-root-params {:children-labels [:copy-child]})
        (ctht/apply-token-to-shape :main-child "color.primary" [:fill] [:fill] "#FF0000")
        (ctht/apply-token-to-shape :copy-child "color.primary" [:fill] [:fill] "#FF0000"))))

(t/deftest test-remap-tokens-finds-both-main-and-copy
  (t/testing "scan should find applied-token references on both main and copy shapes"
    (let [file         (setup-file-with-component-copy-and-token)
          scan-results (dwtr/scan-workspace-token-references (:data file) "color.primary")
          shape-ids    (set (map :shape-id (:applied-tokens scan-results)))]
      (t/is (= 2 (count (:applied-tokens scan-results))))
      (t/is (contains? shape-ids (cthi/id :main-child)))
      (t/is (contains? shape-ids (cthi/id :copy-child))))))

(t/deftest test-remap-tokens-does-not-touch-copy
  (t/testing "renaming a token must not flip the copy's sync group to :touched"
    (let [;; The production flow first renames the token in the tokens-lib,
          ;; then dispatches remap-tokens to update applied-token references
          ;; on shapes. Mirror that order here.
          file        (-> (setup-file-with-component-copy-and-token)
                          (update-in [:data :tokens-lib]
                                     (fn [lib]
                                       (ctob/update-token lib
                                                          (cthi/id :set-a)
                                                          (cthi/id :color-primary)
                                                          #(assoc % :name "colors.primary")))))
          changes     (dwtr/build-remap-changes (:data file)
                                                "color.primary"
                                                "colors.primary")
          file'       (cthf/apply-changes file changes)
          main-child' (cths/get-shape file' :main-child)
          copy-child' (cths/get-shape file' :copy-child)]

      (t/is (= "colors.primary" (get-in main-child' [:applied-tokens :fill])))
      (t/is (= "colors.primary" (get-in copy-child' [:applied-tokens :fill])))

      ;; If the rename marks :fill-group as touched on the copy, future
      ;; main→copy propagation will skip it — that is the #9495 regression.
      (t/is (not (contains? (set (:touched copy-child')) :fill-group))))))

(t/deftest test-remap-preserves-copy-sync-of-later-token-apply
  (t/testing "End-to-end #9495 scenario: after a token group rename + REMAP,
              applying a new token to the main must still propagate to the copy."
    (let [;; 1. Build file with two tokens, a component, and color.primary
          ;;    already applied to both main-child and copy-child.
          file (setup-file-with-component-copy-and-token)

          ;; 2. Rename the token group: color.primary -> colors.primary,
          ;;    color.secondary -> colors.secondary (mimics user editing the
          ;;    group name in the tokens panel).
          file (update-in file [:data :tokens-lib]
                          (fn [lib]
                            (-> lib
                                (ctob/update-token (cthi/id :set-a) (cthi/id :color-primary)
                                                   #(assoc % :name "colors.primary"))
                                (ctob/update-token (cthi/id :set-a) (cthi/id :color-secondary)
                                                   #(assoc % :name "colors.secondary")))))

          ;; 3. REMAP runs to update applied-token names on shapes.
          file (cthf/apply-changes
                file
                (dwtr/build-remap-changes (:data file)
                                          "color.primary"
                                          "colors.primary"))

          ;; 4. User then applies colors.secondary to the main (Step 7).
          file (ctht/apply-token-to-shape file :main-child "colors.secondary"
                                          [:fill] [:fill] "#00FF00")

          ;; 5. Component sync propagates the main's change to the copy.
          file (ctho/propagate-component-changes file :component1)

          copy-child' (cths/get-shape file :copy-child)]

      ;; Step 8 of the issue: the copy must reflect the newly applied token.
      ;; Pre-fix, REMAP marks :fill-group as touched on the copy, so the
      ;; subsequent sync silently skips :applied-tokens and the copy is left
      ;; pointing at colors.primary.
      (t/is (= "colors.secondary" (get-in copy-child' [:applied-tokens :fill]))))))

(defn- setup-file-with-themes
  "The token `background` in a light and a dark set, both active, applied to
  a rectangle that shows the dark value. The other set, `:other`, is not
  active and has both the old and the new name."
  []
  (-> (ctht/sample-file-with-tokens
       :lib-fn #(-> %
                    (ctob/add-set (ctob/make-token-set :id (cthi/new-id! :light) :name "light"))
                    (ctob/add-set (ctob/make-token-set :id (cthi/new-id! :dark) :name "dark"))
                    (ctob/add-set (ctob/make-token-set :id (cthi/new-id! :other) :name "other"))
                    (ctob/add-token (cthi/id :light) (ctob/make-token :id (cthi/new-id! :background)
                                                                      :name "background"
                                                                      :type :color
                                                                      :value "#ffffff"))
                    (ctob/add-token (cthi/id :dark) (ctob/make-token :name "background"
                                                                     :type :color
                                                                     :value "#222222"))
                    (ctob/add-token (cthi/id :other) (ctob/make-token :name "background"
                                                                      :type :color
                                                                      :value "#333333"))
                    (ctob/add-token (cthi/id :other) (ctob/make-token :name "surface"
                                                                      :type :color
                                                                      :value "#444444")))
       :status-fn #(ctos/set-tokens-status % #{} #{(cthi/id :light) (cthi/id :dark)}))
      (ctho/add-rect :rect-1)
      (ctht/apply-token-to-shape :rect-1 "background" [:fill] [:fill] "#222222")))

(defn- rename-background
  "Renames `background` of the light set to `surface` with its references, as
  the token form does, and returns the resulting file."
  []
  (let [file       (setup-file-with-themes)
        store      (ths/setup-store file)
        undo-group (uuid/next)]
    (ptk/emit! store
               (dwtl/update-token (cthi/id :light) (cthi/id :background) {:name "surface"} :undo-group undo-group)
               (dwtr/remap-tokens "background" "surface"
                                  :undo-group undo-group
                                  :scope :all
                                  :set-id (cthi/id :light)))
    (get-in @store [:files (:id file)])))

(defn- check-renamed-background
  [file]
  (let [token (fn [set-name token-name]
                (:value (ctob/get-token-by-name (ctht/get-tokens-lib file) set-name token-name)))]
    (t/is (= "surface" (get-in (cths/get-shape file :rect-1) [:applied-tokens :fill])))
    (t/is (= "#ffffff" (token "light" "surface")))
    (t/is (= "#222222" (token "dark" "surface")) "the dark set keeps giving its value")
    (t/is (nil? (token "dark" "background")))
    (t/testing "a set with both names keeps its tokens"
      (t/is (= "#333333" (token "other" "background")))
      (t/is (= "#444444" (token "other" "surface"))))))

(t/deftest remap-renames-the-token-in-every-set
  (check-renamed-background
   (with-redefs [cf/flags (disj cf/flags :tokenscript)]
     (rename-background))))

(t/deftest remap-renames-the-token-in-every-set-with-tokenscript
  (check-renamed-background
   (with-redefs [cf/flags (conj cf/flags :tokenscript)]
     (rename-background))))
