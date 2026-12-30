;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.common.logic.component-properties
  "The layer properties of a component: each one is linked to a layer of its
  main, and its copies change that layer from it. The change is an ordinary
  override of the layer in the copy, so nothing else stores its value."
  (:require
   [app.common.data :as d]
   [app.common.files.changes-builder :as pcb]
   [app.common.files.helpers :as cfh]
   [app.common.types.component :as ctk]
   [app.common.types.components-list :as ctkl]
   [app.common.types.container :as ctn]
   [app.common.types.file :as ctf]
   [app.common.types.variant :as ctv]
   [app.common.uuid :as uuid]
   [cuerdas.core :as str]))

(defn can-link?
  "Whether a property of type `type` can be linked to the layer `shape`."
  [type shape]
  (case type
    :boolean  (some? shape)
    :text     (cfh/text-shape? shape)
    :instance (and (ctk/instance-head? shape) (ctk/in-component-copy? shape))
    false))

(defn get-layer-main
  "The root of the main that `shape` is a layer of, nil when there is none.
   The layers of a nested copy belong to the component of that copy."
  [objects shape]
  (when-not (or (ctk/main-instance? shape) (cfh/root? shape))
    (let [main (ctn/find-component-main objects (get objects (:parent-id shape)))]
      (when (ctk/main-instance? main)
        main))))

(defn get-properties
  "The layer properties of `component` of `file-data` whose layer is still in
   its main. The others stay stored: the undo of the deletion of the layer
   brings them back."
  [file-data component]
  (when-let [properties (seq (:layer-properties component))]
    (let [objects (:objects (ctf/get-component-container file-data component))
          layers  (set (cfh/get-children-ids objects (:main-instance-id component)))]
      (filterv (fn [{:keys [type shape-id]}]
                 (and (contains? layers shape-id)
                      (can-link? type (get objects shape-id))))
               properties))))

(defn- prepare-name
  "`value` as the name of a property of `properties`, nil when it is blank.
   The names are unique, as a switch relates the properties by them."
  [value properties]
  (let [value (str/trim (or value ""))]
    (when-not (str/blank? value)
      (let [value (subs value 0 (min (count value) (- ctv/property-max-length 4)))]
        (cfh/generate-unique-name value (into #{} (map :name) properties) :immediate-suffix? false)))))

(defn- update-properties
  [changes component-id f]
  (pcb/update-component changes component-id
                        #(let [properties (vec (f (:layer-properties %)))]
                           (if (seq properties)
                             (assoc % :layer-properties properties)
                             (dissoc % :layer-properties)))
                        {:apply-changes-local-library? true}))

(defn generate-add-property
  "Add to the component of the main that holds the layer `shape` a property
   of type `type` linked to it. A layer has one property of each type."
  [changes shape type name]
  (let [main         (get-layer-main (pcb/get-objects changes) shape)
        component-id (:component-id main)
        properties   (:layer-properties (ctkl/get-component (pcb/get-library-data changes) component-id))
        name         (prepare-name name properties)]
    (if (or (nil? main) (nil? name) (not (can-link? type shape))
            (some #(and (= type (:type %)) (= (:id shape) (:shape-id %))) properties))
      changes
      (update-properties changes component-id
                         #(conj (vec %) {:id (uuid/next)
                                         :name name
                                         :type type
                                         :shape-id (:id shape)})))))

(defn generate-rename-property
  [changes component-id property-id name]
  (let [properties (:layer-properties (ctkl/get-component (pcb/get-library-data changes) component-id))
        property   (d/seek #(= property-id (:id %)) properties)
        name       (prepare-name name (remove #(= property-id (:id %)) properties))]
    (if (or (nil? property) (nil? name) (= name (:name property)))
      changes
      (update-properties changes component-id
                         (partial map #(cond-> % (= property-id (:id %)) (assoc :name name)))))))

(defn generate-remove-property
  "Remove a property. The copies keep what they changed from it, as an
   override of the layer."
  [changes component-id property-id]
  (update-properties changes component-id (partial remove #(= property-id (:id %)))))

(defn get-copy-properties
  "The layer properties of the component of the copy `head` of `container`,
   each one with its layer in the copy: a vector of `{:property :shape}`."
  [container libraries head]
  (let [file-data  (get-in libraries [(:component-file head) :data])
        component  (ctkl/get-component file-data (:component-id head) true)
        properties (get-properties file-data component)]
    (when (seq properties)
      (let [targets  (into #{} (map :shape-id) properties)
            ;; the layer of the main that a layer of the copy stands for,
            ;; through the mains the copy is nested in
            main-id  (fn [shape]
                       (loop [shape shape container container visited #{}]
                         (cond
                           (or (nil? shape) (contains? visited (:id shape))) nil
                           (contains? targets (:id shape)) (:id shape)
                           :else
                           (let [ref (ctf/find-ref-shape nil container libraries shape
                                                         :include-deleted? true :with-context? true)]
                             (recur ref (:container (meta ref)) (conj visited (:id shape)))))))
            by-layer (into {} (keep #(when-let [id (main-id %)] [id %]))
                           (rest (cfh/get-children-with-self (:objects container) (:id head))))]
        (into []
              (keep (fn [property]
                      (when-let [shape (get by-layer (:shape-id property))]
                        {:property property :shape shape})))
              properties)))))
