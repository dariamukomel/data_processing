(ns task-c6)

(def empty-map
  {:forward {}
   :backward {}})

(defn route
  [route-map from to price tickets-num]
  (let [tickets (ref tickets-num :validator (fn [state] (>= state 0))) 
        orig-source-desc       (or (get-in route-map [:forward from]) {})
        orig-reverse-dest-desc (or (get-in route-map [:backward to]) {})
        route-desc {:price price
                    :tickets tickets}
        source-desc       (assoc orig-source-desc to route-desc)
        reverse-dest-desc (assoc orig-reverse-dest-desc from route-desc)]
    (-> route-map
        (assoc-in [:forward from] source-desc)
        (assoc-in [:backward to] reverse-dest-desc))))

(def transact-cnt (atom 0))


(defn all-nodes 
  [route-map]
  (let [fw (:forward route-map)]
    (into (set (keys fw))
          (mapcat keys (vals fw)))))

(defn neighbors
  [route-map node]
  (let [dests (get-in route-map [:forward node])]
    (for [[dst {:keys [price tickets]}] dests
          :when (pos? @tickets)]
      [dst price])))
  
(defn reconstruct-path
  [prev from to]
  (loop [cur to
         acc (list to)]
    (if (= cur from)
      acc
      (if-let [p (get prev cur)]
        (recur p (cons p acc))
        nil))))

(defn dijkstra
  [route-map from to]
  (let [nodes (all-nodes route-map)
        inf   Double/POSITIVE_INFINITY
        dist0 (into {} (map (fn [n] [n inf]) nodes))
        dist0 (assoc dist0 from 0)]
    (loop [dist dist0
           prev {}
           unvisited nodes]
      (if (empty? unvisited)
        (let [d (get dist to inf)]
          (when (not (Double/isInfinite d))
            (when-let [path (reconstruct-path prev from to)]
              {:path path
               :price d})))
        (let [u  (apply min-key #(get dist % inf) unvisited)
              du (get dist u inf)]
          (cond 
            (Double/isInfinite du)
            (let [d (get dist to inf)]
              (if (Double/isInfinite d)
                nil
                (when-let [path (reconstruct-path prev from to)]
                  {:path path
                   :price d})))
            
            (= u to)
            (when-let [path (reconstruct-path prev from to)]
              {:path path
               :price du})

            :else
            (let [nbrs (neighbors route-map u)
                  [dist* prev*]
                  (reduce (fn [[d p] [v w]]
                            (let [alt (+ du w)]
                              (if (< alt (get d v inf))
                                [(assoc d v alt)
                                 (assoc p v u)]
                                [d p])))
                          [dist prev]
                          nbrs)]
              (recur dist* prev* (disj unvisited u)))))))))


(defn book-tickets
  [route-map from to]
  (if (= from to)
    {:path '() :price 0}
    (dosync 
     (swap! transact-cnt inc)
     (let [best-route (dijkstra route-map from to)]
       (if (nil? best-route)
         {:error :no-route}
         (let [{:keys [path price]} best-route
               legs (partition 2 1 path)] 
           (doseq [[a b] legs]
             (let [route-desc  (get-in route-map [:forward a b])
                   tickets-ref (:tickets route-desc)]
               (alter tickets-ref dec)))
           {:path path
            :price price}))))))


(def spec1
  (-> empty-map
      (route "City1" "Capital"    200 5)
      (route "Capital" "City1"    250 5)
      (route "City2" "Capital"    200 5)
      (route "Capital" "City2"    250 5)
      (route "City3" "Capital"    300 3)
      (route "Capital" "City3"    400 3)
      (route "City1" "Town1_X"    50 2)
      (route "Town1_X" "City1"    150 2)
      (route "Town1_X" "TownX_2"  50 2)
      (route "TownX_2" "Town1_X"  150 2)
      (route "Town1_X" "TownX_2"  50 2)
      (route "TownX_2" "City2"    50 3)
      (route "City2" "TownX_2"    150 3)
      (route "City2" "Town2_3"    50 2)
      (route "Town2_3" "City2"    150 2)
      (route "Town2_3" "City3"    50 3)
      (route "City3" "Town2_3"    150 2)))

(defn booking-future

  [route-map from to init-delay loop-delay]
  (future
    (Thread/sleep init-delay)
    (loop [bookings []]
      (Thread/sleep loop-delay)
      (let [booking (book-tickets route-map from to)]
        (if (booking :error)
          bookings
          (recur (conj bookings booking)))))))

(defn print-bookings [name ft]
  (println (str name ":") (count ft) "bookings")
  (doseq [booking ft]
    (println "price:" (booking :price) "path:" (booking :path))))

(defn run [] 
  (let [f1 (booking-future spec1 "City1" "City3" 0 5)
        f2 (booking-future spec1 "City1" "City2" 0 5)
        f3 (booking-future spec1 "City2" "City3" 10 5)]
    (print-bookings "City1->City3:" @f1)
    (print-bookings "City1->City2:" @f2)
    (print-bookings "City2->City3:" @f3)
    (println "Total (re-)starts:" @transact-cnt)))

;; чтобы можно было запускать clj -M -m task-c6
(defn -main [& _]
  (run))