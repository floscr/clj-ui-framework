(ns ui.task-rail-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [ui.task-rail :as task-rail]))

(defn- texts
  "Every string in a hiccup tree, in order."
  [tree]
  (filter string? (tree-seq coll? seq tree)))

(defn- find-class
  "The first element whose class string contains `cls`."
  [tree cls]
  (some #(when (and (vector? %) (map? (second %))
                    (some-> (:class (second %)) (str/split #" ") set (contains? cls)))
           %)
        (tree-seq coll? seq tree)))

(deftest task-row-class-list-test
  (testing "done is the default status"
    (is (= ["task-row" "task-row-done"] (task-rail/task-row-class-list {}))))
  (testing "status, interactive and active"
    (is (= ["task-row" "task-row-running" "task-row-interactive" "task-row-active"]
           (task-rail/task-row-class-list {:status :running :interactive true :active true}))))
  (testing "string statuses work like keywords (squint)"
    (is (= "task-row task-row-ask" (task-rail/task-row-classes {:status "ask"})))))

(deftest status-label-test
  (is (= "needs you" (task-rail/status-label :ask)))
  (is (= "failed" (task-rail/status-label :error)))
  (is (= "done" (task-rail/status-label nil)))
  (is (= (count task-rail/statuses) (count (distinct (map task-rail/status-label task-rail/statuses))))))

(deftest flat-branch-test
  (let [tree {:title "do it"
              :children [{:title "video"
                          :children [{:title "frames"}
                                     {:title "voice-over"
                                      :children [{:title "timing"}]}]}
                         {:title "notes"}]}]
    (testing "every descendant in reading order, without children"
      (is (= [{:title "video"}
              {:title "frames" :from "video"}
              {:title "voice-over" :from "video"}
              {:title "timing" :from "voice-over"}
              {:title "notes"}]
             (task-rail/flat-branch tree))))
    (testing "other keys"
      (is (= [{:name "b"} {:name "c" :from "b"}]
             (task-rail/flat-branch {:name "a" :kids [{:name "b" :kids [{:name "c"}]}]}
                                    {:children-key :kids :title-key :name}))))
    (testing "a leaf has an empty branch"
      (is (= [] (task-rail/flat-branch {:title "alone"}))))))

(deftest task-row-test
  (testing "a link stretched over the row, its status as words"
    (let [row (task-rail/task-row {:status :running :prefix "Ask" :title "do it" :meta "6m" :href "#ask"})]
      (is (= :div (first row)))
      (is (str/includes? (:class (second row)) "task-row-interactive"))
      (is (= "#ask" (:href (second (find-class row "task-row-open")))))
      (is (some #{", running"} (texts row)))
      (is (some #{"6m"} (texts row)))))
  (testing "an ask says so without a meta"
    (is (some #{"needs you"} (texts (task-rail/task-row {:status :ask :title "x"})))))
  (testing "a plain row has no interactive class"
    (is (not (str/includes? (:class (second (task-rail/task-row {:title "x"}))) "interactive"))))
  (testing "active marks aria-current"
    (is (= "true" (:aria-current (second (task-rail/task-row {:title "x" :active true}))))))
  (testing "trailing controls go into their own slot"
    (let [row (task-rail/task-row {:title "x" :meta "1m"} (task-rail/task-action {:label "Stop task"}))]
      (is (str/includes? (:class (second row)) "task-row-has-trailing"))
      (is (= "Stop task" (:aria-label (second (find-class row "task-action"))))))))

(deftest task-branch-test
  (let [branch (task-rail/task-branch {} (task-rail/task-row {:title "a"}) nil)]
    (is (= "listitem" (:role (second branch))))
    (is (= "list" (:role (second (find-class branch "task-branch-rows")))))
    (is (= 1 (count (drop 2 (find-class branch "task-branch-rows")))))))
