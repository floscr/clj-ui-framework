(ns dev.examples.task-rail
  (:require [dev.example :refer [example]]
            [ui.task-rail :as task-rail]
            [ui.empty-state :as empty-state]))

(def ^:private session
  "A session's sub-agents as an app has them: a tree. flat-branch puts a
   task's whole subtree on the one branch the rail shows."
  [{:id "w1" :prefix "Walkthrough" :title "finding the work" :status :done :age "18m"}
   {:id "w2" :prefix "Walkthrough" :title "linking the text to the diff" :status :done :age "14m"}
   {:id "w3" :prefix "Explain" :title "video explanation for how data flows through the rename" :status :unread :age "9m"}
   {:id "ask" :prefix "Ask" :title "do it" :status :running :age "6m"
    :children [{:id "vid" :title "rename-flow video" :model "fable" :status :running :age "4m"
                :children [{:id "frames" :title "render the frames" :model "haiku" :status :running :age "1m"}
                           {:id "vo" :title "voice-over script" :model "sonnet" :status :done :age "2m"}]}]}
   {:id "ask2" :prefix "Ask" :title "its not running" :status :ask}])

(defn- action [status]
  (task-rail/task-action (if (= :running status)
                           {:icon :circle-x :label "Stop task"}
                           {:icon :x :label "Dismiss"})))

(defn- row
  [{:keys [id prefix title status age model from]} active]
  (task-rail/task-row {:status status :prefix prefix :title title :meta age
                       :caption (if from (str "from " from (when model (str " · " model))) model)
                       :active (= id active) :href (str "#" id)}
                      (action status)))

(defn- rail [active]
  (apply task-rail/task-rail {}
         (task-rail/task-head {:icon :map-pin :title "Tokenscript interpreter PR #8 + penpot PR #13377"})
         (mapcat (fn [task]
                   (let [branch (task-rail/flat-branch task)]
                     (cond-> [(row task active)]
                       (seq branch) (conj (apply task-rail/task-branch {}
                                                 (map #(row % active) branch))))))
                 session)))

(defn- width [px & children]
  (into [:div {:style #?(:squint {"maxWidth" px}
                         :cljs   {:max-width px}
                         :clj    (str "max-width: " px ";"))}]
        children))

(def examples
  [(example :session "A session's sub-agents, one three layers deep, the open one tinted"
     (fn [] (width "320px" (rail "vid"))))

   (example :statuses "Every status: running breathes, an ask is ringed, a stopped task dashed"
     (fn []
       (width "320px"
              (task-rail/task-rail {}
                (task-rail/task-row {:status :running :title "running" :meta "6m"})
                (task-rail/task-row {:status :unread :title "done, not seen yet" :meta "9m"})
                (task-rail/task-row {:status :done :title "done" :meta "18m"})
                (task-rail/task-row {:status :ask :title "needs an answer"})
                (task-rail/task-row {:status :error :title "failed"})
                (task-rail/task-row {:status :stopped :title "stopped"})))))

   (example :narrow "In a 236px sidebar: titles and captions cut at the end"
     (fn [] (width "236px" (rail "frames"))))

   (example :empty "A session with no background work"
     (fn [] (empty-state/empty-state {:icon :inbox} "No background tasks.")))])
