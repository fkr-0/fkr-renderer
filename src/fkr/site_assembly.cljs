(ns fkr.site-assembly
  "Pure page/category assembly and route derivation for a prepared content model."
  (:require
   [fkr.pages.base :as base]
   [fkr.pages.renderer :refer
    [->CategoryImpl get-page-renderer get-subpath-items page-key render-head url]]))

(defn categories-from-specs [specs]
  (into {}
        (map (fn [[cat-key {:keys [title item-renderer-factory landingfn data]}]]
               [cat-key (->CategoryImpl title
                                        item-renderer-factory
                                        (name cat-key)
                                        landingfn
                                        data)]))
        specs))

(defn- landing-page-entry [cat-key category-instance]
  (let [landing-renderer (get-page-renderer category-instance)
        canonical-path (str "/" (name cat-key) "/")]
    {cat-key {:hiccups (base/render landing-renderer)
              :head (base/head-elements (assoc (or (render-head landing-renderer) {})
                                               :canonical-path canonical-path))
              :output-dir (str "land" (name cat-key))}}))

(defn- content-page-entry [cat-key item]
  (let [canonical-path (str "/" (name cat-key) (url item) "/")]
  {(page-key item) {:hiccups (base/render item)
                    :head (base/head-elements (assoc (or (render-head item) {})
                                                     :canonical-path canonical-path))
                    :output-dir (url item)}}))

(defn page-renderers [categories]
  (mapcat (fn [[_ category-instance]] (get-subpath-items category-instance)) categories))

(defn pages [categories]
  (let [landing-pages (into {}
                            (map (fn [[cat-key category-instance]]
                                   (landing-page-entry cat-key category-instance)))
                            categories)]
    (into landing-pages
          (mapcat (fn [[cat-key category-instance]]
                    (map #(content-page-entry cat-key %)
                         (get-subpath-items category-instance))))
          categories)))

(defn- item-routes [category-instance]
  (into {}
        (map (fn [item]
               [(str (url item)) (keyword (page-key item))]))
        (get-subpath-items category-instance)))

(defn routes [categories default-route]
  ["/"
   (reduce-kv
    (fn [acc cat-key category-instance]
      (assoc acc
             (name cat-key)
             (merge {"" cat-key} (item-routes category-instance))))
    {"" default-route}
    categories)])
