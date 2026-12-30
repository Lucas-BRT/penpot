;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.logic.slots-test
  "The slots of a copy from the workspace: what goes into them and how it
  undoes."
  (:require
   [app.common.files.validate :as cfv]
   [app.common.test-helpers.components :as cthc]
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.types.component :as ctk]
   [app.common.types.container :as ctn]
   [app.main.data.workspace :as dw]
   [app.main.data.workspace.selection :as dws]
   [app.main.data.workspace.shapes :as dwsh]
   [app.main.data.workspace.slots :as dwslots]
   [app.main.data.workspace.transforms :as dwt]
   [app.main.data.workspace.undo :as dwu]
   [app.main.store :as st]
   [app.plugins.api :as api]
   [beicon.v2.core :as rx]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.async :as async]
   [frontend-tests.helpers.mock :as mock]
   [frontend-tests.helpers.pages :as thp]
   [frontend-tests.helpers.state :as ths]
   [frontend-tests.helpers.wasm :as thw]
   [frontend-tests.tokens.helpers.state :as tohs]
   [potok.v2.core :as ptk]))

(t/use-fixtures :each
  {:before (fn []
             (thp/reset-idmap!)
             (thw/setup-wasm-mocks!))
   :after  thw/teardown-wasm-mocks!})

(defn- setup-file
  []
  (-> (cthf/sample-file :file1)
      (ctho/add-simple-component :button :button-main :button-label)
      (ctho/add-frame :card-main :name "Card")
      (ctho/add-frame :slot :name "Slot" :parent-label :card-main :component-slot true)
      (ctho/add-rect :placeholder :parent-label :slot)
      (cthc/make-component :card :card-main)
      (cthc/instantiate-component :card :copy :children-labels [:copy-slot :copy-placeholder])
      (cthc/instantiate-component :button :button-copy)
      (ctho/add-rect :loose)))

(defn- file-of [store] (ths/get-file-from-state @store))

(defn- objects-of [store] (:objects (cthf/current-page (file-of store))))

(defn- content-of
  [store]
  (let [objects (objects-of store)]
    (ctn/get-slot-content objects (get objects (cthi/id :copy-slot)))))

(defn- errors
  [store]
  (let [file (file-of store)]
    (mapv :code (cfv/validate-file file {(:id file) file}))))

(defn- ^:async with-store
  [check]
  (let [store (ths/setup-store (setup-file))]
    (await
     (mock/with-mocks* {st/state store st/stream (ptk/input-stream store)}
       (st/emit! (tohs/watch-undo-stack) dwu/reinitialize-undo)
       (await (async/settle))
       (await (check store))))
    (rx/dispose! store)))

(defn- ^:async wait-content
  [store n]
  (await (async/wait-for-store store #(= n (count (:shapes (content-of store)))) (str n " shapes in the slot")))
  (t/is (= n (count (:shapes (content-of store)))))
  (t/is (= [] (errors store))))

(defn- ^:async undo-to-start
  [store before]
  (st/emit! dwu/undo)
  (await (async/wait-for-store store #(nil? (content-of store)) "the slot without content"))
  (t/is (= (set (keys before)) (set (keys (objects-of store)))))
  (t/is (not (:hidden (cths/get-shape (file-of store) :copy-placeholder)))))

(t/deftest ^:async test-dropping-on-a-slot-in-the-canvas
  (await (with-store
           (^:async fn [store]
             (let [before (objects-of store)]
               (st/emit! (dwt/move-shapes-to-frame #{(cthi/id :button-copy)} (cthi/id :copy-slot) nil nil))
               (await (wait-content store 1))
               (t/is (ctk/instance-root? (cths/get-shape (file-of store) :button-copy)))
               (t/is (:hidden (cths/get-shape (file-of store) :copy-placeholder)))
               (await (undo-to-start store before)))))))

(t/deftest ^:async test-dropping-on-a-slot-in-the-layers
  (await (with-store
           (^:async fn [store]
             (let [before (objects-of store)]
               (st/emit! (dwsh/relocate-shapes #{(cthi/id :loose)} (cthi/id :copy-slot) 0))
               (await (wait-content store 1))
               (await (undo-to-start store before)))))))

(t/deftest ^:async test-pasting-on-a-selected-slot
  (await (with-store
           (^:async fn [store]
             (let [file   (file-of store)
                   before (objects-of store)
                   pdata  (thp/simulate-copy-shape #{(cthi/id :button-copy)} before {(:id file) file}
                                                   (cthf/current-page file) file #{} 67)]
               (st/emit! (dws/select-shape (cthi/id :copy-slot))
                         (dw/paste-shapes pdata))
               (await (wait-content store 1))
               (t/is (not= (cthi/id :button-copy) (first (:shapes (content-of store)))))
               (await (undo-to-start store before)))))))

(t/deftest ^:async test-filling-and-clearing-from-the-sidebar
  (await (with-store
           (^:async fn [store]
             (st/emit! (dwslots/fill-slot (cthi/id :copy-slot)))
             (await (async/wait-for-store store #(some? (content-of store)) "the content"))
             (t/is (= #{(:id (content-of store))}
                      (set (get-in @store [:workspace-local :selected]))))
             (t/is (= [] (errors store)))
             (st/emit! (dwslots/clear-slot (cthi/id :copy-slot)))
             (await (async/wait-for-store store #(nil? (content-of store)) "no content"))
             (t/is (not (:hidden (cths/get-shape (file-of store) :copy-placeholder))))
             (t/is (= #{(cthi/id :copy-slot)}
                      (set (get-in @store [:workspace-local :selected]))))))))

(t/deftest ^:async test-no-component-is-made-of-the-content-of-a-slot
  (await (with-store
           (^:async fn [store]
             (st/emit! (dwt/move-shapes-to-frame #{(cthi/id :loose)} (cthi/id :copy-slot) nil nil))
             (await (wait-content store 1))
             (let [objects (objects-of store)]
               (t/is (not (ctn/valid-shape-for-component? objects (get objects (cthi/id :loose))))))))))

(t/deftest ^:async test-the-plugin-api-fills-a-slot
  (await (with-store
           (^:async fn [store]
             (let [^js context (api/create-context "00000000-0000-0000-0000-000000000000")
                   ^js page    (. context -currentPage)
                   shape       #(.getShapeById page (str (cthi/id %)))
                   ^js slot    (shape :copy-slot)
                   ^js main    (shape :slot)
                   ^js copy    (shape :copy)]
               (t/is (true? (.-componentSlot main)))
               (t/is (true? (.-componentSlot slot)))
               (.appendChild slot (shape :button-copy))
               (await (wait-content store 1))
               (.appendChild slot (shape :loose))
               (await (wait-content store 2))
               (t/testing "but the other boards of the copy stay closed"
                 (let [parent (:parent-id (get (objects-of store) (cthi/id :button-main)))]
                   (try (.appendChild copy (shape :button-main)) (catch :default _))
                   (t/is (= parent (:parent-id (get (objects-of store) (cthi/id :button-main)))))))
               (t/is (= [] (errors store))))))))
