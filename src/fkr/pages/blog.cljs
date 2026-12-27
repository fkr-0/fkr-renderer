(ns fkr.pages.blog
  "Provides PageRenderer implementations for blog landing and individual blog post pages."
  (:require
   [reagent.core :as r]
   [reagent-mui.material.typography :refer [typography]]
   [fkr.pages.explore :as explore]
   [fkr.components.breadcrumbs :refer [breadcrumbs]]
   [fkr.markdown :refer [article Img]] ; Changed from fkr.sidetypes
   [clojure.string :as str]
   [fkr.content-selection :as selection]
   [fkr.pages.renderer :refer [PageRenderer]] ; Simplified renderer requires
   [fkr.components.list-items :refer [render-post-list-item]]))

(defn- date-prefix [value]
  (some-> value (str/split #" +") first))

(defn- published-date [item]
  (some-> (:published-at item) (subs 0 10)))

(defn- updated-date [item]
  (some-> (:updated-at item) (subs 0 10)))

(defn- comment-attribute-values [content attribute]
  (->> (re-seq #"<!--[\s\S]*?-->" (or content ""))
       (mapcat #(re-seq #"([A-Za-z][A-Za-z0-9_-]*)=\"([^\"]*)\"" %))
       (keep (fn [[_ key value]]
               (when (= key attribute) value)))))

(defn- comment-attribute [content attribute]
  (first (comment-attribute-values content attribute)))

(defn- metadata-true? [value]
  (contains? #{"1" "true" "yes"} (some-> value str/lower-case str/trim)))

(defn- article-metadata [content]
  (let [tag-value (comment-attribute content "post-tags")]
    {:post-date (comment-attribute content "post-date")
     :post-description (comment-attribute content "post-description")
     :source-project (comment-attribute content "source-project")
     :hero-image (comment-attribute content "hero-image")
     :hero-alt (comment-attribute content "hero-alt")
     :hero-caption (comment-attribute content "hero-caption")
     :hero-placeholder? (metadata-true? (comment-attribute content "hero-placeholder"))
     :series-title (comment-attribute content "series-title")
     :series-root (comment-attribute content "series-root")
     :series-chapter (comment-attribute content "series-chapter")
     :tags (when (seq tag-value)
             (->> (str/split tag-value #",")
                  (map str/trim)
                  (remove str/blank?)
                  vec))}))

(defn strip-article-metadata-comments
  "Remove repository/editorial HTML comment records before Markdoc sees the article body.
   The renderer still parses those comments from the original source as metadata."
  [content]
  (-> (or content "")
      (str/replace #"(?m)^[ \t]*<!--[\s\S]*?-->[ \t]*(?:\r?\n)?" "")
      (str/replace #"\n{3,}" "\n\n")
      str/trim))

(defn- source-project-label [project]
  (case project
    "nilmsp" "NilMSP"
    "sample-lab" "Sample Lab"
    "android-infra" "Android Infra"
    "overtone-sampler" "Overtone Sampler"
    "arcade-runtime" "Arcade Runtime"
    "chatgpt-tooling" "ChatGPT Tooling"
    "fkr.dev-renderer" "fkr.dev Renderer"
    (some-> project (str/replace #"-" " "))))

(defn- series-child? [{:keys [series-title series-root series-chapter]}]
  (and (seq series-title) (seq series-root) (seq series-chapter)))

(defn- series-chapter-number [metadata]
  (let [parsed (js/parseInt (or (:series-chapter metadata) "") 10)]
    (if (js/isNaN parsed) 9999 parsed)))

(defn- chapter-prefixed-title [title chapter]
  (if (re-find #"^\d+\.\s+" (or title ""))
    title
    (str chapter ". " title)))

(defn- published-epoch [item]
  (let [raw (:published-at item)
        ms (when (seq raw) (.parse js/Date raw))]
    (if (and ms (not (js/isNaN ms))) ms -1)))

(defn- sorted-blog-items [items]
  ;; Unknown public dates are last; a converter's mtime is never a publish event.
  (sort-by (juxt published-epoch :post-id) #(compare %2 %1) items))

(defn- series-children-by-root [items]
  (->> items
       (filter #(series-child? (article-metadata (:content %))))
       (group-by #(-> % :content article-metadata :series-root))))

(defn- render-blog-list-entry [item project-tag children-by-root]
  (let [metadata (article-metadata (:content item))
        series? (series-child? metadata)
        children (get children-by-root (:post-id item))
        ordered-children (when (seq children)
                           (sort-by #(series-chapter-number
                                     (article-metadata (:content %)))
                                    children))
        series-title (or (:series-title metadata)
                         (some-> ordered-children
                                 first
                                 :content
                                 article-metadata
                                 :series-title))]
    (cond
      series?
      [:section {:className "blog-series-entry blog-series-entry--chapter"
                 :key (str "series-chapter-" (:post-id item))
                 :data-series-root (:series-root metadata)
                 :data-series-chapter (:series-chapter metadata)}
       [:div {:className "blog-series-entry__rail"
              :aria-hidden true}
        [:span {:className "blog-series-entry__rail-label"} "CH"]
        [:strong {:className "blog-series-entry__rail-number"}
         (:series-chapter metadata)]]
       [:div {:className "blog-series-entry__body"}
        [:div {:className "blog-series-entry__kicker"}
         [:span {:className "blog-series-entry__chapter-label"}
          (str "Chapter " (:series-chapter metadata))]
         [:span {:aria-hidden true} "·"]
         [:a {:className "blog-series-entry__series-link"
              :href (str "/blog/" (:series-root metadata))}
          (:series-title metadata)]]
        (render-post-list-item item "blog" {:project-tag project-tag})]]

      (seq ordered-children)
      [:section {:className "blog-series-entry blog-series-entry--overview"
                 :key (str "series-overview-" (:post-id item))
                 :data-series-root (:post-id item)}
       [:div {:className "blog-series-entry__overview-kicker"}
        [:span {:className "blog-series-entry__overview-label"} "Series overview"]
        (when (seq series-title)
          [:span {:className "blog-series-entry__overview-title"} series-title])
        [:span {:className "blog-series-entry__overview-count"}
         (str (count ordered-children) " chapters")]]
       (render-post-list-item item "blog" {:project-tag project-tag})]

      :else
      (render-post-list-item item "blog" {:project-tag project-tag}))))

(defrecord BlogLandingPageRenderer [data] ; data is the category-instance's :data field
  ;; "PageRenderer for the blog landing page, displaying a list of blog posts."
  PageRenderer
  (render-head [_this]
    {:title "Blog"
     :description "Blog posts on code, art, and other musings"
     :author "fkr"
     :keywords ["blog" "code" "art"]})
  (url [_this] "blog") ; Fixed URL for blog landing
  (page-key [_this] :blog-landing) ; Fixed key
  (render-body [this]
    (let [blog-files (or (get-in data [:items]) (get-in data [:files])) ; data is {:items [...]} or {:files [...]}
          project-post-tags (or (:project-post-tags data) {})
          blog-items blog-files
          children-by-root (series-children-by-root blog-items)
          ordered-items (sorted-blog-items blog-items)
          render-rows (fn [items]
                        (for [item items]
                          ^{:key (:post-id item)}
                          [:div (render-blog-list-entry item
                                                        (get project-post-tags (:post-id item))
                                                        children-by-root)]))
          dated (filter :published-at ordered-items)
          undated (remove :published-at ordered-items)
          series (filter :ai-psych? undated)
          archive (remove :ai-psych? undated)]
      [:div.blog-landing-page
       [:header.fkr-index-head
        [typography {:variant "h4" :component "h1" :color "inherit" :sx {:my 2}} "Selected work"]
        [:a {:href "/archive/"} "Browse archive →"]]
       [explore/highlights (get-in data [:browse :projects]) (get-in data [:browse :art])]
       [:h2 "Blog"]
       (render-rows dated)
       (when (seq series) [:section#ai-psych [:h2 "AI.PSYCH"] (render-rows series)])
       (when (seq archive) [:section [:h2 "Undated articles"] (render-rows archive)])])))

(defn- extract-title-from-content [content]
  (selection/clean-title (selection/first-heading-line content)))

(defn- extract-description-from-content [content]
  (let [lines (str/split-lines (strip-article-metadata-comments content))
        after-heading (drop-while #(re-find #"^\s*#" %) lines)
        first-para (->> after-heading
                        (drop-while str/blank?)
                        (take-while #(not (str/blank? %)))
                        (str/join " "))]
    (subs first-para 0 (min 160 (count first-para)))))

(defn- social-image-src [src]
  (let [src (some-> src str/trim (str/replace #"^<|>$" ""))]
    (cond
      (str/blank? src) nil
      (re-find #"^https?://" src) src
      (str/starts-with? src "/") src
      (str/starts-with? src "media/") (str "/" src)
      (str/starts-with? src "./media/") (str "/" (subs src 2))
      (str/starts-with? src "../media/") (str "/media/" (subs src 9))
      (str/starts-with? src "assets/") (str "/" src)
      :else nil)))

(defn- badge-image-src? [src]
  (or (str/includes? (or src "") "img.shields.io/")
      (boolean (re-find #"^https://github\.com/.+/actions/.+/badge\.svg(?:\?.*)?$" (or src "")))))

(defn- first-content-image [content]
  (->> (re-seq #"!\[([^\]]*)\]\(\s*(<?[^)\s>]+>?)\s*(?:\"([^\"]*)\")?\s*\)"
               (or content ""))
       (keep (fn [[_ alt src title]]
               (when-let [src (social-image-src src)]
                 {:src src
                  :alt (or alt "")
                  :caption title})))
       (remove #(badge-image-src? (:src %)))
       first))

(defn- explicit-hero-image [content]
  (let [{:keys [hero-image hero-alt hero-caption hero-placeholder?]}
        (article-metadata content)]
    (when-not hero-placeholder?
      (when-let [src (social-image-src hero-image)]
        {:src src
         :alt (or (not-empty hero-alt)
                  (not-empty hero-caption)
                  "")
         :caption hero-caption}))))

(defn- preview-image-details [content]
  (or (explicit-hero-image content)
      (first-content-image content)))

(defn- extract-hero-image [content]
  (some-> (preview-image-details content) :src))

(defrecord BlogPageRenderer [category-instance item-data]
  ;; "PageRenderer for an individual blog post page."
  PageRenderer
  (render-head [_this]
    (let [content (:content item-data)
          metadata (article-metadata content)
          title (extract-title-from-content content)
          series? (series-child? metadata)
          page-title (if series?
                       (str (chapter-prefixed-title title (:series-chapter metadata))
                            " — " (:series-title metadata))
                       title)
          preview-image (preview-image-details content)
          hero-image (extract-hero-image content)
          description (or (not-empty (:post-description metadata))
                          (extract-description-from-content content))
          keywords (vec (distinct (concat ["blog" "article"] (:tags metadata))))
          published (published-date item-data)]
      (cond-> {:title page-title
               :description description
               :author "fkr"
               :keywords keywords
               :article {:published-time published
                         :modified-time (updated-date item-data)}}
        hero-image (assoc :image hero-image
                          :image-alt (or (not-empty (:alt preview-image))
                                         title)))))
  (url [_this]
    (str ;; (get-in category-instance [:url])
     "/" (:post-id item-data))) ; Use category URL and item post-id
  (page-key [_this]
    (keyword (:post-id item-data)))
  (render-body [_this]
    ;; `article` function from fkr.markdown processes the Markdown string
    (let [content (:content item-data)
          body-content (strip-article-metadata-comments content)
          title (extract-title-from-content content)
          metadata (article-metadata content)
          explicit-hero (explicit-hero-image content)
          series? (series-child? metadata)
          source-project (:source-project metadata)
          display-date (published-date item-data)
          tags (:tags metadata)]
      [:div {:className "blog-post-page"
             :data-publication-source (some-> (:published-source item-data) name)
             :data-source-project source-project
             :data-series-root (:series-root metadata)
             :data-series-chapter (:series-chapter metadata)}
       [breadcrumbs {:parent-href "/blog"
                     :parent-label "Blog"
                     :current-label title}]
       (when (or series? source-project display-date (seq tags))
         [:header {:className "article-context"
                   :aria-label "Article context"}
          (when series?
            [:a {:className "article-context__series"
                 :href (str "/blog/" (:series-root metadata))}
             [:span {:className "article-context__series-label"} "Series"]
             [:strong {:className "article-context__series-title"}
              (:series-title metadata)]
             [:span {:className "article-context__series-chapter"}
              (str "Chapter " (:series-chapter metadata))]])
          [:div {:className "article-context__line"}
           (when source-project
             [:span {:className "article-context__project"}
              (source-project-label source-project)])
           (when display-date
             [:time {:className "article-context__date"
                     :dateTime display-date}
              display-date])]
          (when (seq tags)
            (into
             [:ul {:className "article-context__tags"
                   :aria-label "Article tags"}]
             (map-indexed
              (fn [idx tag]
                [:li {:className "article-context__tag"
                      :key (str "article-tag-" idx "-" tag)}
                 tag])
              tags)))])
       [:div {:className "prose-content"}
        (when explicit-hero
          (Img {:src (:src explicit-hero)
                :alt (or (not-empty (:alt explicit-hero)) title)
                :title (:caption explicit-hero)
                :image-index 0}))
        (article body-content
                 {:initial-image-index (if explicit-hero 1 0)})]])))
