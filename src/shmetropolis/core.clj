(ns shmetropolis.core
  (:require [shmetropolis.midi :as midi]
            [shmetropolis.gui :as gui])
  (:gen-class))

(defn -main
  "Main entry point for the Virtual Metropolis Sequencer."
  [& _args]
  (println "Starting ShMetropolis (MIDI-only)...")
  (midi/init-midi!)
  (gui/show!)
  (println "Sequencer is ready! Use the GUI to control it.")
  ;; Keep the main thread alive for the GUI
  @(promise))
