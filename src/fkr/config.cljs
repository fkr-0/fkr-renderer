
(ns fkr.config
  "Handles application configuration, data aggregation, and route generation.
   Reads primary configuration from config.edn in the project root."
  (:require-macros [fkr.macros :refer [blog-data load-db]]
                   [fkr.projects-data :refer [project-data project-data-when-enabled]]
                   [fkr.config-io :as cio]) ; For use in macros if they directly call config-io
  (:require
   [cljs.core]
   [fkr.config-io :as cio-cljs] ; Alias for ClojureScript usage
   [fkr.content-schema :as content-schema]
   [fkr.content-selection :as selection]
   [fkr.search-index :as search-index]
   [fkr.site-assembly :as assembly]
   [malli.core :as m]
   [malli.error :as me]
   [fkr.pages.about :as about]
   [fkr.pages.writing :as writing]
   [fkr.pages.art :as art]
   [fkr.pages.blog :as blog]
   [fkr.pages.explore :as explore]
   [fkr.pages.projects :as projects]
   [fkr.template :refer [template]]))

;; --- Malli Schemas for Data Validation ---

(def BlogPostSchema
  "Canonical blog post schema shared with the content prebuild."
  content-schema/blog-post-schema)

(def ArtItemSchema
  "Canonical art item schema shared with the content prebuild."
  content-schema/art-item-schema)

(def AppConfigSchema
  "Schema for the main application configuration map returned by the `config` function."
  [:map
   [:resource-dir :string]
   [:target-dir :string]
   [:pages [:map-of :keyword
            [:map
             [:hiccups vector?] ; Basic check for Hiccup vector
             [:head {:optional true} vector?]
             [:output-dir :string]]]]
   [:routes [:vector any?]] ; Bidi route structure, can be complex
   [:default-route :keyword]
   [:default-template any?]
   [:search-index {:optional true} [:vector [:map
                                             [:title :string]
                                             [:url :string]
                                             [:content :string]]]]
   [:feed-items [:vector BlogPostSchema]]
   [:rss-feed-limit :int]
   [:exclude-files [:set :string]]
   [:exclude-dirs [:set :string]]])

(declare data art-items all-project-items project-items published-blog-files all-blog-files)

(def blog-item-ai-psych? selection/blog-item-ai-psych?)
(def project-linked-post-ids selection/project-linked-post-ids)
(def exclude-project-linked-blog-items selection/exclude-project-linked-blog-items)
(def static-page-blog-item? selection/static-page-blog-item?)
(def exclude-static-page-blog-items selection/exclude-static-page-blog-items)
(def public-blog-files selection/public-blog-files)
(def blog-search-documents selection/blog-search-documents)
(def released-project? selection/released-project?)
(def public-project? selection/public-project?)
(def public-projects selection/public-projects)

(def data (blog-data)) ; Macro now reads path from config.edn
(def bundled-blog-enabled?
  (true? (cio-cljs/get-optional-config-value :include-bundled-blog false)))
(def all-blog-files
  (mapv selection/annotate-blog-item
        (selection/dedupe-blog-items
         (selection/exclude-bundled-blog-items
          (filter selection/published-blog-item? (:files data))
          bundled-blog-enabled?))))

(def art-items (mapv #(update % :title selection/clean-art-title) (load-db)))
(def project-pages-enabled?
  (true? (cio-cljs/get-optional-config-value :enable-projects true)))
(def project-articles-enabled?
  (true? (cio-cljs/get-optional-config-value :include-project-articles false)))

(def raw-project-items
  (project-data))
(def art-page-size 100)

(def all-project-items
  (selection/attach-project-articles raw-project-items all-blog-files))

(def project-items
  (selection/public-projects all-project-items))

(def project-post-tags
  (selection/build-project-post-tags project-items))

(def published-blog-files
  ;; Hidden projects still suppress their linked articles from the
  ;; general blog unless project articles are explicitly enabled.
  (public-blog-files all-blog-files all-project-items project-articles-enabled?))

(def art-pagination-data
  (selection/paginate-art-items art-items art-page-size))

;; Declarative category setup. The category URL is derived from the map key to
;; avoid drift between routes like :blog and explicit strings like "blog".
(def browse-data
  {:blog published-blog-files :art art-items
   :projects (when project-pages-enabled? project-items)})

(def base-category-specs
  {:blog {:title "Blog"
          :item-renderer-factory blog/->BlogPageRenderer
          :landingfn blog/->BlogLandingPageRenderer
          :data {:browse browse-data
                 :items published-blog-files
                 :project-post-tags project-post-tags}}
   :archive {:title "Archive" :landingfn explore/->Archive :data browse-data}
   :writing {:title "Writing" :landingfn writing/->WritingLandingPageRenderer :data {}}
   :about {:title "About"
           :landingfn about/->AboutLandingPageRenderer
           :data data}
   :art {:title "Art"
         :item-renderer-factory art/->ArtPageRenderer
         :landingfn art/->ArtLandingPageRenderer
         :data {:items (into (:overview-items art-pagination-data)
                             (:detail-items art-pagination-data))
                :landing (:landing art-pagination-data)}}})

(def category-specs
  (cond-> base-category-specs
    project-pages-enabled?
    (assoc :projects {:title "Projects"
                      :item-renderer-factory projects/->ProjectPageRenderer
                      :landingfn projects/->ProjectsLandingPageRenderer
                      :data {:items project-items}})))

;; A map defining the content categories of the site. Each key is a category
;; keyword, and each value is a CategoryImpl instance whose URL subpath is
;; derived from that keyword.
(def categories
  (assembly/categories-from-specs category-specs))

(def pages
  (assembly/pages categories))

(def routes
  (assembly/routes categories (cio-cljs/get-optional-config-value :default-route :blog)))

(defn config
  "Returns the main application configuration map, sourcing values from
   config.edn where appropriate and combining with generated page/route data.
   Validates the final configuration map against AppConfigSchema."
  []
  (let [generated-config {:resource-dir     (cio-cljs/get-config-value :resource-dir)
                          :target-dir       (cio-cljs/get-config-value :target-dir)
                          :pages            pages
                          :routes           routes
                          :default-route    (cio-cljs/get-config-value :default-route)
                          :default-template template
                          :search-index     (search-index/build {:blog-files published-blog-files
                                                                :art-items art-items
                                                                :project-items project-items
                                                                :projects-enabled? project-pages-enabled?})
                          :feed-items       published-blog-files
                          :rss-feed-limit   (cio-cljs/get-optional-config-value :rss-feed-limit 20)
                          :exclude-files    (cio-cljs/get-optional-config-value :exclude-files #{"index.html"})
                          :exclude-dirs     (cio-cljs/get-optional-config-value :exclude-dirs #{"js" "blog"})}]
    (if (m/validate AppConfigSchema generated-config)
      generated-config
      (throw (ex-info "Invalid application configuration"
                      {:errors (me/humanize (m/explain AppConfigSchema generated-config))})))))
