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
           ;; never narrower than the padding and one letter: below that
           ;; the column has no room left and looks gone
           min-w     (let [cs (js/getComputedStyle th)]
                       (js/Math.ceil (+ (js/parseFloat (.-paddingLeft cs))
                                        (js/parseFloat (.-paddingRight cs))
                                        (js/parseFloat (.-fontSize cs)))))
           width     (atom start-w)
           sheet     (.createElement js/document "style")
           apply!    (fn [w]
                       (let [px (str w "px !important")]
                         ;; the header's overflow stays the stylesheet's
                         ;; (a clip its grip reaches past)
                         (set! (.-textContent sheet)
                               (str "[data-table-resizing] > * > tr > :nth-child(" n "):not([colspan]) {"
                                    " width: " px "; min-width: " px "; max-width: " px ";"
                                    " box-sizing: border-box !important; text-overflow: ellipsis !important; }"
                                    " [data-table-resizing] > * > tr > td:nth-child(" n "):not([colspan]) {"
                                    " overflow: hidden !important; text-overflow: ellipsis !important; }"))))
           move      (fn [ev]
                       (reset! width (max min-w (js/Math.round (+ start-w (- (.-clientX ev) start-x)))))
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

#?(:cljs
   (defn- start-col-move!
     "Mouse-drag header `th` among its row's movable headers
      ([data-col-movable]). The column lifts out as a floating copy (its
      header and the cells on screen) that follows the pointer; where it was
      an empty slot stays, and the other columns slide aside so the slot is
      always where it would land (transforms in a style rule, no
      re-render). On release the copy settles into the slot and `on-move`
      gets (from to), positions among the movable headers. Escape cancels;
      near the scroller's edges the table scrolls. Starts after 4px, so a
      click stays a click."
     [e th on-move]
     (when (and (= "mouse" (.-pointerType e)) (zero? (.-button e))
                (not (.closest (.-target e) ".table-col-resize, input, button, a, label, select, textarea")))
       (let [table    (.closest th "table")
             scroller (or (.closest table ".table-wrapper") (.-parentElement table))
             sel      (fn [el] (str "[data-table-moving] > * > tr > :nth-child(" (inc (.-cellIndex el)) "):not([colspan])"))
             movable  (js/Array.from (.querySelectorAll (.-parentElement th) ":scope > [data-col-movable]"))
             n        (.-length movable)
             from     (.indexOf movable th)
             t-left   (fn [] (.-left (.getBoundingClientRect table)))
             ;; the columns as laid out at the start, relative to the table
             lefts    (.map movable (fn [h] (- (.-left (.getBoundingClientRect h)) (t-left))))
             widths   (.map movable (fn [h] (.-width (.getBoundingClientRect h))))
             w        (aget widths from)
             start-x  (.-clientX e)
             grab     (- start-x (.-left (.getBoundingClientRect th)))
             started  (atom false)
             settling (atom false)
             to       (atom from)
             sheet    (.createElement js/document "style")
             ghost    (atom nil)
             sum-w    (fn [a b] (reduce + 0 (map (fn [i] (aget widths i)) (range a b))))
             ;; the slot's offset from the column's own place
             slot-dx  (fn [t] (cond (> t from) (sum-w (inc from) (inc t))
                                    (< t from) (- (sum-w t from))
                                    :else 0))
             ;; where it lands: past how many other columns' middles the
             ;; pointer is
             to-at    (fn [x]
                        (let [rel (- x (t-left))]
                          (count (filter (fn [i] (and (not= i from)
                                                      (< (+ (aget lefts i) (/ (aget widths i) 2)) rel)))
                                         (range n)))))
             draw!    (fn []
                        (let [t @to]
                          (set! (.-textContent sheet)
                                (apply str
                                       (str (sel th) " { transform: translateX(" (slot-dx t) "px);"
                                            " background: color-mix(in oklch, var(--bg-2) 70%, transparent) !important;"
                                            " color: transparent !important; }"
                                            (sel th) " > * { visibility: hidden; }")
                                       (keep (fn [j]
                                               (let [dx (cond (and (< from t) (< from j) (<= j t)) (- w)
                                                              (and (> from t) (<= t j) (< j from)) w
                                                              :else 0)]
                                                 (when (and (not= j from) (not= dx 0))
                                                   (str (sel (aget movable j)) " { transform: translateX(" dx "px); }"))))
                                             (range n))))))
             build-ghost
             (fn []
               ;; a one-column copy of the table: the same classes on the
               ;; table, its rows and cells, so the app's styles still apply
               ;; (a group row's spanning cell becomes an empty one)
               (let [hr     (.getBoundingClientRect th)
                     top    (.-top hr)
                     bottom (min (.-bottom (.getBoundingClientRect table)) (.-innerHeight js/window))
                     g      (.createElement js/document "div")
                     t2     (.createElement js/document "table")
                     head   (.createElement js/document "thead")
                     body   (.createElement js/document "tbody")
                     idx    (.-cellIndex th)]
                 (set! (.-className g) "table-col-ghost")
                 (set! (.-left (.-style g)) (str (.-left hr) "px"))
                 (set! (.-top (.-style g)) (str top "px"))
                 (set! (.-width (.-style g)) (str (.-width hr) "px"))
                 (set! (.-height (.-style g)) (str (- bottom top) "px"))
                 (set! (.-className t2) (.-className table))
                 (.forEach (js/Array.from (.-rows table))
                           (fn [row]
                             (let [r (.getBoundingClientRect row)]
                               (when (and (< (.-top r) bottom) (> (.-bottom r) (- top 1)))
                                 (let [c   (aget (.-cells row) idx)
                                       own (and c (= (.-cellIndex c) idx) (not (.hasAttribute c "colspan")))
                                       tr  (.createElement js/document "tr")
                                       cl  (if own
                                             (.cloneNode c true)
                                             (.createElement js/document (if (= "THEAD" (.-tagName (.-parentElement row))) "th" "td")))]
                                   (set! (.-className tr) (.-className row))
                                   (set! (.-height (.-style tr)) (str (.-height r) "px"))
                                   (.appendChild tr cl)
                                   (.appendChild (if (= "THEAD" (.-tagName (.-parentElement row))) head body) tr))))))
                 (.appendChild t2 head)
                 (.appendChild t2 body)
                 (.appendChild g t2)
                 (.appendChild (.-body js/document) g)
                 g))
             place!   (fn [x]
                        (let [sr (.getBoundingClientRect scroller)
                              l  (max (.-left sr) (min (- (.-right sr) w) (- x grab)))]
                          (set! (.-left (.-style @ghost)) (str l "px"))))
             autoscroll! (fn [x]
                           (let [sr (.getBoundingClientRect scroller)]
                             (cond (< x (+ (.-left sr) 40)) (set! (.-scrollLeft scroller) (- (.-scrollLeft scroller) 14))
                                   (> x (- (.-right sr) 40)) (set! (.-scrollLeft scroller) (+ (.-scrollLeft scroller) 14)))))
             listeners (atom nil)
             finish!  (fn [commit?]
                        (reset! settling true)
                        (@listeners)
                        (let [g @ghost
                              t @to
                              dest (+ (t-left) (aget lefts from) (slot-dx t))]
                          (.add (.-classList g) "is-settling")
                          (set! (.-left (.-style g)) (str dest "px"))
                          (js/setTimeout
                           (fn []
                             (.remove g)
                             (.remove sheet)
                             (.removeAttribute table "data-table-moving")
                             (.remove (.-classList table) "table-moving")
                             (.remove (.-classList (.-documentElement js/document)) "table-col-dragging")
                             (when (and commit? (not= t from)) (on-move from t)))
                           160)))
             move     (fn [ev]
                        (when-not @settling
                          (when (and (not @started) (> (js/Math.abs (- (.-clientX ev) start-x)) 4))
                            (reset! started true)
                            (reset! ghost (build-ghost))
                            (.setAttribute table "data-table-moving" "")
                            (.add (.-classList table) "table-moving")
                            (.add (.-classList (.-documentElement js/document)) "table-col-dragging")
                            (.appendChild (.-head js/document) sheet)
                            (draw!))
                          (when @started
                            (autoscroll! (.-clientX ev))
                            (place! (.-clientX ev))
                            (let [t (to-at (.-clientX ev))]
                              (when (not= t @to)
                                (reset! to t)
                                (draw!))))))
             up       (fn [_]
                        (if @started
                          (do
                            ;; the click ending the drag must not reach the header
                            (let [swallow (fn [ev] (.stopPropagation ev) (.preventDefault ev))]
                              (.addEventListener js/window "click" swallow #js {:capture true :once true})
                              (js/setTimeout (fn [] (.removeEventListener js/window "click" swallow #js {:capture true})) 0))
                            (finish! true))
                          (@listeners)))
             cancel   (fn [_]
                        (if @started
                          (do (reset! to from) (draw!) (finish! false))
                          (@listeners)))
             key      (fn [ev] (when (= "Escape" (.-key ev)) (.preventDefault ev) (cancel ev)))]
         (when (>= from 0)
           (reset! listeners (fn []
                               (.removeEventListener js/window "pointermove" move)
                               (.removeEventListener js/window "pointerup" up)
                               (.removeEventListener js/window "pointercancel" cancel)
                               (.removeEventListener js/window "keydown" key true)))
           (.addEventListener js/window "pointermove" move)
           (.addEventListener js/window "pointerup" up)
           (.addEventListener js/window "pointercancel" cancel)
           (.addEventListener js/window "keydown" key true))))))

(defn col-move-attrs
  "Attributes that make a header cell movable: drag it with the mouse among
   the row's other movable headers, `on-move` gets (from to), their
   positions among the movable headers (the host reorders its columns).
   Merge them into the <th>'s attributes; headers without them (a leading
   select column, a trailing menu column) stay put. Touch has no drag here
   (a long press is the platform's menu): offer Move left / right there.

   Props:
     :on-move - (fn [from to])"
  [{:keys [on-move]}]
  (let [down (fn [e] #?(:cljs (start-col-move! e (.-currentTarget e) on-move) :clj nil))]
    #?(:squint {:data-col-movable "true" :on-pointerdown down}
       :cljs   {:data-col-movable "true" :on {:pointerdown down}}
       :clj    {:data-col-movable "true"})))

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
     :on-move   - (fn [from to]) makes the columns movable by dragging a
                  header (mouse); the host reorders :headers and :rows
     :class     - additional CSS classes
     :attrs     - additional HTML attributes"
  [{:keys [headers rows variant widths on-resize on-move class attrs] :as _props}]
  (let [th-cell (fn [i h]
                  (let [st (col-style (width-at widths i))]
                    (cond-> [:th (merge (if st {:style st} {})
                                        (when on-move (col-move-attrs {:on-move on-move})))
                             h]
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
