(ns net.thegeez.browserchannel-test
  (:require [clojure.test :refer :all]
            [net.thegeez.browserchannel :as bc])
  (:import [net.thegeez.browserchannel ArrayBuffer Session BackChannel]
           [java.util.concurrent Callable]))

;; bc/schedule is hinted (^Callable f ^long secs); the primitive long
;; means call sites compile against IFn$OLO. A plain (fn [_ _]) stub
;; from with-redefs does not implement that interface and fails with
;; ClassCastException - hence this matching-hint stub.
(defn- noop-schedule [^Callable _f ^long _secs]
  nil)

(defn- empty-buffer []
  (ArrayBuffer. 0 0
                clojure.lang.PersistentQueue/EMPTY
                clojure.lang.PersistentQueue/EMPTY))

(defn- make-session
  ([id cap]
   (make-session id cap nil))
  ([id cap back-channel]
   (Session. id
             {:max-pending-bytes        cap
              :session-timeout-interval 120
              :heartbeat-interval       30
              :data-threshold           (* 10 1024)}
             back-channel
             (empty-buffer)
             nil nil)))

(defn- recording-writer
  "Returns an IResponseWrapper that appends every payload to `writes`
   and, if `t` is non-nil, throws `t` from `write`."
  [writes t]
  (reify bc/IResponseWrapper
    (write-head [_])
    (write     [_ data]
      (swap! writes conj data)
      (when t (throw t)))
    (write-raw [_ _])
    (write-end [_])))

;; --- ArrayBuffer ---

(deftest queue-and-outstanding-bytes
  (let [b0 (empty-buffer)
        b1 (bc/queue b0 "hello")
        b2 (bc/queue b1 "world!!")]
    (is (= 0  (bc/outstanding-bytes b0)))
    (is (= 5  (bc/outstanding-bytes b1)))
    (is (= 12 (bc/outstanding-bytes b2)))))

(deftest to-flush-drains-and-resets-outstanding
  (let [b               (-> (empty-buffer)
                            (bc/queue "a")
                            (bc/queue "bb"))
        [pending next-b] (bc/to-flush b)]
    (is (= 2 (count pending)))
    (is (= [[1 "a"] [2 "bb"]] (vec pending)))
    (is (nil? (bc/to-flush next-b)) "buffer is empty after to-flush")
    (is (= 0 (bc/outstanding-bytes next-b))
        "outstanding-bytes counts to-flush-arrays only")))

;; --- Session/queue-string overflow ---

(deftest queue-string-under-cap-keeps-session
  (with-redefs [bc/schedule noop-schedule]   ; avoid leaking scheduler tasks
    (let [s0 (make-session "test-under" 100)
          s1 (bc/queue-string s0 (apply str (repeat 50 "x")))
          s2 (bc/queue-string s1 (apply str (repeat 50 "x")))]
      (is (instance? Session s1))
      (is (instance? Session s2))
      (is (= 100 (bc/outstanding-bytes (:array-buffer s2)))))))

(deftest queue-string-overflow-closes-session
  (with-redefs [bc/schedule noop-schedule]
    (let [id     (str "test-overflow-" (System/nanoTime))
          closed (atom nil)
          _      (bc/add-listener id :close (fn [_req reason]
                                              (reset! closed reason)))
          s0     (make-session id 100)
          s3     (-> s0
                     (bc/queue-string (apply str (repeat 50 "x")))
                     (bc/queue-string (apply str (repeat 50 "x")))
                     (bc/queue-string (apply str (repeat 50 "x"))))]
      (is (nil? s3) "queue-string returns nil when the cap is exceeded (close returns nil)")
      (await bc/listeners-agent)
      (is (= "Buffer overflow" @closed)))))

;; --- flush-buffer catches Throwable ---

(deftest flush-buffer-catches-throwable-from-write
  ;; OutOfMemoryError extends Error, not Exception. A (catch Exception ...)
  ;; clause would NOT catch this - the exception would propagate out of
  ;; flush-buffer, the back-channel would stay set, and the surrounding
  ;; agent action would leave the session wedged (the production
  ;; "death spiral" the catch-Throwable change fixes). The assertions
  ;; below only run if flush-buffer actually swallows the Error.
  (with-redefs [bc/schedule noop-schedule]
    (let [writes (atom [])
          back   (BackChannel. (recording-writer writes (OutOfMemoryError. "synthetic"))
                               true   ; chunk
                               0)
          s0     (-> (make-session "test-oom" nil back)
                     (assoc :array-buffer (-> (empty-buffer)
                                              (bc/queue "payload"))))
          result (bc/flush-buffer s0)]
      (is (nil? (:back-channel result))
          "back-channel cleared even though write threw an Error")
      (is (= 1 (count @writes))
          "the throwing write was attempted exactly once"))))
