(require '[clojure.test :refer :all])



(defn pfilter 
  [pred coll {:keys [block-size parallelism]}]
  (let [empty-q clojure.lang.PersistentQueue/EMPTY]
    (letfn [(step [blocks futs]
              (lazy-seq
               (let [needed (max 0 (- parallelism (count futs)))
                     
                     [to-start remaining-blocks] (split-at needed blocks)
                     
                     futs (reduce (fn [q blk]
                                    (conj q
                                          (future
                                            
                                            (doall (filter pred blk)))))
                                  futs
                                  to-start)]
                 (if (pos? (count futs))
                   (let [head (peek futs)
                         tail (pop futs)]
                     
                     (concat @head
                             (step remaining-blocks tail)))
                   '()))))]
      
      (step (partition-all block-size coll) empty-q))))



(deftest pfilter-finite-equals-filter
  (let [coll (range 1000)
        pred #(zero? (mod % 7))]
    (is (= (filter pred coll)
           (pfilter pred coll {:block-size 50 :parallelism 4})))))

(deftest pfilter-infinite-equals-filter
  (let [coll (range)
        pred odd?]
    (is (= (take 50 (filter pred coll))
           (take 50 (pfilter pred coll {:block-size 10 :parallelism 4}))))))

(deftest pfilter-single-thread-degenerate
  (let [coll (range 100)
        pred #(> % 50)]
    (is (= (filter pred coll)
           (pfilter pred coll {:block-size 10 :parallelism 1})))))

(deftest pfilter-small-blocks
  (let [coll (range 20)
        pred #(<= 5 % 14)]
    (is (= (filter pred coll)
           (pfilter pred coll {:block-size 3 :parallelism 3})))))


(run-tests)



(defn slow-pred 
  [x]
  (Thread/sleep 5)
  (zero? (mod x 2)))

(let [xs (range 80)]
  (println "Sequential filter (обычный filter):")
  (time (doall (filter slow-pred xs)))

  (println "Parallel filter (pfilter):")
  (time (doall (pfilter slow-pred xs {:block-size 10
                                      :parallelism 8})))

  (println "Первые 10 результатов pfilter:"
           (take 10 (pfilter even? (range)
                             {:block-size 16
                              :parallelism 4}))))
