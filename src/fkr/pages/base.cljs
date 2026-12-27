;; == fkr-site/src/fkr/pages/base.cljs ==
(ns fkr.pages.base
  "Base page that wraps content in a single CssVarsProvider tree.
   Removes dual provider rendering; theme switching is a data-attr flip."
  (:require
   [clojure.string :as str]
   [reagent-mui.material.container :refer [container]]
   [reagent-mui.material.paper :refer [paper]]
   [fkr.pages.renderer :refer [render-body]]
   [fkr.theme :as theme]
   [fkr.toolbar :refer [floating-toolbar]]))

(def default-head-data
  {:title ". devblog"
   :description ". devblog"
   :author "fkr"
   :keywords ["code" "art" "life"]
   :comments false})

(def ^:private site-url "https://fkr.dev")
(def ^:private default-social-image (str site-url "/assets/header.jpg"))

(defn- absolute-canonical-url [canonical-path]
  (when (seq canonical-path)
    (str site-url
         (if (str/starts-with? canonical-path "/")
           canonical-path
           (str "/" canonical-path)))))

(defn- absolute-image-url [image]
  (let [image (or image default-social-image)]
    (cond
      (re-find #"^https?://" image) image
      (str/starts-with? image "/") (str site-url image)
      :else (str site-url "/" image))))

(defn- safe-json [value]
  ;; JSON-LD is emitted as script text, so protect the HTML parser as well as
  ;; JSON syntax. In particular, untrusted article text must not form </script>.
  (-> (js/JSON.stringify (clj->js value))
      (str/replace #"&" "\\u0026")
      (str/replace #"<" "\\u003c")
      (str/replace #">" "\\u003e")
      (str/replace "\u2028" "\\u2028")
      (str/replace "\u2029" "\\u2029")))

(defn- article-json-ld [{:keys [title description author canonical-url image-url article]}]
  (let [{:keys [published-time modified-time]} article]
    (cond-> {"@context" "https://schema.org"
             "@type" "BlogPosting"
             "headline" title
             "description" description
             "author" {"@type" "Person" "name" author}
             "image" image-url
             "mainEntityOfPage" {"@type" "WebPage" "@id" canonical-url}}
      (seq published-time) (assoc "datePublished" published-time)
      (seq modified-time) (assoc "dateModified" modified-time))))

(defn head-elements
  "Returns static <head> children for a page from optional `head-data` map.
   The template owns the actual <head> element; this only returns children tags."
  [head-data]
  (let [{:keys [title description author keywords comments canonical-path article image image-alt]}
        (merge default-head-data (or head-data {}))
        full-title (str ". devblog | " title)
        canonical-url (absolute-canonical-url canonical-path)
        image-url (absolute-image-url image)
        social-image-alt (or (not-empty image-alt) title)
        og-type (if article "article" "website")]
    [[:meta {:charset "UTF-8"}]
     [:title full-title]
     [:meta {:content description :name "description"}]
     [:meta {:content author      :name "author"}]
     [:meta {:content (str/join ", " keywords) :name "keywords"}]
     [:meta {:content "width=device-width, initial-scale=1" :name "viewport"}]
     [:link {:href "/assets/favicon.ico" :rel "shortcut icon" :type "image/x-icon"}]
     [:link {:href "/rss.xml"
             :rel "alternate"
             :type "application/rss+xml"
             :title ". devblog RSS feed"}]
     (when canonical-url
       [:link {:href canonical-url :rel "canonical"}])
     [:meta {:property "og:title" :content full-title}]
     [:meta {:property "og:description" :content description}]
     [:meta {:property "og:type" :content og-type}]
     [:meta {:property "og:site_name" :content ". devblog"}]
     (when canonical-url
       [:meta {:property "og:url" :content canonical-url}])
     [:meta {:property "og:image" :content image-url}]
     [:meta {:property "og:image:alt" :content social-image-alt}]
     (when-let [published-time (not-empty (:published-time article))]
       [:meta {:property "article:published_time" :content published-time}])
     (when-let [modified-time (not-empty (:modified-time article))]
       [:meta {:property "article:modified_time" :content modified-time}])
     [:meta {:name "twitter:card" :content "summary_large_image"}]
     [:meta {:name "twitter:title" :content full-title}]
     [:meta {:name "twitter:description" :content description}]
     (when canonical-url
       [:meta {:name "twitter:url" :content canonical-url}])
     [:meta {:name "twitter:image" :content image-url}]
     [:meta {:name "twitter:image:alt" :content social-image-alt}]
     (when (and article canonical-url)
       [:script {:type "application/ld+json"
                 :dangerouslySetInnerHTML
                 #js{:__html (safe-json (article-json-ld {:title title
                                                          :description description
                                                          :author author
                                                          :canonical-url canonical-url
                                                          :image-url image-url
                                                          :article article}))}}])
     (when comments
       [:script {:src "https://utteranc.es/client.js"
                 :repo "fkr-0/blog_articles"
                 "issue-term" "title"
                 :label "ArticleComments"
                 :theme "github-light"
                 :cross-origin "anonymous"
                 :async true}])]))

(defn render-content
  "Main page content inside a single theme tree. #contentbox remains for your JS."
  [content]
  [:<>
   [:a {:className "skip-link" :href "#main-content"} "Skip to main content"]
   [container {:id "cnt"
               :disableGutters true
               :maxWidth false
               :sx {:padding 0
                    :align-items "center"
                    :justify-content "center"
                    :justify-items "center"}}
    [floating-toolbar
     [:div {:id "contentbox"
            ;; Keep the full document out of a permanent compositor layer. About-mode
            ;; fades are user-triggered and do not need a page-sized will-change hint.
            :style {:display "block"
                    :transition "opacity 0.8s ease, transform 0.6s ease"}}
      [paper {:id "content-paper"
              :elevation 3
              :sx  {:p {:xs 2 :sm 3 :md 4}
                    :minHeight "100vh"}}
       [:main {:id "main-content" :tabIndex -1}
        content]]]]]])

(defn wrap-base
  ([content]
   ;; One CssVarsProvider for the whole page
   [theme/TP
    [render-content content]]))

(defn render [renderer]
  (let [body (render-body renderer)]
    (wrap-base body)))
;; == end/fkr-site/src/fkr/pages/base.cljs ==
