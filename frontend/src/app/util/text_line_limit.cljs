;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns app.util.text-line-limit
  "Cuts the rendered HTML of a text at its line limit, with the rules of
  render-wasm (`TextContent::visible_paragraphs`): both renderers show the
  same lines. CSS `line-clamp` does not work here, because the text is
  measured with ranges and its ellipsis is not in any of them."
  (:require
   [app.util.dom :as dom]))

(def ^:private ellipsis "…")

(def ^:private line-fit-tolerance
  "How far a line may stick out of a fixed box and still count as visible."
  0.5)

(defn- get-span-boxes
  "The part of the line box that `span` takes, for each of its lines. Client
  rects have the height of the font, and CSS puts half of the rest of the
  line height on each side."
  [^js span]
  (let [range       (.createRange (.-ownerDocument span))
        line-height (js/parseFloat (.-lineHeight ^js (dom/get-computed-styles span)))]
    (.selectNodeContents range span)
    (for [^js rect (.getClientRects range)]
      (let [leading (if (js/isNaN line-height)
                      0
                      (/ (- line-height (.-height rect)) 2))]
        {:top    (- (.-top rect) leading)
         :bottom (+ (.-bottom rect) leading)}))))

(defn- get-spans
  [paragraph]
  (vec (dom/query-all paragraph ".text-node")))

(defn- get-lines
  "Top and bottom of each line of `paragraph`."
  [paragraph]
  (reduce (fn [lines {:keys [top bottom] :as box}]
            (let [line (peek lines)]
              (if (or (nil? line)
                      (> (/ (+ top bottom) 2) (:bottom line)))
                (conj lines box)
                (conj (pop lines)
                      {:top    (min top (:top line))
                       :bottom (max bottom (:bottom line))}))))
          []
          (mapcat get-span-boxes (get-spans paragraph))))

(defn- find-cut
  "Index of the last paragraph with visible lines and how many it shows, or
  nil when every line fits. The first line always stays."
  [paragraphs-lines {:keys [max-lines height]}]
  (let [lines   (into []
                      (mapcat (fn [[index lines]]
                                (map #(assoc % :paragraph index) lines)))
                      (map-indexed vector paragraphs-lines))
        start   (:top (first lines))
        visible (into []
                      (comp
                       (map-indexed vector)
                       (take-while
                        (fn [[index {:keys [bottom]}]]
                          (or (zero? index)
                              (and (or (nil? max-lines) (< index max-lines))
                                   (or (nil? height)
                                       (<= (- bottom start)
                                           (+ height line-fit-tolerance)))))))
                       (map (comp :paragraph second)))
                      lines)]
    (when (< (count visible) (count lines))
      {:paragraph (peek visible)
       :lines     (count (filter #{(peek visible)} visible))})))

(defn- get-grapheme-ends
  "Offset where each grapheme of `text` ends."
  [text]
  (let [graphemes (if (exists? js/Intl.Segmenter)
                    (map #(.-segment ^js %)
                         (.segment (js/Intl.Segmenter. js/undefined
                                                       #js {:granularity "grapheme"})
                                   text))
                    (js/Array.from text))]
    (into [] (reductions + (map count graphemes)))))

(defn- cut-texts
  "`texts`, of consecutive spans, cut after `size` characters with an ellipsis
  in the style of the last one left. Spaces before the ellipsis are dropped."
  [texts size]
  (let [size   (count (.trimEnd ^js (subs (apply str texts) 0 size)))
        starts (reductions + 0 (map count texts))
        cut    (mapv (fn [text start]
                       (subs text 0 (max 0 (min (count text) (- size start)))))
                     texts
                     starts)
        end    (or (last (keep-indexed #(when (seq %2) %1) cut)) 0)]
    (update cut end str ellipsis)))

(defn- cut-paragraph
  "Leaves in `paragraph` its longest start that fits in `max-lines` lines with
  an ellipsis at its end."
  [paragraph max-lines]
  (let [spans     (get-spans paragraph)
        texts     (mapv #(.-textContent ^js %) spans)
        ends      (into [0] (get-grapheme-ends (apply str texts)))
        set-texts (fn [size]
                    (run! (fn [[^js span text]]
                            (set! (.-textContent span) text))
                          (map vector spans (cut-texts texts size))))
        fits?     (fn [size]
                    (set-texts size)
                    (<= (count (get-lines paragraph)) max-lines))]
    (loop [low 0
           high (dec (count ends))]
      (if (< low high)
        (let [middle (js/Math.ceil (/ (+ low high) 2))]
          (if (fits? (nth ends middle))
            (recur middle high)
            (recur low (dec middle))))
        (set-texts (nth ends low))))))

(defn- cut-text
  "Cuts the text rendered in `node` at `limit`. Returns whether it did."
  [node limit]
  (let [paragraphs (vec (dom/query-all node ".paragraph"))]
    (when-let [{:keys [paragraph lines]} (find-cut (map get-lines paragraphs) limit)]
      (run! #(.remove ^js %) (subvec paragraphs (inc paragraph)))
      (cut-paragraph (nth paragraphs paragraph) lines)
      true)))

(defn measure-visible-text
  "Calls `measure` with the text rendered in `node` cut at `limit`, a map with
  `:max-lines` and `:height`, both optional. React owns `node`, so a copy next
  to it is cut, and removed once measured. Without a limit, or when every line
  fits, `measure` gets `node` itself."
  [^js node limit measure]
  (if (nil? limit)
    (measure node false)
    (let [copy (.cloneNode node true)]
      (.appendChild (.-parentNode node) copy)
      (try
        (if (cut-text copy limit)
          (measure copy true)
          (measure node false))
        (finally
          (.remove copy))))))
