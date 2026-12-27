(ns fkr.build
  (:require [fkr.config :refer [config]]
            [fkr.lib.build :as build]))

(defn build []
  (build/build-web! (config)))
