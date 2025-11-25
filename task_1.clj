(require '[clojure.test :refer :all])

(defn strings-no-equal-adjacent
  [alphabet n]
  (let [extend-step
        (fn [strings]
          (reduce
           (fn [acc s]
             (let [last-ch (subs s (dec (count s)))]
               (concat acc
                       (map (fn [ch]
                              (str s ch))
                            (remove #(= last-ch %) alphabet)))))
           '()
           strings))]
    (cond
      (= n 1)
      (seq alphabet)

      :else
      (reduce
       (fn [strings _]
         (extend-step strings))
       (seq alphabet)
       (range (dec n))))))


(deftest length-1-returns-alphabet
  (is (= '("a" "b" "c")
         (strings-no-equal-adjacent '("a" "b" "c") 1))))

(deftest length-2-for-abc
  (let [res (strings-no-equal-adjacent '("a" "b" "c") 2)]
    (is (= 6 (count res)))
    (is (= #{"ab" "ac" "ba" "bc" "ca" "cb"} (set res)))))

(deftest length-3-for-abcd
  (let [res (strings-no-equal-adjacent '("a" "b" "c" "d") 3)]
    (is (= 36 (count res)))
    (is (every? (fn [s]
                  (every? (fn [[x y]] (not= x y))
                          (partition 2 1 s)))
                res))))

(deftest long-length-for-ab
  (let [res (strings-no-equal-adjacent '("a" "b") 10)]
    (is (= 2 (count res)))
    (is (= #{"ababababab" "bababababa"} (set res)))))

(deftest empty-alphabet
  (is (empty? (strings-no-equal-adjacent '() 5))))

(run-tests)
(println (strings-no-equal-adjacent '("a" "b" "c" "d") 3))



