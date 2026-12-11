(ns ui.table
  (:require [clojure.string :as str]
            [ui.util :as util]))

(defn table-class-list
  "Generate a vector of CSS class strings for a table.
   Variants: nil (default), :striped, :bordered."
  [{:keys [variant]}]
  (cond-> ["table"]
    variant (conj (str "table--" (util/kw-name variant)))))

(defn table-classes
  "Generate CSS class string for a table."
  [opts]
  (str/join " " (table-class-list opts)))

;; ── Column widths ───────────────────────────────────────────────────
;; A column's width is nil (the table lays it out), a number of px, or
;; :content-width (as wide as its widest cell, never ellipsized). Every
;; cell of a sized column carries `col-style`; the grip `col-resize` in its
;; header changes it.

(defn content-width?
  "True when `width` is :content-width (or its string form)."
  [width]
  (= "content-width" (some-> width util/kw-name)))

(defn col-style-props
  "The CSS declarations of a column `width` as [[property value] …], nil
   for an unsized column."
  [width]
  (cond
    (content-width? width)
    [["width" "auto"] ["min-width" "max-content"] ["max-width" "none"]]

    (number? width)
    (let [px (str width "px")]
      [["width" px] ["min-width" px] ["max-width" px]
       ["box-sizing" "border-box"] ["overflow" "hidden"] ["text-overflow" "ellipsis"]])))

(defn col-style
  "The style of every cell (th and td) of a column `width` wide (a number of
   px or :content-width), nil for nil. Inline, so it beats the app's own
   column rules."
  [width]
  (when-let [props (col-style-props width)]
    #?(:squint (into {} props)
       :cljs   (into {} (map (fn [[k v]] [(keyword k) v]) props))
       :clj    (str/join " " (map (fn [[k v]] (str k ": " v ";")) props)))))

;; Squint matches :cljs too, so this one body serves both browser targets.
#?(:cljs
   (def ^:private last-tap
     "The last touch / pen tap on a grip, {:grip el :t ms}: a second one on
      the same grip soon after is a double tap. Browsers on phones don't
      fire dblclick reliably (iOS mostly not at all)."
     (atom nil)))

#?(:cljs
   (defn- double-tap?
     "Record a tap on `grip`; true when it is the second within 350ms."
     [grip]
     (let [now (js/Date.now)
           {g :grip t :t} @last-tap]
       (if (and (= g grip) (< (- now t) 350))
         (do (reset! last-tap nil) true)
         (do (reset! last-tap {:grip grip :t now}) false)))))

#?(:cljs
   (defn- start-col-resize!
     "Drag the right edge of header `th`: its column follows the pointer (a
      style rule over the column's cells, so nothing re-renders), and
      `on-resize` gets the final width in px on release. Two taps on the
      grip (touch, pen) fit the column like a double-click."
     [e th on-resize]
     (.preventDefault e)
     (.stopPropagation e)
     (let [grip      (.-currentTarget e)
           tap?      (not= "mouse" (.-pointerType e))
           table     (.closest th "table")
           n         (inc (.-cellIndex th))
           start-x   (.-clientX e)
           start-w   (js/Math.round (.-width (.getBoundingClientRect th)))
           width     (atom start-w)
           sheet     (.createElement js/document "style")
           apply!    (fn [w]
                       (let [px (str w "px !important")]
                         ;; the header keeps overflow visible: its grip
                         ;; straddles the edge
                         (set! (.-textContent sheet)
                               (str "[data-table-resizing] > * > tr > :nth-child(" n "):not([colspan]) {"
                                    " width: " px "; min-width: " px "; max-width: " px ";"
                                    " box-sizing: border-box !important; }"
                                    " [data-table-resizing] > * > tr > td:nth-child(" n "):not([colspan]) {"
                                    " overflow: hidden !important; text-overflow: ellipsis !important; }"))))
           move      (fn [ev]
                       (reset! width (max 40 (js/Math.round (+ start-w (- (.-clientX ev) start-x)))))
                       (apply! @width))
           draggable (.getAttribute th "draggable")
           up        (atom nil)]
       ;; A draggable header (column reordering) would start a drag instead.
       (when draggable (.removeAttribute th "draggable"))
       (.setAttribute table "data-table-resizing" "")
       (.add (.-classList table) "table-resizing")
       (apply! start-w)
       (.appendChild (.-head js/document) sheet)
       (reset! up (fn [_]
                    (.removeEventListener js/window "pointermove" move)
                    (.removeEventListener js/window "pointerup" @up)
                    (.removeEventListener js/window "pointercancel" @up)
                    (.remove sheet)
                    (.removeAttribute table "data-table-resizing")
                    (.remove (.-classList table) "table-resizing")
                    (when draggable (.setAttribute th "draggable" draggable))
                    (when (and tap? (= @width start-w) (double-tap? grip))
                      (on-resize #?(:squint "content-width" :cljs :content-width)))
                    (when (not= @width start-w)
                      ;; The click ending the drag must not reach the header.
                      (let [swallow (fn [ev] (.stopPropagation ev) (.preventDefault ev))]
                        (.addEventListener js/window "click" swallow #js {:capture true :once true})
                        (js/setTimeout (fn [] (.removeEventListener js/window "click" swallow #js {:capture true})) 0))
                      (on-resize @width))))
       (.addEventListener js/window "pointermove" move)
       (.addEventListener js/window "pointerup" @up)
       (.addEventListener js/window "pointercancel" @up))))

(defn col-resize
  "The grip on a header cell's right edge: drag it to resize the column
   (`on-resize` gets the width in px), double-click (double-tap on touch)
   it to fit the column to its content (`on-resize` gets :content-width).
   Put it last in the <th>. It straddles the edge, and hovering a header
   shows both of its edges' grips; on touch screens they always show.

   Props:
     :on-resize - (fn [width]) a number of px or :content-width
     :title     - tooltip (default says both)
     :class     - additional CSS classes"
  [{:keys [on-resize title class]}]
  (let [th    (fn [e] (.closest (.-currentTarget e) "th"))
        down  (fn [e] #?(:cljs (start-col-resize! e (th e) on-resize) :clj nil))
        fit   (fn [e]
                (.stopPropagation e)
                (.preventDefault e)
                (on-resize #?(:squint "content-width" :cljs :content-width :clj :content-width)))
        stop  (fn [e] (.stopPropagation e))
        title (or title "Drag to resize, double-click to fit the content")]
    #?(:squint [:span {:class (cond-> "table-col-resize" class (str " " class))
                       :title title :aria-hidden "true"
                       :on-pointerdown down :on-dblclick fit :on-click stop}]
       :cljs   [:span {:class (cond-> ["table-col-resize"] class (util/conj-classes class))
                       :title title :aria-hidden "true"
                       :on {:pointerdown down :dblclick fit :click stop}}]
       :clj    nil)))

(defn- width-at
  "The width of column `i` in `widths` (a vector, or a map by index)."
  [widths i]
  (when widths (get widths i)))

(defn table
  "Render a table element.

   Props:
     :headers   - vector of column header strings
     :rows      - vector of row vectors (each row is a vector of cell values)
     :variant   - nil, :striped, :bordered
     :widths    - column widths by index (a vector, or a map {index width}):
                  a number of px or :content-width, nil lays the column out
     :on-resize - (fn [index width]) makes the columns resizable: a grip on
                  each header's right edge, dragged (px) or double-clicked
                  (:content-width). The host keeps the widths
     :class     - additional CSS classes
     :attrs     - additional HTML attributes"
  [{:keys [headers rows variant widths on-resize class attrs] :as _props}]
  (let [th-cell (fn [i h]
                  (let [st (col-style (width-at widths i))]
                    (cond-> [:th (if st {:style st} {}) h]
                      on-resize (conj (col-resize {:on-resize (fn [w] (on-resize i w))})))))
        td-cell (fn [i cell]
                  (if-let [st (col-style (width-at widths i))]
                    [:td {:style st} cell]
                    [:td cell]))]
    #?(:squint
       (let [classes (cond-> (table-classes {:variant variant})
                       class (str " " class))
             base-attrs (merge {:class classes} attrs)]
         [:div {:class "table-wrapper"}
          [:table base-attrs
           (when (seq headers)
             [:thead
              (into [:tr] (map-indexed th-cell headers))])
           (into [:tbody]
                 (map (fn [row]
                        (into [:tr] (map-indexed td-cell row)))
                      rows))]])

       :cljs
       (let [cls (table-class-list {:variant variant})
             classes (cond-> cls class (conj class))
             base-attrs (merge {:class classes} attrs)]
         [:div {:class ["table-wrapper"]}
          [:table base-attrs
           (when (seq headers)
             [:thead
              (into [:tr] (map-indexed th-cell headers))])
           (into [:tbody]
                 (map (fn [row]
                        (into [:tr] (map-indexed td-cell row)))
                      rows))]])

       :clj
       (let [classes (cond-> (table-classes {:variant variant})
                       class (str " " class))
             base-attrs (merge {:class classes} attrs)]
         [:div {:class "table-wrapper"}
          [:table base-attrs
           (when (seq headers)
             [:thead
              (into [:tr] (map-indexed th-cell headers))])
           (into [:tbody]
                 (map (fn [row]
                        (into [:tr] (map-indexed td-cell row)))
                      rows))]]))))
