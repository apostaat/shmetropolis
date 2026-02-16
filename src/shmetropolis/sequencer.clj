(ns shmetropolis.sequencer
  (:require [overtone.at-at :as at]
            [shmetropolis.midi :as midi]))

(defonce pool (at/mk-pool))

;; --- State ---

(defonce state (atom {:bpm 120
                      :running? false
                      :direction :forward
                      :scale :major
                      :root-note :C
                      :root-octave 3
                      :stages (vec (repeatedly 8 #(hash-map :pitch 0 :pulses 1 :gate-mode :single)))
                      :current-stage-idx 0
                      :pulse-in-stage 1
                      :pendulum-dir 1
                      :last-note-on nil}))

;; --- Helpers ---

(defn- get-next-idx [idx direction length pendulum-dir]
  (case direction
    :forward (mod (inc idx) length)
    :reverse (mod (dec idx) length)
    :random (rand-int length)
    :pendulum 
    (let [next-idx (+ idx pendulum-dir)]
      (cond
        (>= next-idx length) (dec idx)
        (< next-idx 0) (inc idx)
        :else next-idx))))

(defn- get-next-pendulum-dir [idx direction length pendulum-dir]
  (if (= direction :pendulum)
    (let [next-idx (+ idx pendulum-dir)]
      (cond
        (>= next-idx length) -1
        (< next-idx 0) 1
        :else pendulum-dir))
    pendulum-dir))

;; Scale Definitions
(def scale-patterns 
  {:major      [0 2 4 5 7 9 11]
   :minor      [0 2 3 5 7 8 10]
   :dorian     [0 2 3 5 7 9 10]
   :phrygian   [0 1 3 5 7 8 10]
   :lydian     [0 2 4 6 7 9 11]
   :mixolydian [0 2 4 5 7 9 10]
   :locrian    [0 1 3 5 6 8 10]
   :pentatonic [0 2 4 7 9]})

(def note-offsets {:C 0 :C# 1 :D 2 :D# 3 :E 4 :F 5 :F# 6 :G 7 :G# 8 :A 9 :A# 10 :B 11})

(defn- quantize [degree scale-key root-note root-octave]
  (let [root-midi (+ (get note-offsets root-note 0) (* 12 (inc root-octave)))
        pattern (get scale-patterns scale-key (:major scale-patterns))
        octave (quot degree (count pattern))
        note-idx (mod degree (count pattern))]
    (+ root-midi (nth pattern note-idx) (* 12 octave))))

;; --- Sequencer Logic ---

(defn- play-step! [beat]
  (let [{:keys [stages current-stage-idx pulse-in-stage scale root-note root-octave running? last-note-on]} @state]
    (when running?
      (let [stage (nth stages current-stage-idx)
            {:keys [pitch pulses gate-mode]} stage
            note (quantize pitch scale root-note root-octave)
            vel 100
            chan 0
            
            ;; Logic for advancing
            last-pulse? (>= pulse-in-stage pulses)
            
            ;; Gate Logic
            should-play? (case gate-mode
                           :hold (= pulse-in-stage 1) ;; Only start on first pulse
                           :repeat true
                           :single (= pulse-in-stage 1)
                           :rest false)]
        
        (when should-play?
          (when-not (and (= gate-mode :hold) (= last-note-on note))
            (midi/note-on note vel chan)
            (swap! state assoc :last-note-on note))
          
          ;; Schedule note off unless it's a hold that continues
          (when-not (and (= gate-mode :hold) (not last-pulse?))
            (let [duration-ms (if (= gate-mode :hold)
                                (* pulses (/ 60000.0 (:bpm @state))) ;; duration of all pulses
                                (/ 30000.0 (:bpm @state)))] ;; half beat
              (at/after duration-ms (fn [] 
                                      (midi/note-off note chan)
                                      (when (= note (:last-note-on @state))
                                        (swap! state assoc :last-note-on nil))) 
                        pool))))

        ;; Advance logic
        (if last-pulse?
          ;; Move to next stage
          (swap! state (fn [s]
                         (let [next-idx (get-next-idx (:current-stage-idx s) 
                                                     (:direction s) 
                                                     (count (:stages s)) 
                                                     (:pendulum-dir s))
                               next-pen-dir (get-next-pendulum-dir (:current-stage-idx s) 
                                                                  (:direction s) 
                                                                  (count (:stages s)) 
                                                                  (:pendulum-dir s))]
                           (assoc s 
                                  :current-stage-idx next-idx
                                  :pulse-in-stage 1
                                  :pendulum-dir next-pen-dir))))
          ;; Stay on same stage, increment pulse
          (swap! state update :pulse-in-stage inc))

        ;; Schedule next beat
        (let [beat-ms (/ 60000.0 (:bpm @state))]
          (at/after beat-ms #(play-step! (inc beat)) pool))))))

;; --- API ---

(defn start! []
  (when-not (:running? @state)
    (swap! state assoc :running? true :current-stage-idx 0 :pulse-in-stage 1 :last-note-on nil)
    (play-step! 0)))

(defn stop! []
  (swap! state assoc :running? false :last-note-on nil)
  (midi/all-notes-off 0))

(defn set-bpm! [bpm]
  (swap! state assoc :bpm (max 1 (int bpm))))

(defn set-stage! [idx m]
  (swap! state assoc-in [:stages idx] m))

(defn set-direction! [dir]
  (swap! state assoc :direction dir))

(defn set-scale! [scale-key root-note-key root-octave]
  (swap! state assoc :scale scale-key :root-note root-note-key :root-octave root-octave))
