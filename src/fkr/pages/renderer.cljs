(ns fkr.pages.renderer
  (:require
   [clojure.string :as str]
   [reagent-mui.material.box :refer [box]]
   [reagent-mui.material.divider :refer [divider]]
   [reagent-mui.material.link :refer [link]]
   [reagent-mui.material.list :refer [list]]
   [reagent-mui.material.list-item-text :refer [list-item-text]]
   [reagent-mui.material.typography :refer [typography]]))

(defprotocol PageRenderer
  "Defines the contract for rendering all aspects of a single page."
  (render-head [this] "Returns Hiccup for the page's <head> section, or nil.")
  (page-key [this] "Returns a unique keyword identifier for this page, used in routing and page maps.")
  (url [this] "Returns the relative URL path for this page.")
  (render-body [this] "Returns Hiccup for the main content of the page's <body>."))

;; Define the Category protocol
(defprotocol Category
  "Abstracts over a collection of content items (e.g., blog posts, art pieces)
   and their collective representation, including landing pages and individual item pages."
  (get-subpath [this] "Returns the base URL subpath for this category (e.g., \"blog\").")
  (get-page-renderer [this] "Returns a PageRenderer instance for the category's landing page.")
  (data-items [this] "Returns a collection of raw data items belonging to this category.")
  (get-subpath-items [this] "Returns a collection of PageRenderer instances, one for each item in this category."))

(defn- default-landing-renderer [items title]
  (let [subposts (mapv (fn [item]
                         (let [uid (str (url item))]
                           [box {:elevate 0 :key (str "pape" uid)
                                 :sx {:flexDirection "row" :display "flex"}}
                            [list {:key (str "list" uid) :sx {:font-size "10px"}}
                             [typography {:key (str "head-" uid) :variant "h1"};:style {:line-height 1.35}}
                              [link {:key (str "link" uid) :color "secondary.main" :underline "none" :href (str  (url item))}
                               [list-item-text {:primary (str/replace (first (str/split (:content item) #"\n")) "# " "")}]]]
                       ;;     [list-item {:key (str "pub" (:post-id item))}
                       ;;       [list-item-text {:key (str "pubtx" (:post-id item)) }"Published: " (last (:modification-details item))]]
                       ;;     [list-item {:key (str "mod" (:post-id item))}
                       ;; [list-item-text {:key (str "modtx" (:post-id item)) }"Last modified: "  (:last-edit item)]]

                       ;; [list-item {:key (str "abs" (:post-id item))}
                       ;;   [list-item-text {:key (str "abstx" (:post-id item)) }"Abstract: "  ]]
                       ;; [list-item "Tags: "]
                             ][divider {:sx {:p 2} :key (str "div" uid)}]])) items)]
    [:<>
     [typography {:variant "h1"} title]
     [list {:sx {:flexDirection "column" :display "flex"}}
      subposts]]))

(defrecord DefaultLandingPageRenderer [title items category-url]
  ;; "A default PageRenderer implementation for category landing pages.
  ;;  - `title`: The title of the landing page.
  ;;  - `items`: A collection of PageRenderer instances for items in this category.
  ;;  - `category-url`: The base URL for this category."
  PageRenderer
  (render-head [_this] nil)
  (page-key [_this]
    (keyword (str category-url "-landing")))
  (url [this]
    category-url) ; The landing page URL is the category's base URL
  (render-body [this]
    (default-landing-renderer items title))) ; Pass items and title directly

;; Define a record that implements the Category protocol
(defrecord CategoryImpl [title item-renderer-factory url landingfn data]
  ;; "A concrete implementation of the Category protocol.
  ;;  - `title`: Display title for the category (e.g., \"Blog\").
  ;;  - `item-renderer-factory`: A function `(fn [category-instance item-data] ...)` that returns a PageRenderer for an individual item.
  ;;  - `url`: The base URL segment for this category (e.g., \"blog\").
  ;;  - `landingfn`: A function `(fn [category-data] ...)` that returns a PageRenderer for the category's landing page.
  ;;  - `data`: The raw data associated with this category (e.g., a map containing a list of blog posts or art items)."
  Category
  (get-subpath [this]
    url)
  (data-items [this]
    (if-let [items (get data :items)]
      items
      (let [files-data (get data :files [])]
        (if (seqable? files-data)
          (filterv #(and (map? %) (= (:category-str %) url)) files-data)
          []))))
  (get-subpath-items [this]
    (let [items (data-items this)
          factory item-renderer-factory] ; Use the renamed field
      (if (and factory (seq items))
        (mapv #(factory this %) items) ; Pass category instance (this) and item to the factory
        [])))
  (get-page-renderer [this]
    (if (some? landingfn)
      (landingfn data) ; Assuming landingfn expects the raw category data map
      (DefaultLandingPageRenderer. title (get-subpath-items this) url)))) ; Pass title, items, and url
;; [:data (get-subpath-items this) :title title :category this]))))
