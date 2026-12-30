;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.logic.wasm-modifiers-noise-test
  "The renderer calculates in 32-bit floats, so a layout calculated again
   without changes comes back with sizes like 29.000002. Those must not be
   written as changes; real ones, and the edits of the user, must."
  (:require
   [app.common.geom.matrix :as gmt]
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.types.modifiers :as ctm]
   [app.main.data.workspace.modifiers :as dwm]
   [app.render-wasm.api :as wasm.api]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.state :as ths]
   [frontend-tests.helpers.wasm :as thw]))

(t/use-fixtures :each
  {:before (fn []
             (cthi/reset-idmap!)
             (thw/setup-wasm-mocks!))
   :after  (fn []
             (thw/teardown-wasm-mocks!))})

(defn- run-engine-result
  "Applies a reflow whose result is `mtx` for a shape at `x`, and calls
   `check` with the shape before and after."
  [done x options mtx check]
  (let [file  (-> (cthf/sample-file :file1)
                  (ctho/add-rect :rect1 :x x :y 0 :width 42 :height 29))
        store (ths/setup-store file)
        rect  (cths/get-shape file :rect1)]
    ;; Restored by `thw/teardown-wasm-mocks!`
    (set! wasm.api/propagate-modifiers (fn [_ _ _] [[(:id rect) mtx]]))
    (ths/run-store
     store done
     [(dwm/apply-wasm-modifiers
       (dwm/create-modif-tree [(:id rect)] (ctm/reflow-modifiers)) options)]
     (fn [state]
       (check rect (cths/get-shape (ths/get-file-from-state state) :rect1))))))

(t/deftest derived-noise-is-not-written
  (t/async
    done
    (run-engine-result
     done 800 {:derived? true :ignore-touched true}
     (gmt/matrix 0.99999997 0 0 1.00000007 0.00001 0)
     (fn [before after]
       (t/is (= (:selrect before) (:selrect after)))
       (t/is (= (:points before) (:points after)))))))

(t/deftest derived-noise-grows-with-the-distance-to-the-origin
  (t/async
    done
    (run-engine-result
     done 40000 {:derived? true :ignore-touched true}
     (gmt/matrix 1 0 0 1 0.004 0)
     (fn [before after]
       (t/is (= (:selrect before) (:selrect after)))))))

(t/deftest derived-change-is-written
  (t/async
    done
    (run-engine-result
     done 800 {:derived? true :ignore-touched true}
     (gmt/matrix 1 0 0 1 0.01 0)
     (fn [_ after]
       (t/is (< 800.009 (:x (:selrect after)) 800.011))))))

(t/deftest user-change-is-written-however-small
  (t/async
    done
    (run-engine-result
     done 800 {}
     (gmt/matrix 1 0 0 1 0.0005 0)
     (fn [_ after]
       (t/is (< 800.0004 (:x (:selrect after)) 800.0006))))))
