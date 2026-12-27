(ns fkr.content-cache
  "Pure compile-time reader for the deterministic content snapshot created by
   fkr.content-ingest. Compilation must never query SQLite, Git, HTTP, or copy
   source assets itself."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [fkr.config-io :as cio]
            [fkr.content-schema :as schema]
            [malli.core :as m]
            [malli.error :as me]))

(def ^:private default-cache-path "target/fkr-content.edn")

(defn cache-path []
  (or (System/getenv "FKR_CONTENT_CACHE_PATH")
      (cio/get-optional-config-value :content-cache-path default-cache-path)))

(defn- load-cache! []
  (let [path (cache-path)
        file (io/file path)]
    (when-not (.exists file)
      (throw
       (ex-info
        (str "Content cache not found at " path
             ". Run `pnpm run content:prepare` before compiling the site.")
        {:path path :reason :content-cache-missing})))
    (let [cache (edn/read-string (slurp file))]
      (when-not (m/validate schema/content-cache-schema cache)
        (throw
         (ex-info
          (str "Invalid content cache at " path)
          {:path path
           :reason :content-cache-invalid
           :errors (me/humanize (m/explain schema/content-cache-schema cache))})))
      cache)))

(defonce ^:private cache* (delay (load-cache!)))

(defn blog-data [] (:blog-data @cache*))
(defn art-items [] (:art-items @cache*))
(defn projects [] (:projects @cache*))

(defn site [] (:site @cache*))
