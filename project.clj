(defproject shmetropolis "0.1.0-SNAPSHOT"
  :description "FIXME: write description"
  :url "https://example.com/FIXME"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :dependencies [[org.clojure/clojure "1.12.2"]
                 [overtone/midi-clj "0.5.0"]
                 [overtone/at-at "1.2.0"]
                 [seesaw "1.5.0"]]
  :managed-dependencies [[net.java.dev.jna/jna "5.18.1"]]
  :jvm-opts ^:replace []
  :main ^:skip-aot shmetropolis.core
  :target-path "target/%s"
  :profiles {:uberjar {:aot :all
                       :jvm-opts ["-Dclojure.compiler.direct-linking=true"]}})
