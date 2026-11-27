(ns ui.task-rail
  "Background work (agents, jobs, builds) as markers on one rail: a dot per
   task whose look says its state, a running one breathing. A task's own
   sub-tasks follow it on one flat branch, one step in; deeper ones stay on
   that branch and name the task that started them in their caption, so
   depth never costs width in a narrow sidebar. flat-branch turns a nested
   tree into that branch."
  (:require [clojure.string :as str]
            [ui.util :as util]
            [ui.icon :as icon]))

;; ── Pure helpers ────────────────────────────────────────────────────

(def statuses
  "The states a task-row knows, in the order a list usually wants them."
  [:running :ask :error :unread :done :stopped])

(defn status-label
  "Words for a status, for screen readers and as the default meta of the
   states that ask for attention: \"needs you\", \"failed\", \"stopped\"."
  [status]
  (case (some-> status util/kw-name)
    "running" "running"
    "ask"     "needs you"
    "error"   "failed"
    "unread"  "done, not seen yet"
    "stopped" "stopped"
    "done"))

(defn- attention-meta
  "The meta a row shows by itself when the caller gives none."
  [status]
  (case (some-> status util/kw-name)
    ("ask" "error" "stopped") (status-label status)
    nil))

(defn flat-branch
  "The sub-tasks of `node` as the one flat branch task-branch shows: every
   descendant in reading order (a task, then the tasks it started), without
   their own children. A task started by another sub-task gets :from, that
   task's title; the node's direct children have none.

   opts :children-key and :title-key name other keys than :children and
   :title."
  ([node] (flat-branch node nil))
  ([node {:keys [children-key title-key]}]
   (let [ck   (or children-key :children)
         tk   (or title-key :title)
         walk (fn walk [parent from]
                (mapcat (fn [child]
                          (cons (cond-> (dissoc child ck) from (assoc :from from))
                                (walk child (get child tk))))
                        (get parent ck)))]
     (vec (walk node nil)))))

(defn task-row-class-list
  "Classes for a row: its status, :active for the task in view,
   :interactive when it opens something."
  [{:keys [status active interactive]}]
  (cond-> ["task-row" (str "task-row-" (or (some-> status util/kw-name) "done"))]
    interactive (conj "task-row-interactive")
    active      (conj "task-row-active")))

(defn task-row-classes
  "Space-joined form of task-row-class-list."
  [opts]
  (str/join " " (task-row-class-list opts)))

;; ── Elements ────────────────────────────────────────────────────────

(defn- open-el
  "The row's text: an <a> with :href, a <button> with :on-click, else a
   <span>. A link or button stretches over the row (CSS ::after), so the
   row stays a <div> and trailing controls remain buttons of their own."
  [href on-click content]
  (cond
    href     (into [:a {:class "task-row-open" :href href}] content)
    on-click (into [:button #?(:squint {:class "task-row-open" :type "button" :on-click on-click}
                               :cljs   {:class ["task-row-open"] :type "button" :on {:click on-click}}
                               :clj    {:class "task-row-open" :type "button"})]
                   content)
    :else    (into [:span {:class "task-row-open"}] content)))

(defn task-rail
  "The rail: task-head, task-row and task-branch elements on one line.

   Props:
     :class - additional CSS classes
     :attrs - additional HTML attributes map

   Children are task-head, task-row and task-branch elements."
  [{:keys [class attrs] :as _props} & children]
  (into [:div (util/class-attrs ["task-rail"] class (merge {:role "list"} attrs))]
        (remove nil? children)))

(defn task-head
  "A quiet heading on the rail with an icon in place of a marker: what the
   tasks below work for (a document, a pull request, a buffer).

   Props:
     :icon     - icon keyword on the rail (default :map-pin)
     :title    - the heading, one line, truncated
     :href     - URL; the heading opens this link
     :on-click - click handler; the heading is a button (:cljs and :squint)
     :class    - additional CSS classes
     :attrs    - additional HTML attributes map"
  [{:keys [icon title href on-click class attrs] :as _props}]
  [:div (util/class-attrs (cond-> ["task-head"] (or href on-click) (conj "task-row-interactive"))
                          class (merge {:role "listitem"} attrs))
   [:span {:class "task-head-icon" :aria-hidden "true"}
    (icon/icon {:icon-name (or icon :map-pin) :size :sm})]
   (open-el href on-click [[:span {:class "task-row-title"} title]])])

(defn task-row
  "One task: its marker on the rail, the title (after a muted :prefix), a
   grey caption on the same line and the meta at the end. With :href or
   :on-click the whole row opens the task.

   Props:
     :status   - :running (breathing dot), :ask (needs an answer), :error,
                 :unread (finished, not seen yet), :done (default), :stopped
     :prefix   - the kind of task, muted before the title (\"Ask\", \"Review\")
     :title    - what the task does, truncated at the end
     :caption  - grey text after the title: the model, who started it
                 (\"from render video · haiku\")
     :meta     - trailing text, the age (\"4m\"); :ask, :error and :stopped
                 show their status words without it
     :active   - boolean; the task in view
     :href     - URL; the row opens this link
     :on-click - click handler; the row is a button (:cljs and :squint)
     :class    - additional CSS classes
     :attrs    - additional HTML attributes map

   Children are trailing controls (a stop or dismiss icon button); with a
   pointer they replace the meta while the row is hovered."
  [{:keys [status prefix title caption meta active href on-click class attrs] :as _props} & trailing]
  (let [trailing (remove nil? trailing)
        meta     (or meta (attention-meta status))
        base     (util/class-attrs (cond-> (task-row-class-list {:status status :active active
                                                                 :interactive (boolean (or href on-click))})
                                     (seq trailing) (conj "task-row-has-trailing"))
                                   class
                                   (merge {:role "listitem"} attrs))
        base     (cond-> base active (assoc :aria-current "true"))]
    (cond-> [:div base
             [:span {:class "task-row-marker" :aria-hidden "true"}]
             (open-el href on-click
                      (cond-> [(cond-> [:span {:class "task-row-title"}]
                                 prefix (conj [:span {:class "task-row-prefix"} prefix " · "])
                                 true   (conj title))]
                        caption (conj [:span {:class "task-row-caption"} caption])
                        true    (conj [:span {:class "sr-only"} (str ", " (status-label status))])))]
      meta            (conj [:span {:class "task-row-meta"} meta])
      (seq trailing)  (conj (into [:span {:class "task-row-trailing"}] trailing)))))

(defn task-action
  "A small icon button sized for a row's trailing slot: stop, dismiss.

   Props:
     :icon     - icon keyword (default :x)
     :label    - what it does, its aria-label and tooltip (\"Stop task\")
     :on-click - click handler (:cljs and :squint)
     :class    - additional CSS classes
     :attrs    - additional HTML attributes map"
  [{:keys [icon label on-click class attrs] :as _props}]
  [:button (merge (util/class-attrs ["task-action"] class
                                    (merge {:type "button" :aria-label label :title label} attrs))
                  (when on-click
                    #?(:squint {:on-click on-click}
                       :cljs   {:on {:click on-click}}
                       :clj    nil)))
   (icon/icon {:icon-name (or icon :x) :size :sm})])

(defn task-branch
  "The sub-tasks of the row above, one step in on a branch of their own.
   Every descendant sits on this one branch (see flat-branch); a deeper one
   names who started it in its :caption instead of indenting further.

   Props:
     :class - additional CSS classes
     :attrs - additional HTML attributes map

   Children are task-row elements."
  [{:keys [class attrs] :as _props} & rows]
  ;; a list item of the rail holding a list of its own
  [:div (util/class-attrs ["task-branch"] class (merge {:role "listitem"} attrs))
   (into [:div {:class "task-branch-rows" :role "list"}] (remove nil? rows))])
