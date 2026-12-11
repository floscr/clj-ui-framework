(ns ui.table-test
  (:require [clojure.test :refer [deftest is testing]]
            [ui.table :as table]))

(deftest table-class-list-test
  (testing "default table"
    (is (= ["table"] (table/table-class-list {}))))

  (testing "striped variant"
    (is (= ["table" "table--striped"] (table/table-class-list {:variant :striped}))))

  (testing "bordered variant"
    (is (= ["table" "table--bordered"] (table/table-class-list {:variant :bordered})))))

(deftest table-classes-test
  (testing "space-joined output"
    (is (= "table" (table/table-classes {})))
    (is (= "table table--striped" (table/table-classes {:variant :striped})))))

(deftest table-component-test
  (testing "renders a table with headers and rows"
    (let [result (table/table {:headers ["Name" "Email"]
                               :rows [["Alice" "alice@example.com"]
                                      ["Bob" "bob@example.com"]]})]
      ;; outer div.table-wrapper
      (is (= :div (first result)))
      (is (= "table-wrapper" (get-in result [1 :class])))
      ;; table element inside
      (let [tbl (nth result 2)]
        (is (= :table (first tbl)))
        (is (= "table" (get-in tbl [1 :class])))))))

(deftest col-style-test
  (testing "an unsized column has no style"
    (is (nil? (table/col-style nil))))
  (testing "a px column is fixed and ellipsizes"
    (is (= "width: 120px; min-width: 120px; max-width: 120px; box-sizing: border-box; overflow: hidden; text-overflow: ellipsis;"
           (table/col-style 120))))
  (testing ":content-width, also as a string (squint, JSON)"
    (is (= "width: auto; min-width: max-content; max-width: none;"
           (table/col-style :content-width)
           (table/col-style "content-width")))
    (is (table/content-width? "content-width"))
    (is (not (table/content-width? 120)))))

(deftest col-move-attrs-test
  (is (= {:data-col-movable "true"} (table/col-move-attrs {:on-move (fn [_ _])})))
  (testing "table/table marks every header movable with :on-move"
    (let [[_ _ [_ _ [_ head]]] (table/table {:headers ["A" "B"] :rows [] :on-move (fn [_ _])})]
      (is (= [:th {:data-col-movable "true"} "A"] (second head))))))

(deftest table-widths-test
  (let [result (table/table {:headers ["Name" "Email"]
                             :rows [["Alice" "alice@example.com"]]
                             :widths {1 200}})
        tbl (nth result 2)
        [_ _ head body] tbl
        [_ th0 th1] (second head)
        [_ [_ td0 td1]] body]
    (testing "only the sized column's cells carry a width"
      (is (= {} (second th0)))
      (is (re-find #"width: 200px" (get-in th1 [1 :style])))
      (is (= [:td "Alice"] td0))
      (is (re-find #"width: 200px" (get-in td1 [1 :style]))))))
