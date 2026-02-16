(ns shmetropolis.gui
  (:require [seesaw.core :as s]
            [seesaw.color :as sc]
            [seesaw.timer :as st]
            [shmetropolis.sequencer :as seq]
            [shmetropolis.midi :as midi]
            [clojure.string :as str]))

(s/native!)

(defonce stage-panels (atom []))
(defonce active-stage-timer (atom nil))

(defn- stage-panel [idx]
  (let [title (s/label :text (str "S" (inc idx)) :font {:size 10})
        pitch-slider (s/slider :min 0 :max 24 :value 0 :orientation :vertical :id (str "pitch-" idx))
        pulse-spinner (s/spinner :model (s/spinner-model 1 :from 1 :to 8 :by 1) :id (str "pulses-" idx))
        gate-mode (s/combobox :model ["Single" "Hold" "Repeat" "Rest"] :id (str "gate-" idx))
        panel (s/vertical-panel :items [title pitch-slider pulse-spinner gate-mode] :border 2)]
    
    (s/config! pulse-spinner :font {:size 10})
    (s/config! gate-mode :font {:size 10})

    (s/listen pitch-slider :change 
      (fn [_] (seq/set-stage! idx (assoc (get-in @seq/state [:stages idx]) :pitch (s/value pitch-slider)))))
    
    (s/listen pulse-spinner :change 
      (fn [_] (seq/set-stage! idx (assoc (get-in @seq/state [:stages idx]) :pulses (s/value pulse-spinner)))))
    
    (s/listen gate-mode :selection 
      (fn [_] (let [mode (str/lower-case (str (s/selection gate-mode)))]
                (seq/set-stage! idx (assoc (get-in @seq/state [:stages idx]) :gate-mode (keyword mode))))))

    panel))

(defn- update-active-stage! []
  (let [current-idx (:current-stage-idx @seq/state)
        running? (:running? @seq/state)]
    (doseq [[idx p] (map-indexed vector @stage-panels)]
      (if (and running? (= idx current-idx))
        (s/config! p :background (sc/color :yellow))
        (s/config! p :background nil)))))

(defn- main-frame []
  (let [f (s/frame :title "ShMetropolis" :on-close :exit)
        start-btn (s/button :text "▶")
        stop-btn (s/button :text "■")
        bpm-spinner (s/spinner :model (s/spinner-model 120 :from 20 :to 400 :by 1))
        dir-combo (s/combobox :model ["Forward" "Reverse" "Pendulum" "Random"])
        root-combo (s/combobox :model ["C" "C#" "D" "D#" "E" "F" "F#" "G" "G#" "A" "A#" "B"])
        octave-combo (s/combobox :model [1 2 3 4 5 6])
        scale-combo (s/combobox :model ["Major" "Minor" "Dorian" "Phrygian" "Lydian" "Mixolydian" "Locrian" "Pentatonic"])
        sound-chk (s/checkbox :text "Int. Sound" :selected? true)
        
        panels (mapv stage-panel (range 8))
        stages-panel (s/horizontal-panel :items panels :border 2)]
    
    (reset! stage-panels panels)
    
    (s/listen start-btn :action (fn [_] (seq/start!)))
    (s/listen stop-btn :action (fn [_] (seq/stop!)))
    (s/listen bpm-spinner :change (fn [_] (seq/set-bpm! (s/value bpm-spinner))))
    (s/listen dir-combo :selection 
      (fn [_] (seq/set-direction! (keyword (str/lower-case (str (s/selection dir-combo)))))))
    
    (let [update-scale (fn [_] 
                        (let [root (keyword (s/selection root-combo))
                              scale (keyword (str/lower-case (str (s/selection scale-combo))))
                              octave (s/selection octave-combo)]
                          (seq/set-scale! scale root octave)))]
      (s/listen root-combo :selection update-scale)
      (s/listen octave-combo :selection update-scale)
      (s/listen scale-combo :selection update-scale))

    (s/listen sound-chk :action (fn [_] (midi/set-internal-sound! (boolean (s/selection sound-chk)))))

    (s/selection! octave-combo 3)
    (s/config! bpm-spinner :font {:size 10})

    (s/config! f :content
      (s/border-panel
        :north (s/flow-panel :items [start-btn stop-btn (s/label "BPM") bpm-spinner dir-combo root-combo (s/label "Oct") octave-combo scale-combo sound-chk] :hgap 5)
        :center stages-panel
        :border 5))

    ;; Start (or replace) UI update timer.
    (when-let [timer @active-stage-timer]
      (.stop ^javax.swing.Timer timer))
    (reset! active-stage-timer
      (st/timer (fn [_] (update-active-stage!))
                :delay 50))
    
    f))

(defn show! []
  (s/invoke-later
    (-> (main-frame)
        s/pack!
        s/show!)))
