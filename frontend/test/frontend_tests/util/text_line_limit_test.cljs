;; This Source Code Form is subject to the terms of the Mozilla Public
;; License, v. 2.0. If a copy of the MPL was not distributed with this
;; file, You can obtain one at http://mozilla.org/MPL/2.0/.
;;
;; Copyright (c) KALEIDOS SUBSIDIARY SL

(ns frontend-tests.util.text-line-limit-test
  "How the SVG renderer cuts a text at its line limit."
  (:require
   ["jsdom" :refer [JSDOM]]
   [app.util.dom :as dom]
   [app.util.text-line-limit :as tll]
   [cljs.test :as t :include-macros true]
   [cuerdas.core :as str]))

;; jsdom has no layout. This one wraps words, with characters 10 px wide, in
;; a box of 100 px. Lines are 20 px high, the letters 16.

(def ^:private chars-per-line 10)

(defn- wrap-words
  "Line of each character of `text`."
  [text]
  (->> (re-seq #"\S+\s*|\s+" text)
       (reduce (fn [{:keys [line column lines]} word]
                 (let [size  (count word)
                       wrap? (and (pos? column)
                                  (> (+ column (count (str/rtrim word))) chars-per-line))
                       line  (if wrap? (inc line) line)
                       start (if wrap? 0 column)]
                   {:line   line
                    :column (+ start size)
                    :lines  (into lines (repeat size line))}))
               {:line 0 :column 0 :lines []})
       :lines))

(defn- query
  [node selector]
  (vec (.querySelectorAll ^js node selector)))

(defn- text-lines
  [paragraph]
  (wrap-words (.-textContent ^js paragraph)))

(defn- get-client-rects
  "Rects of the letters of `span`, one per line."
  [^js span]
  (let [paragraph (.closest span ".paragraph")
        before    (->> (query (.closest span ".text-node-html") ".paragraph")
                       (take-while #(not= paragraph %))
                       (map #(inc (peek (text-lines %))))
                       (reduce +))
        start     (->> (query paragraph ".text-node")
                       (take-while #(not= span %))
                       (map #(count (.-textContent ^js %)))
                       (reduce +))
        lines     (->> (text-lines paragraph)
                       (drop start)
                       (take (count (.-textContent span)))
                       (distinct))]
    (into-array
     (for [line lines]
       (let [top (+ 2 (* 20 (+ before line)))]
         #js {:top top :bottom (+ top 16) :height 16 :width 10})))))

(defn- render-text
  "The HTML of a text whose `paragraphs` are vectors of span texts."
  [paragraphs]
  (let [window (.-window (JSDOM. "<!doctype html><body></body>"))
        node   (.createElement (.-document window) "div")]
    (set! (.-className node) "text-node-html")
    (set! (.-innerHTML node)
          (str "<div class=\"paragraph-set\">"
               (str/join
                (for [spans paragraphs]
                  (str "<p class=\"paragraph\">"
                       (str/join
                        (for [text spans]
                          (str "<span class=\"text-node\" style=\"line-height: 20px\">"
                               text
                               "</span>")))
                       "</p>")))
               "</div>"))
    (.appendChild (.. window -document -body) node)
    (set! (.. window -Range -prototype -getClientRects)
          (fn []
            (this-as ^js range
                     (get-client-rects (.-startContainer range)))))
    node))

(defn- visible-text
  "The span texts of each paragraph that shows `paragraphs` cut at `limit`,
  with whether it was cut."
  [paragraphs limit]
  (let [node   (render-text paragraphs)
        before (.-outerHTML node)
        result (with-redefs
                [dom/get-computed-styles
                 (fn [^js node]
                   (.getComputedStyle (.. node -ownerDocument -defaultView) node))]
                 (tll/measure-visible-text
                  node
                  limit
                  (fn [node cut?]
                    {:cut?  cut?
                     :texts (mapv (fn [paragraph]
                                    (mapv #(.-textContent ^js %) (query paragraph ".text-node")))
                                  (query node ".paragraph"))})))]
    (t/is (= before (.-innerHTML (.. node -ownerDocument -body)))
          "the measured HTML is left as it was")
    result))

(def ^:private long-text "one two three four five six")

(t/deftest a-text-that-fits-is-not-cut
  (t/is (= {:cut? false :texts [["one two"] ["three"]]}
           (visible-text [["one two"] ["three"]] {:max-lines 2 :height 40})))
  (t/is (= {:cut? false :texts [[long-text]]}
           (visible-text [[long-text]] nil))
        "without a limit every line stays")
  (t/is (= {:cut? false :texts [[long-text]]}
           (visible-text [[long-text]] {}))
        "an auto-grow text without a line limit shows every line"))

(t/deftest a-text-is-cut-at-its-line-limit
  ;; "one two " / "three four" / "five six"
  (t/is (= {:cut? true :texts [["one two t…"]]}
           (visible-text [[long-text]] {:max-lines 1})))
  (t/is (= {:cut? true :texts [["one two three fou…"]]}
           (visible-text [[long-text]] {:max-lines 2}))
        "the ellipsis takes the place of the letters that leave no room"))

(t/deftest a-fixed-text-is-cut-at-the-lines-that-fit-its-height
  (t/is (= [["one two three fou…"]]
           (:texts (visible-text [[long-text]] {:height 45}))))
  (t/is (= [["one two t…"]]
           (:texts (visible-text [[long-text]] {:max-lines 1 :height 45})))
        "the lower limit wins")
  (t/is (= [["one two t…"]]
           (:texts (visible-text [[long-text]] {:max-lines 3 :height 5})))
        "the first line always stays"))

(t/deftest the-line-limit-counts-the-lines-of-every-paragraph
  (t/is (= [["one"] ["two…"]]
           (:texts (visible-text [["one"] ["two"] ["three"]] {:max-lines 2}))))
  (t/is (= [["one"] ["one two t…"]]
           (:texts (visible-text [["one"] [long-text]] {:max-lines 2})))))

(t/deftest the-ellipsis-goes-in-the-last-span-left
  (t/is (= [["one " "two" " t…"]]
           (:texts (visible-text [["one " "two" " three four"]] {:max-lines 1}))))
  (t/is (= [["one twoo…" ""]]
           (:texts (visible-text [["one twoo " "three"]] {:max-lines 1})))
        "spaces before the ellipsis are dropped"))

(t/deftest an-emoji-is-never-split
  (let [family "👨‍👩‍👧"
        text   (-> (visible-text [[(str "a " family " " family " " family)]] {:max-lines 1})
                   (get-in [:texts 0 0]))]
    (t/is (= "" (-> text (str/replace family "") (str/replace #"[a …]" ""))))))
