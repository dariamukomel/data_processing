(ns task-dp
  (:require [clojure.pprint :as pp]))

(defn make-forks
  [n]
  (vec (repeatedly n #(ref {:taken? false
                            :uses   0}))))


(defn try-acquire-forks
  [left-fork right-fork tx-attempts]
  (dosync ;; открывает транзакцию, @ чтение, alter изменение
   (swap! tx-attempts inc)
   (if (or (:taken? @left-fork)
           (:taken? @right-fork))
     false
     (do 
       (alter left-fork
              (fn [{:keys [uses]}]
                {:taken? true
                 :uses   (inc uses)}))
       (alter right-fork
              (fn [{:keys [uses]}]
                {:taken? true
                 :uses   (inc uses)}))
       true))))


(defn philosopher
  [id left-fork right-fork think-ms eat-ms meals tx-attempts]
  (future
    (dotimes [_ meals]
      
      (Thread/sleep (long (rand-int (max 1 think-ms))))
      
      (loop []
        (when-not (try-acquire-forks left-fork right-fork tx-attempts) 
          (Thread/sleep 1)
          (recur)))
      
      (Thread/sleep (long (rand-int (max 1 eat-ms))))
      
      (dosync
       (alter left-fork  assoc :taken? false)
       (alter right-fork assoc :taken? false)))

    {:id id
     :meals meals}))


(defn run-simulation
  [{:keys [philosophers meals think-ms eat-ms]
    :or   {philosophers 5
           meals        20
           think-ms     50
           eat-ms       50}}]
  (let [n philosophers
        forks (make-forks n)
        tx-attempts (atom 0)
        start-ns (System/nanoTime)

        philos (doall
                (for [i (range n)]
                  (let [left-idx  i
                        right-idx (mod (inc i) n)
                        left (forks left-idx)
                        right (forks right-idx)]
                    (philosopher i left right think-ms eat-ms meals tx-attempts))))]
    
    (doseq [f philos] @f)

    (let [elapsed-ms (/ (double (- (System/nanoTime) start-ns)) 1e6)
          fork-uses  (mapv (fn [r] (:uses @r)) forks)
          success-tx (* n meals)
          attempts   @tx-attempts
          restarts   (max 0 (- attempts success-tx))]
      {:philosophers n
       :meals-per-philosopher meals
       :total-meals success-tx
       :elapsed-ms elapsed-ms
       :tx-attempts attempts
       :restarts restarts
       :fork-uses fork-uses})))


(defn -main
  [& _]
  (let [cfg {:philosophers 5
             :meals        50
             :think-ms     1
             :eat-ms       1}
        res (run-simulation cfg)]
    (pp/pprint res)))

;; Запуск
;; clj -M -m task-dp