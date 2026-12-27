(ns fkr.config-io
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            #?(:clj [clojure.java.io :as io])))

(def ^:private config-file-name "config.edn")

(defonce ^:private app-config (atom nil))

#?(:clj
   (defn- resolve-path [path-str]
     (if (str/starts-with? path-str "~/")
       (str (System/getProperty "user.home") (subs path-str 1))
       path-str))
   :cljs
   (defn- resolve-path [path-str]
     (if (str/starts-with? path-str "~/")
       (let [process (aget js/globalThis "process")
             env (when process (aget process "env"))
             home (or (when env (aget env "HOME"))
                      "~")]
         (str home (subs path-str 1)))
       path-str)))

#?(:cljs
   (def ^:private browser-default-config
     {:blog-path "~/blog_org/"
      :art-db-path "~/art/archive/images.db"
      :resource-dir "resources"
      :target-dir "build"
      :default-route :blog
      :enable-projects true
      :include-project-articles false
      :projects-path "resources/projects.edn"}))

#?(:clj
   (defn- read-config-from-file! []
     (let [config-file (io/file config-file-name)]
       (if (.exists config-file)
         (try
           (let [raw-config (edn/read-string (slurp config-file))]
             (into {} (for [[k v] raw-config]
                        (if (and (string? v) (or (str/includes? (name k) "-path") (str/includes? (name k) "-dir")))
                          [k (resolve-path v)]
                          [k v]))))
           (catch Exception e
             (throw (ex-info (str "Error reading or parsing " config-file-name ": " (.getMessage e))
                             {:file config-file-name :exception e}))))
         (throw (ex-info (str config-file-name " not found in project root. Please create it (e.g., by copying config.example.edn).")
                         {:path config-file-name})))))
   :cljs
   (defn- read-config-from-file! []
     (if (and (exists? js/require)
              (some? (some-> js/globalThis .-process .-versions .-node)))
       (let [fs (js/require "fs")]
         (if (.existsSync fs config-file-name)
           (try
             (let [raw-config (edn/read-string (.readFileSync fs config-file-name "utf-8"))]
               (into {} (for [[k v] raw-config]
                          (if (and (string? v) (or (str/includes? (name k) "-path") (str/includes? (name k) "-dir")))
                            [k (resolve-path v)]
                            [k v]))))
             (catch js/Error e
               (throw (ex-info (str "Error reading or parsing " config-file-name ": " (.-message e))
                               {:file config-file-name :exception e}))))
           (throw (ex-info (str config-file-name " not found in project root. Please create it (e.g., by copying config.example.edn).")
                           {:path config-file-name}))))
       ;; Browser/runtime fallback: avoid Node-only fs/require and keep dev UI functional.
       (into {}
             (for [[k v] browser-default-config]
               (if (and (string? v) (or (str/includes? (name k) "-path")
                                        (str/includes? (name k) "-dir")))
                 [k (resolve-path v)]
                 [k v]))))))

(defn get-config
  "Reads config.edn from the project root.
   Caches the configuration after the first read.
   Throws an ex-info if config.edn is not found or malformed."
  []
  (when (nil? @app-config)
    (reset! app-config (read-config-from-file!)))
  @app-config)

(defn get-config-value
  "Retrieves a specific value from the application configuration.
   Throws an ex-info if the key is not found in config.edn."
  [key]
  (let [config (get-config)
        value (get config key)]
    (if (some? value) ; Check for presence, not just truthiness, to allow false/nil as configured values if needed
      value
      (throw (ex-info (str "Missing required key '" key "' in " config-file-name ".")
                      {:key key :config-path config-file-name})))))

(defn get-optional-config-value
  "Retrieves an optional value from the application configuration.
   Returns default-value if the key is not found."
  [key default-value]
  (let [config (get-config)]
    (get config key default-value)))
