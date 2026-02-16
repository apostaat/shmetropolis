(ns shmetropolis.midi
  (:require [overtone.midi :as midi])
  (:import [javax.sound.midi MidiSystem]))

(defonce midi-out-port (atom nil))
(defonce internal-synth (atom nil))
(defonce use-internal? (atom true))

(defn init-midi!
  []
  ;; Initialize Internal Synth
  (try
    (let [synth (MidiSystem/getSynthesizer)]
      (.open synth)
      (reset! internal-synth synth)
      (println "Internal MIDI Synthesizer initialized."))
    (catch Exception e
      (println "Warning: Failed to initialize internal synthesizer:" (.getMessage e))))
  
  ;; Initialize External MIDI
  (if-let [sink (first (midi/midi-sinks))]
    (do
      (println "Connecting to MIDI device:" (:name sink))
      (reset! midi-out-port (midi/midi-out sink)))
    (println "Warning: No external MIDI output device found!")))

(defn note-on [note velocity channel]
  (when @use-internal?
    (when-let [synth @internal-synth]
      (let [chan (aget (.getChannels synth) channel)]
        (.noteOn chan note velocity))))
  (when @midi-out-port
    (midi/midi-note-on @midi-out-port note velocity channel)))

(defn note-off [note channel]
  (when @use-internal?
    (when-let [synth @internal-synth]
      (let [chan (aget (.getChannels synth) channel)]
        (.noteOff chan note))))
  (when @midi-out-port
    (midi/midi-note-off @midi-out-port note channel)))

(defn all-notes-off [channel]
  (when @use-internal?
    (when-let [synth @internal-synth]
      (let [chan (aget (.getChannels synth) channel)]
        (.allNotesOff chan))))
  (when @midi-out-port
    (midi/midi-control @midi-out-port channel 123 0)))

(defn set-internal-sound! [enabled?]
  (reset! use-internal? enabled?))
