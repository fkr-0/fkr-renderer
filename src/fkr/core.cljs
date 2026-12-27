(ns fkr.core
  (:require
   [fkr.config :refer [config]]
   [fkr.lib.dev :refer [mount-root! init!]]
   [react]))

(defn init
  "Init function of the dev."
  []
  (init! (config)))

(defn ^{:after-load true, :dev/after-load true}
  mount []
  (mount-root! (config)))

;; Build entrypoint lives in `fkr.build` (node target).

