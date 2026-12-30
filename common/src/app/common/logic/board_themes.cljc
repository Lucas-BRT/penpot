;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.common.logic.board-themes
  "Boards that show the tokens with a theme of their own.

  A board with a `:token-theme` sets the tokens of the shapes under it, and
  its own, as if that theme were active over the active themes of the file.
  The nearest board with a theme decides.

  The resolved tokens carry the ones of the board themes next to the ones
  of the file, in the same map, under a name with the id of the theme before
  it. They are plain strings, so the map goes to the workers as it is."
  (:require
   [app.common.files.helpers :as cfh]
   [app.common.types.shape.radius :as ctsr]
   [app.common.types.text :as txt]
   [app.common.types.token :as cto]
   [app.common.uuid :as uuid]
   [clojure.string :as str]))

;; --- Theme of a shape

(defn board-theme
  "Id of the theme of the nearest board of `objects` with one that holds the
  shape `id`, or is it; nil when it follows the themes of the file."
  [objects id]
  (loop [id id]
    (when-let [shape (get objects id)]
      (or (:token-theme shape)
          (when-not (= id uuid/zero)
            (recur (:parent-id shape)))))))

(defn used-themes
  "Ids of the themes that the boards of `objects` use."
  [objects]
  (into #{} (keep (comp :token-theme val)) objects))

;; --- Resolved tokens

;; Token names can't hold it
(def ^:private separator "|")

(defn- themed-name
  [theme-id token-name]
  (str theme-id separator token-name))

(defn token-name
  "Name of the token of an entry of the resolved tokens, of the file or of a
  board theme."
  [entry-name]
  (if-let [index (str/index-of entry-name separator)]
    (subs entry-name (inc index))
    entry-name))

(defn add-theme-tokens
  "`resolved-tokens` with the tokens of the board theme `theme-id`:
  `theme-tokens`, resolved with that theme active, over `file-tokens`, the
  ones of the file."
  [resolved-tokens theme-id file-tokens theme-tokens]
  (reduce-kv (fn [resolved-tokens token-name token]
               (assoc resolved-tokens (themed-name theme-id token-name) token))
             resolved-tokens
             (merge file-tokens theme-tokens)))

(defn theme-view
  "The resolved tokens for the shapes with the board theme `theme-id`, by
  the name of the token. Without entries of that theme it is empty, so the
  shapes keep the values they hold: a reader may have only the tokens of
  the file."
  [resolved-tokens theme-id]
  (if (nil? theme-id)
    resolved-tokens
    (let [prefix (themed-name theme-id "")]
      (into {}
            (keep (fn [[entry-name token]]
                    (when (str/starts-with? entry-name prefix)
                      [(subs entry-name (count prefix)) token])))
            resolved-tokens))))

(defn view-fn
  "Function of a shape id that gives the resolved tokens that set that
  shape of `objects`."
  [objects resolved-tokens]
  (let [views (volatile! {nil resolved-tokens})]
    (fn [id]
      (let [theme-id (board-theme objects id)]
        (or (get @views theme-id)
            (let [view (theme-view resolved-tokens theme-id)]
              (vswap! views assoc theme-id view)
              view))))))

;; --- Synchronization of the copies

(def ^:private stroke-color-attrs
  [:stroke-color :stroke-opacity :stroke-color-gradient :stroke-image
   :stroke-color-ref-id :stroke-color-ref-file])

(def ^:private typography-attrs
  [:font-id :font-family :font-variant-id :font-size :font-weight :font-style
   :line-height :letter-spacing :text-transform :text-decoration
   :typography-ref-id :typography-ref-file])

(def ^:private text-token-attrs
  "Attributes of the text nodes that each text token sets."
  {:font-size       [:font-size]
   :letter-spacing  [:letter-spacing]
   :line-height     [:line-height]
   :text-case       [:text-transform]
   :text-decoration [:text-decoration]
   :font-family     [:font-id :font-family :font-variant-id]
   :font-weight     [:font-variant-id :font-weight :font-style]
   :typography      typography-attrs})

(defn- take-attrs
  [to from attrs]
  (reduce (fn [to attr]
            (if (contains? from attr)
              (assoc to attr (get from attr))
              (dissoc to attr)))
          to
          attrs))

(defn- take-text-attrs
  "`shape` with the `attrs` of its text and paragraph nodes as the ones of
  the first text of `held`."
  [shape held attrs]
  (if-let [node (first (txt/node-seq txt/is-text-node? (:content held)))]
    (update shape :content
            #(txt/transform-nodes (fn [node]
                                    (or (txt/is-text-node? node)
                                        (txt/is-paragraph-node? node)))
                                  (fn [to] (take-attrs to node attrs))
                                  %))
    shape))

(defn- take-first
  "`shape` with the first element of `attr`, a list, as the one of `held`."
  [shape held attr take]
  (if (and (seq (get shape attr)) (seq (get held attr)))
    (update shape attr #(into [(take (first %) (first (get held attr)))] (rest %)))
    shape))

(defn- take-token-value
  "`shape` with what the token attribute `token-attr` sets as `held` has it."
  [shape held token-attr]
  (cond
    (= :fill token-attr)
    (if (and (cfh/text-shape? shape) (cfh/text-shape? held))
      (take-text-attrs shape held [:fills])
      (take-first shape held :fills (fn [_ fill] fill)))

    (= :stroke-color token-attr)
    (take-first shape held :strokes #(take-attrs %1 %2 stroke-color-attrs))

    (= :shadow token-attr)
    (take-attrs shape held [:shadow])

    (= :opacity token-attr)
    (take-attrs shape held [:opacity])

    (contains? cto/border-radius-keys token-attr)
    (take-attrs shape held [token-attr])

    (contains? #{:p1 :p2 :p3 :p4} token-attr)
    (update shape :layout-padding take-attrs (:layout-padding held) [token-attr])

    (contains? cto/spacing-gap-keys token-attr)
    (update shape :layout-gap take-attrs (:layout-gap held) [token-attr])

    (and (contains? text-token-attrs token-attr)
         (cfh/text-shape? shape)
         (cfh/text-shape? held))
    (take-text-attrs shape held (get text-token-attrs token-attr))

    :else
    shape))

(defn- held-token?
  "Whether `take-token-value` covers `token-attr`."
  [token-attr]
  (or (contains? #{:fill :stroke-color :shadow :opacity :p1 :p2 :p3 :p4} token-attr)
      (contains? cto/border-radius-keys token-attr)
      (contains? cto/spacing-gap-keys token-attr)
      (contains? text-token-attrs token-attr)))

(defn held-token-attrs
  "Token attributes of `dest-shape`, a shape that a sync sets as
  `origin-shape`, that keep their value: `dest-shape` is under a board of
  `objects` with a theme and both shapes apply the same token, whose value
  comes from the theme and not from the other shape."
  [objects dest-shape origin-shape]
  (if (and (seq (:applied-tokens dest-shape))
           (some? (board-theme objects (:id dest-shape))))
    (let [origin-tokens (ctsr/tokens-in-orientation (get origin-shape :applied-tokens {})
                                                    origin-shape
                                                    dest-shape)]
      (into #{}
            (keep (fn [[token-attr token-name]]
                    (when (and (held-token? token-attr)
                               (= token-name (get origin-tokens token-attr)))
                      token-attr)))
            (:applied-tokens dest-shape)))
    #{}))

(defn hold-token-values
  "`origin-shape` with the values of the token attributes `held-attrs` as
  `dest-shape` has them, so a sync leaves them alone."
  [origin-shape dest-shape held-attrs]
  (reduce #(take-token-value %1 dest-shape %2) origin-shape held-attrs))
