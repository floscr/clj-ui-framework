(ns dev.examples.table
  (:require [dev.example :refer [example note column]]
            [ui.table :as table]))

(def examples
  [(example :basic "Basic"
     (fn []
       (table/table {:headers ["Name" "Email" "Role" "Status"]
                     :rows [["Alice Johnson" "alice@example.com" "Admin" "Active"]
                            ["Bob Smith" "bob@example.com" "Editor" "Active"]
                            ["Carol White" "carol@example.com" "Viewer" "Pending"]]})))
   (example :resizable "Resizable columns"
     (fn []
       (column
        (note "Email is 140px wide and ellipsizes; Role fits its content. Drag a header's right edge, double-click it to fit (the widths are logged, a host keeps them).")
        (table/table {:headers ["Name" "Email" "Role"]
                      :widths [nil 140 :content-width]
                      :on-resize #?(:squint (fn [i w] (js/console.log "resize" i w))
                                    :cljs   (fn [i w] (js/console.log "resize" i (str w)))
                                    :clj    (fn [_ _] nil))
                      :rows [["Alice Johnson" "alice.johnson@example.com" "Administrator"]
                             ["Bob Smith" "bob@example.com" "Editor"]]}))))])
