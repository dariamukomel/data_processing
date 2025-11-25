(ns run-task-c4
  (:require [task-c4 :as t]))

(defn -main [& _]
  (println "Старт")
  (t/start) 
  (flush)

  
  (read-line)
  (println "Останавливаем источники через (task-c4/stop)")
  (t/stop)

  
  (flush)

 
  (read-line)
  (println "Выполняем (shutdown-agents)")
  (shutdown-agents))

