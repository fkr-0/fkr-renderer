(ns fkr.macros
  "Compatibility macro surface. All expensive content work moved to the explicit
   fkr.content-ingest prebuild; these macros only embed validated cached data."
  (:require [fkr.content-cache :as cache]))

(defmacro blog-data [] (cache/blog-data))
(defmacro load-db [] (cache/art-items))

(defmacro site-data [] (cache/site))
