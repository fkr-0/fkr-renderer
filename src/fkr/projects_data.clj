(ns fkr.projects-data
  "Compatibility macro surface for project data prepared by fkr.content-ingest."
  (:require [fkr.content-cache :as cache]
            [fkr.config-io :as cio]))

(defmacro project-data [] (cache/projects))

(defmacro project-data-when-enabled []
  (if (true? (cio/get-optional-config-value :enable-projects true))
    (cache/projects)
    []))
