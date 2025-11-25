(ns task-c4)

(declare supply-msg)
(declare notify-msg)

(defn storage
  [ware notify-step & consumers] ;;продукт, через сколько готовых писать смс, фабрики которым надо
  (let [counter (atom 0 :validator #(>= % 0)), ;; чтобы в минус не уйти
        worker-state {:storage counter,
                    :ware ware,
                    :notify-step notify-step,
                    :consumers consumers}]
    {:storage counter,
     :ware ware,
     :worker (agent worker-state)}))

(defn factory
  [amount duration target-storage & ware-amounts]
  (let [bill (apply hash-map ware-amounts),
        buffer (reduce-kv (fn [acc k _] (assoc acc k 0)) 
                          {} bill), ;;из bill построить мапу с ресами но валюе по нулям
        worker-state {:amount amount,
                      :duration duration,
                      :target-storage target-storage,
                      :bill bill,
                      :buffer buffer}]
    {:worker (agent worker-state)}))

(defn source
  [amount duration target-storage]
   (new Thread
        (fn []
          (try
            (loop []
              (Thread/sleep duration)
              (send (target-storage :worker) supply-msg amount) ;;supply-msg это таска которую надо отправить агент потоку target-storage
              (recur)) ;;возврат на loop
            (catch InterruptedException _
              nil)))))

(defn supply-msg ;;поставка на склад
  [state amount]
  (swap! (state :storage) #(+ % amount)) 
  (let [ware (state :ware),
        cnt @(state :storage),                
        notify-step (state :notify-step),
        consumers (state :consumers)]
    ;;если cnt-amount меньше notify-step то int от деления 0 не пишем
    (when (and (> notify-step 0)
               (> (int (/ cnt notify-step))
                  (int (/ (- cnt amount) notify-step))))
      (println (.format (new java.text.SimpleDateFormat "hh.mm.ss.SSS") (new java.util.Date)) 
              "|" ware "amount: " cnt)) 
    (when consumers
      (doseq [consumer (shuffle consumers)]
        (send (consumer :worker) notify-msg ware (state :storage) amount))))
  state)    

(defn notify-msg
  [state ware storage-atom amount]
   (let [bill   (:bill state)
         buffer (:buffer state)
         need-per-ware (get bill ware)] 
     (if (nil? need-per-ware)
       state
       (let [already (get buffer ware 0) 
             need (max 0 (- need-per-ware already)) 
             want (min need amount) 
             taken   (if (pos? want)
                       (try
                         (swap! storage-atom
                                (fn [cnt] 
                                  (- cnt want)))
                         want
                         (catch IllegalStateException _
                           0))
                       0)
             ;; обновление буфура
             buffer1 (if (pos? taken)
                       (update buffer ware (fnil + 0) taken)
                       buffer)]
         
         (if (every? (fn [[w req]]
                       (>= (get buffer1 w 0) req))
                     bill)
           (do
             
             (Thread/sleep (:duration state))
             ;; вычитание использованных ресов
             (let [buffer2 (reduce-kv
                            (fn [b w req]
                              (update b w #(- % req)))
                            buffer1
                            bill)]
               
               (send (get-in state [:target-storage :worker])
                     supply-msg
                     (:amount state))
               
               (assoc state :buffer buffer2)))
           
           (assoc state :buffer buffer1))))))


(def safe-storage (storage "Safe" 1))
(def safe-factory (factory 1 3000 safe-storage "Metal" 3))
(def cuckoo-clock-storage (storage "Cuckoo-clock" 1))
(def cuckoo-clock-factory (factory 1 2000 cuckoo-clock-storage "Lumber" 5 "Gears" 10))
(def gears-storage (storage "Gears" 20 cuckoo-clock-factory))
(def gears-factory (factory 4 1000 gears-storage "Ore" 4))
(def metal-storage (storage "Metal" 5 safe-factory))
(def metal-factory (factory 1 1000 metal-storage "Ore" 10))
(def lumber-storage (storage "Lumber" 20 cuckoo-clock-factory))
(def lumber-mill (source 5 4000 lumber-storage))
(def ore-storage (storage "Ore" 10 metal-factory gears-factory))
(def ore-mine (source 2 1000 ore-storage))


(defn start []
  (.start ore-mine)
  (.start lumber-mill))


(defn stop []
  (.interrupt ore-mine)
  (.interrupt lumber-mill))



;; Запуск
;; clj -M -m run-task-c4