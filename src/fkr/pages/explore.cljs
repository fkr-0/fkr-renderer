(ns fkr.pages.explore
  (:require [fkr.editorial :as editorial]
             [fkr.pages.renderer :refer [PageRenderer]]
            [fkr.content-selection :as selection]
            [clojure.string :as str]))

(defn highlights [projects art]
  (let [sample (some #(when (= (:featured-project editorial/site) (:slug %)) %) projects)
        work (or (some #(when (= (:featured-art editorial/site) (:title %)) %) art) (first art))]
    [:section.fkr-picks {:aria-label "Selected work"}
     [:a {:href (editorial/href (first editorial/essays))}
      [:img {:src (:cover (first editorial/essays)) :width 800 :height 1131 :alt ""}]
      [:span [:small "Writing · Essay"] (:title (first editorial/essays))]]
     (when sample
       [:a {:href (str "/projects/" (:slug sample) "/")}
        [:span [:small "Project · Audio"] (:name sample)
         [:small (:featured-caption editorial/site)]]])
     (when work
       [:a {:href (str "/art/item/" (:id work) "/")}
        (when (seq (:image work)) [:img {:src (:image work) :alt ""}])
        [:span [:small "Art"] (or (:title work) "Gallery")]])]))

(defn- group-list [label entries]
  (when (seq entries)
    [:details
     [:summary label " · " (count entries)]
     [:ul (for [[href title] entries]
            ^{:key href} [:li [:a {:href href} title]])]]))

(defn- archive-content [data]
    (let [{:keys [blog projects art]} data
          posts (fn [items] (map (juxt :url :title) (selection/blog-search-documents items)))]
      [:section.fkr-archive
       [:h1 "Archive"]
       [:a {:href "/blog/"} "← Back to selections"]
       [group-list "Writing" editorial/links]
       [group-list "Blog" (posts (remove :ai-psych? blog))]
       [group-list "AI.PSYCH" (posts (filter :ai-psych? blog))]
       [group-list "Projects" (for [p (sort-by :name projects)]
                                [(str "/projects/" (:slug p) "/") (:name p)])]
       [group-list "Art" (for [a (sort-by :title art)]
                           [(str "/art/item/" (:id a) "/") (or (:title a) (str "Artwork " (:id a)))])]
       (when (seq projects)
         [:section [:h2 "Projects by topic"]
          (for [tag (sort (set (mapcat :tags projects)))]
            ^{:key (name tag)}
            [group-list (str/replace (name tag) "-" " ")
             (for [p projects :when (some #{tag} (:tags p))]
               [(str "/projects/" (:slug p) "/") (:name p)])])])]))

(defrecord Archive [data]
  PageRenderer
  (render-head [_] {:title "Archive" :description "Writing, articles, projects and art on fkr.dev"})
  (url [_] "archive")
  (page-key [_] :archive)
  (render-body [_] [archive-content data]))
