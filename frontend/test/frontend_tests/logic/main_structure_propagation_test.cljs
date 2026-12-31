;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL
(ns frontend-tests.logic.main-structure-propagation-test
  (:require
   [app.common.data :as d]
   [app.common.files.helpers :as cfh]
   [app.common.files.validate :as cfv]
   [app.common.logic.libraries :as cll]
   [app.common.test-helpers.components :as cthc]
   [app.common.test-helpers.compositions :as ctho]
   [app.common.test-helpers.files :as cthf]
   [app.common.test-helpers.ids-map :as cthi]
   [app.common.test-helpers.shapes :as cths]
   [app.common.thumbnails :as thc]
   [app.common.uuid :as uuid]
   [app.main.data.changes :as dch]
   [app.main.data.workspace.groups :as dwg]
   [app.main.data.workspace.main-propagation :as dwmp]
   [app.main.data.workspace.shapes :as dwsh]
   [app.main.data.workspace.thumbnails :as dwt]
   [app.main.data.workspace.transforms :as dwtr]
   [app.main.data.workspace.undo :as dwu]
   [beicon.v2.core :as rx]
   [cljs.test :as t :include-macros true]
   [frontend-tests.helpers.pages :as thp]
   [frontend-tests.helpers.state :as ths]
   [frontend-tests.tokens.helpers.state :as tohs]
   [potok.v2.core :as ptk]))

(t/use-fixtures :each
  {:before (fn []
             (thp/reset-idmap!)
             (ths/stub-thumbnails))
   :after  ths/restore-thumbnails})

(defn- setup-file
  "Main :row holds two icon copies and a board; :row-copy is a copy of it on
  the same page and :row-copy-2 one on a second page."
  []
  (-> (cthf/sample-file :file1 :page-label :page-1)
      (ctho/add-simple-component :icon :icon-main :icon-child)
      (ctho/add-frame :row-main :name "Row")
      (cthc/instantiate-component :icon :icon-1 :parent-label :row-main)
      (cthc/instantiate-component :icon :icon-2 :parent-label :row-main)
      (ctho/add-frame :board-in :parent-label :row-main :name "Board")
      (cthc/make-component :row :row-main)
      (cthc/instantiate-component :row :row-copy)
      (cthf/add-sample-page :page-2)
      (cthc/instantiate-component :row :row-copy-2)
      (cthf/switch-to-page :page-1)))

(defn- copy-of
  "The shape of page `page-id` of `file` whose ref is `shape-id`."
  [file page-id shape-id]
  (->> (vals (get-in file [:data :pages-index page-id :objects]))
       (filter #(= shape-id (:shape-ref %)))
       (first)))

(defn- parent-ref
  [file page-id shape-id]
  (let [objects (get-in file [:data :pages-index page-id :objects])]
    (->> (copy-of file page-id shape-id)
         :parent-id
         (get objects)
         :shape-ref)))

(defn- run-edit
  "Runs the event built by `make-event` for the icon `:icon-1` and checks one
  valid commit carries the edit and the sync, and that the copies on both
  pages become children of the copy of `new-parent-id`."
  [make-event new-parent-id done]
  (let [file       (setup-file)
        store      (ths/setup-store file)
        commits    (atom [])
        sub        (->> (ptk/input-stream store)
                        (rx/filter dch/commit?)
                        (rx/subs! (fn [event] (swap! commits conj @event))))
        layouts    (atom [])
        layout-sub (->> (ptk/input-stream store)
                        (rx/filter (ptk/type? :layout/update))
                        (rx/subs! (fn [event] (swap! layouts conj @event))))
        icon-id    (cthi/id :icon-1)
        page-1     (cthi/id :page-1)
        page-2     (cthi/id :page-2)
        parent-id  (new-parent-id)]
    (ths/run-store
     store done [(make-event icon-id)]
     (fn [new-state]
       (rx/dispose! sub)
       (rx/dispose! layout-sub)
       (let [file'     (ths/get-file-from-state new-state)
             touched   (fn [commit]
                         (into #{} (mapcat #(cons (:id %) (:shapes %))) (:redo-changes commit)))
             edits     (filter #(contains? (touched %) icon-id) @commits)
             copy-1    (:id (copy-of file page-1 icon-id))]
         (t/is (= 1 (count edits)))
         (t/is (contains? (touched (first edits)) (:id (copy-of file page-1 icon-id))))
         (t/is (contains? (touched (first edits)) (:id (copy-of file page-2 icon-id))))
         (t/is (some? copy-1))
         (t/is (some #(contains? (set (:ids %)) (cthi/id :row-copy)) @layouts)
               "the copy on the current page is laid out")
         (t/is (nil? (cfv/validate-file file' {(:id file') file'})))
         (t/is (= parent-id (parent-ref file' page-1 icon-id)))
         (t/is (= parent-id (parent-ref file' page-2 icon-id))))))))

(t/deftest test-relocate-shapes-in-main
  (t/async
    done
    (run-edit (fn [icon-id]
                (dwsh/relocate-shapes #{icon-id} (cthi/id :board-in) 0))
              #(cthi/id :board-in)
              done)))

(t/deftest test-move-shapes-to-frame-in-main
  (t/async
    done
    (run-edit (fn [icon-id]
                (dwtr/move-shapes-to-frame [icon-id] (cthi/id :board-in) 0 nil))
              #(cthi/id :board-in)
              done)))

(t/deftest test-group-shapes-in-main
  (t/async
    done
    (let [group-id (uuid/next)]
      (run-edit (fn [icon-id]
                  (dwg/group-shapes group-id [icon-id]))
                (constantly group-id)
                done))))

(t/deftest test-create-artboard-from-shapes-in-main
  (t/async
    done
    (let [board-id (uuid/next)]
      (run-edit (fn [icon-id]
                  (dwsh/create-artboard-from-shapes (d/ordered-set icon-id)
                                                    board-id
                                                    (cthi/id :row-main)
                                                    nil
                                                    "New board"
                                                    nil))
                (constantly board-id)
                done))))

(defn- run-undo
  "Runs the event built by `make-event` for `:icon-1` inside an undo
  transaction. Checks that the copies on both pages follow the edit, and that
  one undo restores main and copies."
  [make-event new-parent-id stop-type done]
  (let [file      (setup-file)
        store     (ths/setup-store file)
        icon-id   (cthi/id :icon-1)
        undo-id   (js/Symbol)
        parent-id (new-parent-id)]
    (tohs/run-store
     store identity
     [(tohs/watch-undo-stack)
      (dwu/start-undo-transaction undo-id)
      (make-event icon-id)
      (dwu/commit-undo-transaction undo-id)]
     (fn [new-state]
       (let [file' (ths/get-file-from-state new-state)]
         (t/is (= parent-id (parent-ref file' (cthi/id :page-1) icon-id)))
         (t/is (= parent-id (parent-ref file' (cthi/id :page-2) icon-id)))))
     (tohs/stop-on ::dwu/commit-undo-transaction))

    (tohs/run-store
     store done
     [dwu/undo]
     (fn [new-state]
       (let [file' (ths/get-file-from-state new-state)]
         (t/is (= (get-in file [:data :pages-index])
                  (get-in file' [:data :pages-index])))))
     (tohs/stop-on stop-type))))

(t/deftest test-undo-relocate-shapes-in-main
  (t/async
    done
    (run-undo #(dwsh/relocate-shapes #{%} (cthi/id :board-in) 0)
              #(cthi/id :board-in)
              ::dwu/undo
              done)))

(t/deftest test-undo-move-shapes-to-frame-in-main
  (t/async
    done
    (run-undo #(dwtr/move-shapes-to-frame [%] (cthi/id :board-in) 0 nil)
              #(cthi/id :board-in)
              ::dwu/undo
              done)))

(t/deftest test-undo-group-shapes-in-main
  (t/async
    done
    (let [group-id (uuid/next)]
      (run-undo #(dwg/group-shapes group-id [%])
                (constantly group-id)
                ::dwu/undo
                done))))

(t/deftest test-undo-create-artboard-from-shapes-in-main
  (t/async
    done
    (let [board-id (uuid/next)]
      (run-undo #(dwsh/create-artboard-from-shapes (d/ordered-set %) board-id
                                                   (cthi/id :row-main) nil "New board" nil)
                (constantly board-id)
                ::dwu/undo
                done))))

(defn- run-shared-group
  "Runs an `update-shapes` and then the event built by `make-event` inside one
  undo transaction, and checks the commit of the edit shares the undo group of
  the earlier commit."
  [make-event done]
  (let [file    (setup-file)
        store   (ths/setup-store file)
        commits (atom [])
        sub     (->> (ptk/input-stream store)
                     (rx/filter dch/commit?)
                     (rx/subs! (fn [event] (swap! commits conj @event))))
        icon-id (cthi/id :icon-1)
        undo-id (js/Symbol)]
    (ths/run-store
     store done
     [(dwu/start-undo-transaction undo-id)
      (dwsh/update-shapes [(cthi/id :icon-2)] #(assoc % :opacity 0.5))
      (make-event icon-id)
      (dwu/commit-undo-transaction undo-id)]
     (fn [_]
       (rx/dispose! sub)
       (let [touched (fn [commit]
                       (into #{} (mapcat #(cons (:id %) (:shapes %))) (:redo-changes commit)))
             opacity (first (filter #(contains? (touched %) (cthi/id :icon-2)) @commits))
             edit    (first (filter #(contains? (touched %) icon-id) @commits))]
         (t/is (some? (:undo-group opacity)))
         (t/is (= (:undo-group opacity) (:undo-group edit))))))))

(t/deftest test-move-shapes-to-frame-keeps-transaction-undo-group
  (t/async
    done
    (run-shared-group #(dwtr/move-shapes-to-frame [%] (cthi/id :board-in) 0 nil) done)))

(t/deftest test-relocate-shapes-keeps-transaction-undo-group
  (t/async
    done
    (run-shared-group #(dwsh/relocate-shapes #{%} (cthi/id :board-in) 0) done)))

(t/deftest test-noop-move-shapes-to-frame-skips-propagation
  (t/async
    done
    (let [file    (setup-file)
          store   (ths/setup-store file)
          commits (atom [])
          sub     (->> (ptk/input-stream store)
                       (rx/filter dch/commit?)
                       (rx/subs! (fn [event] (swap! commits conj @event))))
          calls   (atom 0)
          orig    cll/generate-main-propagation]
      (set! cll/generate-main-propagation
            (fn [& args]
              (swap! calls inc)
              (apply orig args)))
      ;; A move to the frame the shape already belongs to leaves nothing to
      ;; move, so no commit is emitted and the copy sync is skipped.
      (ths/run-store
       store (fn [])
       [(dwtr/move-shapes-to-frame [(cthi/id :icon-1)] (cthi/id :row-main) 0 nil)]
       (fn [_]
         (t/is (= 0 @calls) "no-op move does not sync the copies")
         (t/is (empty? @commits) "no-op move does not commit")
         (reset! calls 0)
         (reset! commits [])
         ;; A real move still syncs the copies once.
         (ths/run-store
          store done
          [(dwtr/move-shapes-to-frame [(cthi/id :icon-1)] (cthi/id :board-in) 0 nil)]
          (fn [new-state]
            (rx/dispose! sub)
            (set! cll/generate-main-propagation orig)
            (t/is (= 1 @calls) "real move syncs the copies once")
            (t/is (= 1 (count @commits)) "real move commits once")
            (let [file' (ths/get-file-from-state new-state)]
              (t/is (nil? (cfv/validate-file file' {(:id file') file'})))))))))))

(t/deftest test-edit-outside-a-main-commits-once
  (t/async
    done
    (let [file    (-> (cthf/sample-file :file1 :page-label :page-1)
                      (ctho/add-frame :frame-a)
                      (ctho/add-frame :frame-b)
                      (cths/add-sample-shape :rect :parent-label :frame-a))
          store   (ths/setup-store file)
          commits (atom [])
          sub     (->> (ptk/input-stream store)
                       (rx/filter dch/commit?)
                       (rx/subs! (fn [event] (swap! commits conj @event))))]
      (ths/run-store
       store done
       [(dwsh/relocate-shapes #{(cthi/id :rect)} (cthi/id :frame-b) 0)]
       (fn [new-state]
         (rx/dispose! sub)
         (let [file' (ths/get-file-from-state new-state)]
           (t/is (= 1 (count @commits)))
           (t/is (= (cthi/id :frame-b)
                    (:parent-id (cths/get-shape file' :rect))))))))))

(t/deftest changed-frames-deduplicates-and-omits-root
  (let [page-id  (uuid/custom 3 1)
        frame-a  (uuid/custom 3 2)
        frame-b  (uuid/custom 3 3)
        rect-1   (uuid/custom 3 4)
        rect-2   (uuid/custom 3 5)
        objects  {uuid/zero {:id uuid/zero :type :frame :parent-id uuid/zero :frame-id uuid/zero}
                  frame-a   {:id frame-a :type :frame :parent-id uuid/zero :frame-id uuid/zero}
                  frame-b   {:id frame-b :type :frame :parent-id frame-a :frame-id frame-a}
                  rect-1    {:id rect-1 :type :rect :parent-id frame-b :frame-id frame-b}
                  rect-2    {:id rect-2 :type :rect :parent-id frame-b :frame-id frame-b}}
        data     {:pages-index {page-id {:id page-id :objects objects}}}
        changes  {:redo-changes
                  [{:type :mod-obj :page-id page-id :id rect-1
                    :operations [{:type :set :attr :x :val 10}]}
                   {:type :mod-obj :page-id page-id :id rect-2
                    :operations [{:type :set :attr :x :val 20}]}
                   {:type :mod-obj :page-id page-id :id rect-1
                    :operations [{:type :set :attr :position-data :val []}]}]}
        frames   (dwmp/changed-frames data changes)]
    (t/is (= #{{:id frame-b :page-id page-id :frame-id frame-a}
               {:id frame-a :page-id page-id :frame-id uuid/zero}}
             (set frames)))
    (t/is (= 2 (count frames)) "duplicate ancestor frames are omitted")))

(t/deftest clear-frame-thumbnails-deduplicates-and-skips-root
  (let [file-id (uuid/custom 4 1)
        page-id (uuid/custom 4 2)
        frame-a (uuid/custom 4 3)
        frame-b (uuid/custom 4 4)
        events  (atom [])
        err     (atom nil)]
    ;; Use the real clear-thumbnail constructor so emitted events carry
    ;; their type and object-id (and avoid single-arity set! breaking
    ;; multi-arity dispatch).
    (ths/restore-thumbnails)
    (try
      (rx/subs! #(swap! events conj %)
                #(reset! err %)
                (dwmp/clear-frame-thumbnails
                 file-id
                 [{:id frame-b :page-id page-id :frame-id frame-a}
                  {:id frame-a :page-id page-id :frame-id uuid/zero}]))
      (finally
        (ths/stub-thumbnails)))
    (t/is (nil? @err))
    (t/is (= 2 (count @events)))
    (t/is (every? #(= ::dwt/clear-thumbnail (ptk/type %)) @events))
    (t/is (= #{(thc/fmt-object-id file-id page-id frame-b "frame")
               (thc/fmt-object-id file-id page-id frame-a "frame")}
             (set (map deref @events))))))
