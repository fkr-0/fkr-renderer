(ns fkr.pages.projects
  "Projects landing and detail pages with typed project metadata rendering."
  (:require
   [clojure.string :as str]
   [fkr.components.breadcrumbs :refer [breadcrumbs]]
   [fkr.markdown :refer [article]]
   [fkr.pages.renderer :as renderer]
   [fkr.project-showcase :as showcase]
   [reagent-mui.material.box :refer [box]]
   [reagent-mui.material.link :refer [link]]
   [reagent-mui.material.list :refer [list]]
   [reagent-mui.material.list-item :refer [list-item]]
   [reagent-mui.material.paper :refer [paper]]
   [reagent-mui.material.stack :refer [stack]]
   [reagent-mui.material.typography :refer [typography]]))

(defn- title-from-content [content]
  (-> (or content "")
      (str/split #"\n")
      first
      (str/replace #"^#\s*" "")
      (str/trim)))

(defn- day [date]
  (or (some-> date (str/split #"T") first)
      (some-> date (str/split #" ") first)
      ""))

(defprotocol ProjectType
  (metadata-items [this] "Structured metadata rows for project header section."))

(defn- humanize-keyword [value]
  (-> value name (str/replace #"-" " ")))

(defn- lifecycle-label [project]
  (-> project showcase/project-status :label))

(defn- portfolio-metadata-items [project]
  [{:label "Status" :value (lifecycle-label project)}
   {:label "Category" :value (-> (:category project) humanize-keyword str/capitalize)}
   {:label "Stack" :value (str/join ", " (:stack project))}])

(defn- release-metadata-items [project]
  (let [{:keys [version tag released-at]} (:release project)]
    (cond-> [{:label "Formal release"
              :value (if (:released? project) "Released" "Not tracked in this registry")}]
      (seq version) (conj {:label "Version" :value version})
      (seq tag) (conj {:label "Tag" :value tag})
      (seq released-at) (conj {:label "Release date" :value released-at})
      (seq (:tags project))
      (conj {:label "Tags"
             :value (->> (:tags project)
                         (map humanize-keyword)
                         sort
                         (str/join ", "))}))))

(defn- link-metadata-items [project]
  (mapv (fn [{:keys [kind label url]}]
          {:label (or label (-> kind humanize-keyword str/capitalize))
           :value url
           :href url})
        (:links project)))

(defrecord CodeProjectType [project]
  ProjectType
  (metadata-items [_]
    (let [code (:code project)
          commit (:last-commit code)
          commit-short (some-> (:hash commit) (subs 0 (min 7 (count (:hash commit)))))
          commit-label (cond
                         (and (seq commit-short) (seq (:date commit)))
                         (str commit-short " (" (day (:date commit)) ")")
                         (seq commit-short) commit-short
                         :else nil)]
      (cond-> []
        (seq (:repo-url code)) (conj {:label "Repo" :value (:repo-url code) :href (:repo-url code)})
        (seq commit-label) (conj {:label "Last Commit" :value commit-label})
        (number? (:loc code)) (conj {:label "LOC" :value (str (:loc code))})
        (seq (:docs-url code)) (conj {:label "Docs" :value (:docs-url code) :href (:docs-url code)})
        (seq (:site-url code)) (conj {:label "Site" :value (:site-url code) :href (:site-url code)})))))

(defrecord WritingProjectType [project]
  ProjectType
  (metadata-items [_]
    (let [writing (:writing project)
          commit (:last-commit writing)
          commit-short (some-> (:hash commit) (subs 0 (min 7 (count (:hash commit)))))
          commit-label (cond
                         (and (seq commit-short) (seq (:date commit)))
                         (str commit-short " (" (day (:date commit)) ")")
                         (seq commit-short) commit-short
                         :else nil)]
      (cond-> []
        (seq (:publication-url writing)) (conj {:label "Publication" :value (:publication-url writing) :href (:publication-url writing)})
        (seq (:series-url writing)) (conj {:label "Series" :value (:series-url writing) :href (:series-url writing)})
        (seq (:status writing)) (conj {:label "Status" :value (:status writing)})
        (number? (:word-count writing)) (conj {:label "Word Count" :value (str (:word-count writing))})
        (seq commit-label) (conj {:label "Last Commit" :value commit-label})
        (seq (:docs-url writing)) (conj {:label "Docs" :value (:docs-url writing) :href (:docs-url writing)})
        (seq (:site-url writing)) (conj {:label "Site" :value (:site-url writing) :href (:site-url writing)})))))

(defn- project-type [project]
  (case (:type project)
    :writing (->WritingProjectType project)
    :code (->CodeProjectType project)
    (->CodeProjectType project)))

(defn- project-readme-content [project]
  (or (get-in project [:code :readme-content])
      (get-in project [:writing :readme-content])))

(defn- project-changelog-content [project]
  (or (get-in project [:code :changelog-content])
      (get-in project [:writing :changelog-content])))

(defn- repo-url-subdirectory [source github-repo]
  (let [repo-url (:repo-url source)
        marker (str "https://github.com/" github-repo "/tree/")]
    (when (and (seq repo-url) (str/starts-with? repo-url marker))
      (let [tree-path (subs repo-url (count marker))
            parts (str/split tree-path #"/")]
        (when (> (count parts) 1)
          (str/join "/" (rest parts)))))))

(defn- parent-path [value]
  (let [parts (->> (str/split (or value "") #"/")
                   (remove str/blank?)
                   vec)]
    (when (> (count parts) 1)
      (str/join "/" (butlast parts)))))

(defn- join-repository-path [& values]
  (->> values
       (remove str/blank?)
       (str/join "/")))

(defn- project-repository-context [project content-kind]
  (let [source-key (if (= :writing (:type project)) :writing :code)
        source (get project source-key)
        github-repo (showcase/project-github-repo project)
        ref (get-in source [:last-commit :hash])
        content-path (case content-kind
                       :readme (or (:readme-path source) "README.md")
                       :changelog (or (:changelog-path source) "CHANGELOG.md")
                       nil)
        directory (join-repository-path
                   (repo-url-subdirectory source github-repo)
                   (parent-path content-path))]
    (when (and (seq github-repo) (seq ref))
      {:github-repo github-repo
       :ref ref
       :directory directory})))

(defn- metadata-panel [project]
  (let [items (concat (portfolio-metadata-items project)
                      (release-metadata-items project)
                      (link-metadata-items project)
                      (metadata-items (project-type project)))]
    [list {:className "project-metadata-list" :dense true}
     (for [{:keys [label value href]} items]
       ^{:key (str (:id project) "-" label)}
       [list-item {:disablePadding true :sx {:display "block" :mb 0.5}}
        [typography {:variant "body2" :component "div"}
         [:strong (str label ": ")]
         (if href
           [link {:href href :target "_blank" :rel "noreferrer" :underline "hover"} value]
           value)]])]))

(defn- logo-panel [project]
  (when (seq (:logo project))
    [box {:className "project-logo-wrap"
          :sx {:display "flex" :alignItems "center" :justifyContent "center" :minWidth "140px"}}
     [:img {:src (:logo project)
            :alt (str (:name project) " logo")
            :loading "lazy"
            :decoding "async"
            :style {:maxWidth "140px" :maxHeight "140px" :width "100%" :height "auto"}}]]))

(defn- project-overview-section [project]
  [:section {:className "project-overview-section"}
   [typography {:variant "body1" :component "p" :sx {:mt 2 :mb 1.5}}
    (:description project)]
   (when (seq (:features project))
     [:ul {:className "project-feature-list"}
      (for [feature (:features project)]
        ^{:key (str (:id project) "-feature-" feature)}
        [:li feature])])])

(defn- intro-section [project]
  (when (seq (:intro project))
    [:section {:className "project-intro-section"}
     (article (:intro project))]))

(defn- media-gallery [project]
  (when (seq (:media project))
    [:section {:className "project-media-section" :aria-labelledby "project-media-heading"}
     [typography {:variant "h5" :component "h2" :id "project-media-heading" :sx {:mt 2 :mb 1}} "Project media"]
     [:div {:className "project-media-grid"}
      (map-indexed
       (fn [index {:keys [src alt caption provenance kind]}]
         ^{:key index}
         [:figure {:className "project-media-figure" :data-media-kind (name kind)}
          [:a {:className "image-zoom-link" :href src :target "_blank" :rel "noopener"
               :data-image-lightbox "project" :data-image-caption caption :data-image-alt alt
               :aria-label (str "Open image viewer: " alt)}
           [:img {:src src :alt alt :loading "lazy" :decoding "async"}]]
          [:figcaption
           [:span {:className "project-media-caption"} caption]
           [:small {:className "project-media-provenance"} provenance]]])
       (:media project))]]))

(defn- case-study-link [project]
  (when-let [post-id (:case-study-post-id project)]
    (when-let [post (some #(when (= post-id (:post-id %)) %) (:articles project))]
      [:p {:className "project-case-study"}
       [link {:href (str "/blog/" post-id) :underline "always"}
        (str "Read the case study: " (:title post))]])))

(defn- public-document [project kind content]
  ;; Local checkouts are not public documentation servers.
  (article (str/replace content #"/home/[^/\s]+/" "~/")
           {:repository-context (or (project-repository-context project kind)
                                    {:local-only true})}))

(defn- changelog-section [project]
  (let [content (project-changelog-content project)]
    (when (seq content)
      [:section {:className "project-changelog-section"}
       [typography {:variant "h5" :component "h2" :sx {:mt 2}} "CHANGELOG"]
       (public-document project :changelog content)])))

(defn- readme-collapsible [project]
  (let [content (project-readme-content project)]
    (when (seq content)
      [:details {:className "project-readme-collapsible" :open false}
       [:summary "README.md"]
       (public-document project :readme content)])))

(defn- project-articles [project]
  [:section {:className "project-articles-list"}
   [typography {:variant "h5" :component "h2" :sx {:mt 2}} "Articles"]
   (if (seq (:articles project))
     [list {:dense true}
      (for [{:keys [post-id title date]} (:articles project)]
        ^{:key (str (:id project) "-article-" post-id)}
        [list-item {:disablePadding true :sx {:display "block" :mb 1}}
         [link {:href (str "/blog/" post-id) :underline "hover"}
          (str title " - " (day date))]])]
     [typography {:variant "body2"} "No linked articles."])])

(defn- project-detail-page [project]
  (let [github-repo (showcase/project-github-repo project)
        updated-at (showcase/project-updated-at project)
        loc (get-in project [:code :loc])]
    [:div {:className "project-detail-shell"}
     [breadcrumbs {:parent-href "/projects"
                   :parent-label "Projects"
                   :current-label (:name project)}]
     [paper {:className "project-detail-page"
             :data-project-live-stats "true"
             :data-github-repo github-repo
             :elevation 2
             :sx {:p {:xs 2 :sm 3}}}
      [typography {:variant "h3" :component "h1" :sx {:mb 2}} (:name project)]
      [stack {:direction {:xs "column" :md "row"}
              :spacing 2
              :alignItems {:xs "flex-start" :md "center"}
              :className "project-header-meta"}
       [logo-panel project]
       [metadata-panel project]]
      [box {:className "project-detail-stats"
            :sx {:display "flex" :gap 1.5 :flexWrap "wrap" :mt 2 :mb 1.5}}
       (when (seq updated-at)
         [box {:component "span" :sx {:fontSize "0.8rem" :opacity 0.8}}
          "Updated "
          [box {:component "time"
                :dateTime updated-at
                :data-project-stat "updated"}
           (day updated-at)]])
       (when (number? loc)
         [box {:component "span" :sx {:fontSize "0.8rem" :opacity 0.8}}
          (str loc " LOC")])
       (when (seq github-repo)
         [box {:component "span"
               :data-project-stat "stars"
               :sx {:fontSize "0.8rem" :opacity 0.8}}
          "Stars —"])]
      [project-overview-section project]
      (when (seq (:media project)) [media-gallery project])
      (when (:case-study-post-id project) [case-study-link project])
      [intro-section project]
      [changelog-section project]
      [readme-collapsible project]
      [project-articles project]]]))

(defrecord ProjectPageRenderer [category-instance project]
  renderer/PageRenderer
  ;; Item URLs stay category-relative; site assembly prefixes the Projects
  ;; category when it builds the Bidi route table.
  (url [_this] (str "/" (:slug project)))
  (page-key [_this] (keyword (str "project-" (:slug project))))
  (render-head [_this]
    {:title (str "Projects | " (:name project))
     :description (or (:summary project) (str "Project page for " (:name project)))
     :author "fkr"
     :keywords (vec (concat ["projects" (name (:type project)) (:slug project)]
                            (map humanize-keyword (:tags project))))})
  (render-body [_this]
    [project-detail-page project]))

(defn- project-rank [project]
  [(case (:status project)
     :active 0
     :experimental 1
     :archived 2
     3)
   (if (:featured? project) 0 1)
   (str/lower-case (:name project))])

(defn- grouped-projects [items]
  (mapv (fn [group]
          (update group :items #(vec (sort-by project-rank %))))
        (showcase/grouped-projects items)))

(defn- status-badge [project]
  (let [{:keys [key label]} (showcase/project-status project)]
    [box {:component "span"
          :className (str "project-card__status project-card__status--" (name key))
          :sx {:display "inline-flex"
               :alignItems "center"
               :px 0.9
               :py 0.3
               :borderRadius "999px"
               :fontSize "0.72rem"
               :fontWeight 800
               :letterSpacing "0.02em"
               :border "1px solid"
               :borderColor "divider"
               :opacity (if (= :archived key) 0.68 1)}}
     label]))

(defn- stack-badges [project]
  [box {:className "project-card__stack"
        :sx {:display "flex" :gap 0.75 :flexWrap "wrap"}}
   (for [technology (:stack project)]
     ^{:key (str (:id project) "-stack-" technology)}
     [box {:component "span"
           :className "project-card__stack-badge"
           :sx {:px 0.8
                :py 0.25
                :borderRadius "999px"
                :fontSize "0.72rem"
                :fontWeight 700
                :backgroundColor "action.hover"}}
      technology])])

(defn- landing-project-card [project]
  (let [{status-key :key} (showcase/project-status project)
        featured? (and (true? (:featured? project)) (= :active status-key))
        archived? (= :archived status-key)
        repo-url (get-in project [:code :repo-url])
        github-repo (showcase/project-github-repo project)
        updated-at (showcase/project-updated-at project)
        category (name (or (showcase/project-category project) :other))
        lifecycle (some-> (:status project) name)]
    [paper {:component "article"
            :className (str "project-card project-card--" (name status-key)
                            (when (and lifecycle (not= lifecycle (name status-key)))
                              (str " project-card--" lifecycle))
                            (when featured? " project-card--featured"))
            :data-project-id (:id project)
            :data-project-status (name status-key)
            :data-project-lifecycle lifecycle
            :data-project-category category
            :data-project-name (str/lower-case (:name project))
            :data-project-updated updated-at
            :data-github-repo github-repo
            :elevation (if featured? 3 1)
            :sx {:display "grid"
                 :gridTemplateRows "auto auto 1fr auto auto auto"
                 :gap 1.25
                 :p {:xs 1.5 :sm 2}
                 :minHeight (if featured? "270px" "245px")
                 :border "1px solid"
                 :borderColor (if featured? "primary.main" "divider")
                 :opacity (if archived? 0.62 1)
                 :transition "transform 160ms ease, box-shadow 160ms ease, border-color 160ms ease"
                 "&:hover, &:focus-within" {:transform "translateY(-3px)"
                                             :boxShadow 4}
                 "@media (prefers-reduced-motion: reduce)" {:transition "none"
                                                            "&:hover, &:focus-within" {:transform "none"}}}}
     [box {:sx {:display "flex" :alignItems "flex-start" :justifyContent "space-between" :gap 1.25}}
      [box {:sx {:display "flex" :alignItems "center" :gap 1.1 :minWidth 0}}
       [showcase/project-visual project]
       [link {:href (showcase/project-url project)
              :underline "hover"
              :sx {:fontSize "1.05rem" :fontWeight 850 :lineHeight 1.2}}
        (:name project)]]
      [status-badge project]]
     [typography {:variant "body2" :component "p" :sx {:m 0 :fontWeight 600}}
      (:summary project)]
     [typography {:variant "body2" :component "p" :sx {:m 0 :opacity 0.78}}
      (:description project)]
     [stack-badges project]
     [box {:className "project-card__stats"
           :sx {:display "flex" :gap 1.25 :flexWrap "wrap" :fontSize "0.75rem" :opacity 0.75}}
      (when (seq updated-at)
        [box {:component "span"}
         "Updated "
         [box {:component "time"
               :dateTime updated-at
               :data-project-stat "updated"}
          (day updated-at)]])
      (when (seq github-repo)
        [box {:component "span" :data-project-stat "stars"} "Stars —"])]
     [box {:sx {:display "flex" :alignItems "center" :gap 1.5 :flexWrap "wrap"}}
      [link {:href (showcase/project-url project) :underline "hover"} "Details"]
      (when (seq repo-url)
        [link {:href repo-url :target "_blank" :rel "noreferrer" :underline "hover"} "Repository"])
      (when-let [version (get-in project [:release :version])]
        [typography {:variant "caption" :component "span" :sx {:ml "auto"}}
         (str "v" version)])]]))

(defn- category-navigation [groups]
  [box {:component "nav"
        :className "projects-category-navigation"
        :aria-label "Project categories"
        :sx {:display "flex" :gap 1 :flexWrap "wrap" :mb 3}}
   (for [{:keys [tag title items]} groups]
     ^{:key (str "category-nav-" (name tag))}
     [link {:href (str "#projects-" (name tag))
            :underline "hover"
            :sx {:display "inline-flex"
                 :alignItems "center"
                 :gap 0.5
                 :px 1
                 :py 0.5
                 :borderRadius "999px"
                 :backgroundColor "action.hover"}}
      (str title " · " (count items))])])

(defn- projects-controls [groups]
  [box {:className "projects-controls"
        :data-project-controls "true"
        :style {:display "none"}
        :sx {:alignItems "center"
             :justifyContent "space-between"
             :gap 2
             :flexWrap "wrap"
             :mb 3}}
   [box {:component "div"
         :role "group"
         :aria-label "Filter projects by category"
         :sx {:display "flex" :gap 0.75 :flexWrap "wrap"}}
    [box {:component "button"
          :type "button"
          :data-project-filter "all"
          :aria-pressed "true"
          :sx {:appearance "none"
               :border "1px solid"
               :borderRadius "999px"
               :px 1.25
               :py 0.65
               :font "inherit"
               :fontWeight 750
               :cursor "pointer"}}
     "All"]
    (for [{:keys [tag title]} groups]
      ^{:key (str "category-filter-" (name tag))}
      [box {:component "button"
            :type "button"
            :data-project-filter (name tag)
            :aria-pressed "false"
            :sx {:appearance "none"
                 :border "1px solid"
                 :borderRadius "999px"
                 :px 1.25
                 :py 0.65
                 :font "inherit"
                 :fontWeight 750
                 :cursor "pointer"}}
       title])]
   [box {:component "label"
         :htmlFor "projects-sort"
         :sx {:display "inline-flex"
              :alignItems "center"
              :gap 0.75
              :fontSize "0.85rem"
              :fontWeight 750}}
    "Order"
    [box {:component "select"
          :id "projects-sort"
          :data-project-sort-control "true"
          :defaultValue "category"
          :sx {:minHeight "38px"
               :border "1px solid"
               :borderRadius "10px"
               :px 1
               :font "inherit"}}
     [:option {:value "category"} "Category"]
     [:option {:value "updated"} "Last update"]
     [:option {:value "name"} "Name"]]]])

(defn- portfolio-summary [items groups]
  (let [public-items (showcase/public-projects items)
        active-count (count (filter #(= :active (:status %)) public-items))]
    (str active-count " active projects across " (count groups) " categories · "
         (count public-items) " public projects")))

(defrecord ProjectsLandingPageRenderer [data]
  renderer/PageRenderer
  (url [_this] "projects")
  (page-key [_this] :projects-landing)
  (render-head [_this]
    {:title "Projects"
     :description "A categorized portfolio of active, experimental, and archived fkr.dev projects."
     :author "fkr"
     :keywords ["projects" "software" "portfolio"]})
  (render-body [_this]
    (let [items (:items data)
          groups (grouped-projects items)]
      [:section {:className "projects-landing-page"
                 :data-project-showcase "1"
                 :data-project-live-stats "true"}
       [typography {:variant "h3" :component "h1" :sx {:mb 1}} "Projects"]
       [typography {:variant "body1"
                    :component "p"
                    :className "projects-summary"
                    :sx {:mt 0 :mb 2 :opacity 0.78}}
        (portfolio-summary items groups)]
       [projects-controls groups]
       [category-navigation groups]
       (if (seq groups)
         (for [{:keys [tag title items]} groups]
           ^{:key (name tag)}
           [:section {:className "projects-category-group"
                      :id (str "projects-" (name tag))
                      :data-project-group "true"
                      :data-project-category (name tag)}
            [typography {:variant "h5" :component "h2" :sx {:mt 3 :mb 1.5}} title]
            [box {:className "projects-card-grid"
                  :sx {:display "grid"
                       :gridTemplateColumns "repeat(auto-fit, minmax(min(290px, 100%), 1fr))"
                       :alignItems "stretch"
                       :gap 1.5}}
             (for [project items]
               ^{:key (:id project)}
               [landing-project-card project])]])
         [typography {:variant "body2"} "No projects available."])])))
