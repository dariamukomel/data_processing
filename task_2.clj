(require '[clojure.test :refer :all])


(defn sieve 
  [nums]
  (lazy-seq
   (when-let [s (seq nums)]
     (let [p (first s)]
       (cons p
             (sieve
              (remove #(zero? (mod % p))
                      (rest s))))))))

(def primes
  (sieve (iterate inc 2)))


(deftest first-10-primes-test
  (is (= [2 3 5 7 11 13 17 19 23 29]
         (take 10 primes))))

(deftest more-primes-test
  (is (= [2 3 5 7 11 13 17 19 23 29 31 37 41 43 47]
         (take 15 primes))))

(deftest primes-are-prime-test
  (let [ps (take 100 primes)]
    (is (every?
         (fn [p]
           (if (<= p 3)
             true
             (let [limit (inc (int (Math/sqrt p)))]
               (not-any? #(zero? (mod p %))
                         (range 2 limit)))))
         ps))))



(run-tests)

(println "First 20 primes:" (take 20 primes))
