(ns fkr.lib.hiccup
  "Provides utility functions for processing Hiccup structures,
   specifically for resource expansion and path replacement during
   static site generation or development."
  (:require [clojure.string :as str]))

(def ^{:doc "Non-breaking space character."} nbsp "\u00A0")

(defn- hiccup-node?
  "Returns true when `x` looks like a single hiccup node vector."
  [x]
  (and (vector? x)
       (let [tag (first x)]
         (or (keyword? tag)
             (string? tag)
             (symbol? tag)
             (fn? tag)))))

(defn- expand-resources-inner
  "Internal helper for `expand-resources`. Recursively traverses hiccup.
   Returns a sequence of hiccup elements."
  [resources scripts hiccup]
  (cond
    (seq? hiccup) ; If it's a sequence, map over its elements and concatenate results
    (->> hiccup
         (map (partial expand-resources-inner resources scripts))
         (remove nil?)
         (apply concat))

    (contains? resources hiccup) ; If it's a key present in `resources` map
    (let [resource-val (get resources hiccup)
          ;; A resource can be either one hiccup node or a collection of nodes.
          expanded-resource-content
          (if (or (hiccup-node? resource-val)
                  (not (sequential? resource-val)))
            (expand-resources-inner resources scripts resource-val)
            (->> resource-val
                 (map (partial expand-resources-inner resources scripts))
                 (remove nil?)
                 (apply concat)))]
      (if (contains? scripts hiccup) ; If this resource key is also in `scripts` set
        ;; Wrap in dangerouslySetInnerHTML for inline scripts/styles
        [{:dangerouslySetInnerHTML {:__html (if (string? resource-val)
                                             resource-val
                                             (first expanded-resource-content))}}]
        expanded-resource-content))

    (not (vector? hiccup)) ; If it's a non-vector, non-seq, non-resource-key item (e.g., string, number)
    [hiccup] ; Wrap it in a sequence

    :else ; It's a hiccup vector [tag attrs? & children]
    (let [[tag & children] hiccup
          only-child (first children)
          only-resource? (and (= 1 (count children))
                              (contains? resources only-child)
                              (not (contains? scripts only-child)))
          resource-val (when only-resource? (get resources only-child))]
      (if (and only-resource?
               (hiccup-node? resource-val)
               (= tag (first resource-val)))
        (expand-resources-inner resources scripts resource-val)
        [(into [tag] ; Reconstruct the tag vector
               (->> children
                    (map (partial expand-resources-inner resources scripts))
                    (apply concat)
                    (remove nil?)))]))))

(defn expand-resources
  "Recursively walks through a `hiccup` structure. If an element is a key
   in the `resources` map, it's replaced by its corresponding value from the map.
   If the key is also present in the `scripts` set, the resource content is
   wrapped with `{:dangerouslySetInnerHTML {:__html ...}}`.
   This is used for inlining resources like CSS or JS snippets.
   Returns a single processed hiccup structure."
  [resources scripts hiccup]
  (first (expand-resources-inner resources scripts hiccup)))

(defn- replace-path
  "Transforms a given `path` (e.g., from an :href or :src attribute)
   based on the `page-route` and `config` options.
   - If `(:relative-paths config)` is true, converts `path` to be relative to `page-route`.
   - Otherwise, prefixes `path` with `(:path-prefix config)` (after removing leading '/')."
  [path page-route {:keys [relative-paths path-prefix]}]
  (if relative-paths
    ;; Calculate relative path
    (let [path-vector (filter seq (str/split path #"/")) ; filter seq to remove empty strings from leading/trailing slashes
          route-vector (filter seq (str/split page-route #"/"))
          ;; Find the number of common leading directory segments
          common-segment-count (loop [common-count 0
                                      p-vec path-vector
                                      r-vec route-vector]
                                 (if (and (seq p-vec) (seq r-vec) (= (first p-vec) (first r-vec)))
                                   (recur (inc common-count) (rest p-vec) (rest r-vec))
                                   common-count))
          ;; Number of '../' needed is depth of page-route minus common segments
          up-levels (- (count route-vector) common-segment-count)
          relative-prefix (apply str (repeat up-levels "../"))
          remaining-path-segments (str/join "/" (drop common-segment-count path-vector))]
      (str relative-prefix remaining-path-segments))
    ;; Prepend path-prefix while preserving exactly one slash between prefix and path.
    (let [prefix (or path-prefix "")
          clean-prefix (str/replace prefix #"/+$" "")
          clean-path (if (str/starts-with? path "/") path (str "/" path))]
      (str clean-prefix clean-path))))

(defn- replace-href-and-src
  "Checks :href and :src attributes in a tag's `attributes` map.
   If they start with '/', their paths are transformed using `replace-path`."
  [page-route config {:keys [href src] :as attributes}]
  (cond-> attributes
    (and (string? href) (str/starts-with? href "/")) (update :href replace-path page-route config)
    (and (string? src) (str/starts-with? src "/")) (update :src replace-path page-route config)))

(defn replace-paths
  "Recursively walks through a `hiccup` structure and modifies :href and :src
   attributes that start with '/' using the `replace-path` function.
   This is used to make absolute paths relative or prefix them for static site generation.
   `page-route` is the route of the current page being processed.
   `config` should contain `:relative-paths` (boolean) and/or `:path-prefix` (string)."
  [page-route {:keys [relative-paths path-prefix] :as config} hiccup]
  (cond
    ;; If no path transformation is configured, or if hiccup is already a map (e.g. style map), return as is.
    (or (not (or relative-paths path-prefix))
        (map? hiccup))
    hiccup

    (seq? hiccup) ; If it's a sequence, map over its elements
    (map (partial replace-paths page-route config) hiccup)

    (not (vector? hiccup)) ; If it's a non-vector, non-seq item (e.g., string, number)
    hiccup

    :else ; It's a hiccup vector [tag attrs? & children]
    (let [[tag & rest-of-hiccup] hiccup
          has-attrs? (map? (first rest-of-hiccup))
          attributes (if has-attrs? (first rest-of-hiccup) {})
          children (if has-attrs? (rest rest-of-hiccup) rest-of-hiccup)]
      (if-not has-attrs?
        ;; No attributes map, just process children
        (into [tag] (map (partial replace-paths page-route config) children))
        ;; Has attributes map, process it and then children
        (into [tag (replace-href-and-src page-route config attributes)]
              (map (partial replace-paths page-route config) children))))))
