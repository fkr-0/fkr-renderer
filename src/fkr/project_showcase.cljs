(ns fkr.project-showcase
  "Static project-portfolio projection shared by the global header and project page.

   Publication visibility, lifecycle status, featured state, category, and stack
   all come from the prepared registry snapshot. Compatibility fallbacks keep
   older deterministic snapshots renderable without exposing hidden entries."
  (:require [clojure.string :as str]
            [reagent-mui.material.box :refer [box]]))

(def project-categories
  ;; Prefer the registry's explicit category when present. The thematic tag
  ;; groups remain a compatibility fallback for older prepared snapshots.
  [{:key :tooling :field :category :title "Tooling"}
   {:key :app :field :category :title "Applications"}
   {:key :library :field :category :title "Libraries"}
   {:key :service :field :category :title "Services"}
   {:key :game :field :category :title "Games"}
   {:key :creative :field :category :title "Creative"}
   {:key :infrastructure :field :category :title "Infrastructure"}
   {:key :systems-automation :field :tag :title "Systems & automation"}
   {:key :interfaces-desktop :field :tag :title "Interfaces & desktop"}
   {:key :emacs-languages :field :tag :title "Emacs & languages"}
   {:key :open-knowledge-creative :field :tag :title "Open knowledge & creative"}
   {:key :collaboration-networking :field :tag :title "Collaboration & networking"}
   {:key :lab-experiments :field :tag :title "Lab experiments"}])

(def ^:private tech-priority
  [:rust :python :typescript :janet :emacs :iced :android :pwa :peerjs
   :raspberry-pi :containers :linux :web :audio :data :game :artifact])

(def ^:private tech-labels
  {:rust "Rust"
   :python "Python"
   :typescript "TypeScript"
   :janet "Janet"
   :emacs "Emacs"
   :iced "Iced"
   :android "Android"
   :pwa "PWA"
   :peerjs "PeerJS"
   :raspberry-pi "Raspberry Pi"
   :containers "Containers"
   :linux "Linux"
   :web "Web"
   :audio "Audio"
   :data "Data"
   :game "Game"
   :artifact "Artifact"})

(defn public-projects
  "Return only projects deliberately published to public fkr.dev surfaces."
  [projects]
  (->> (or projects [])
       (filter #(true? (:public? %)))
       vec))

(defn primary-tech
  "Derive a compact technology badge from prepared registry metadata.

   Prefer the first explicit stack entry, then use a deterministic legacy-tag
   priority and finally the project type for older snapshots."
  [project]
  (let [tags (set (:tags project))
        stack-tech (some #(when-not (str/blank? %) %) (:stack project))]
    (or stack-tech
        (some (fn [tag]
                (when (contains? tags tag)
                  (get tech-labels tag)))
              tech-priority)
        (case (:type project)
          :writing "Writing"
          :code "Code"
          (some-> (:type project) name str/capitalize))
        "Project")))

(defn project-status [project]
  (case (:status project)
    :active {:key :active :label "Active"}
    :released {:key :released :label "Released"}
    :in-progress {:key :in-progress :label "In progress"}
    :experimental {:key :in-progress :label "In progress"}
    :archived {:key :archived :label "Archived"}
    ;; Compatibility for snapshots produced before explicit lifecycle metadata.
    (if (true? (:released? project))
      {:key :released :label "Released"}
      {:key :in-progress :label "In progress"})))

(defn project-category [project]
  (let [tags (set (:tags project))]
    (some (fn [{:keys [key field]}]
            (case field
              :category (when (= key (:category project)) key)
              :tag (when (contains? tags key) key)
              nil))
          project-categories)))

(defn grouped-projects
  "Group published projects by explicit registry category with legacy tag fallbacks."
  [projects]
  (let [grouped (group-by project-category (public-projects projects))
        themed (->> project-categories
                    (keep (fn [{:keys [key title]}]
                            (when-let [items (seq (get grouped key))]
                              {:tag key :title title :items (vec items)})))
                    vec)]
    (if-let [other (seq (get grouped nil))]
      (conj themed {:tag :other :title "Other" :items (vec other)})
      themed)))

(defn project-url [project]
  (str "/projects/" (:slug project)))

(defn project-updated-at
  "Return the best prepared static timestamp for ordering and fallback display."
  [project]
  (or (:last-changed project)
      (get-in project [:code :last-commit :date])
      (get-in project [:writing :last-commit :date])
      (get-in project [:release :released-at])
      ""))

(defn project-github-repo
  "Return owner/repository metadata without requiring a live GitHub request."
  [project]
  (let [source (if (= :writing (:type project)) (:writing project) (:code project))]
    (or (:github-repo source)
        (some->> (:repo-url source)
                 (re-find #"^https://github\.com/([^/]+/[^/#?]+)")
                 second
                 (#(str/replace % #"\.git$" ""))))))

(defn project-monogram
  "Create a deterministic compact visual fallback when a project has no logo."
  [project]
  (let [parts (->> (str/split (or (:name project) "") #"[\s._/-]+")
                   (remove str/blank?)
                   (take 2))
        initials (->> parts
                      (map #(subs % 0 1))
                      (apply str)
                      str/upper-case)]
    (if (seq initials) initials "?")))

(defn project-visual
  "Render a durable logo when available, otherwise a compact monogram icon."
  [project]
  [box {:component "span"
        :className "project-card__visual"
        :aria-hidden "true"
        :sx {:display "inline-flex"
             :alignItems "center"
             :justifyContent "center"
             :flex "0 0 auto"
             :width "44px"
             :height "44px"
             :borderRadius "12px"
             :overflow "hidden"
             :fontSize "0.8rem"
             :fontWeight 900
             :letterSpacing "0.04em"
             :backgroundColor "rgba(158,203,255,0.12)"
             :border "1px solid rgba(158,203,255,0.26)"}}
   (if (seq (:logo project))
     [:img {:src (:logo project)
            :alt ""
            :loading "lazy"
            :decoding "async"
            :width 44
            :height 44
            :style {:width "100%"
                    :height "100%"
                    :objectFit "contain"}}]
     (project-monogram project))])

(defn project-card [project]
  (let [{status-key :key status-label :label} (project-status project)
        featured? (true? (:featured? project))
        archived? (= :archived status-key)]
    [box {:component "a"
          :className (str "project-showcase-card project-showcase-card--" (name status-key)
                          (when featured? " project-showcase-card--featured"))
          :href (project-url project)
          :data-project-id (:id project)
          :data-project-status (name status-key)
          :data-project-lifecycle (some-> (:status project) name)
          :data-project-category (name (or (project-category project) :other))
          :data-project-name (str/lower-case (:name project))
          :data-project-updated (project-updated-at project)
          :data-github-repo (project-github-repo project)
          :sx {:display "grid"
               :gridTemplateRows "auto minmax(2.6em, auto) auto"
               :gap 0.5
               :minHeight "132px"
               :p 1.25
               :borderRadius "12px"
               :border (if featured?
                         "1px solid rgba(255,235,59,0.46)"
                         "1px solid rgba(255,255,255,0.16)")
               :backgroundColor (cond
                                  featured? "rgba(255,235,59,0.09)"
                                  archived? "rgba(255,255,255,0.035)"
                                  :else "rgba(255,255,255,0.07)")
               :color "inherit"
               :opacity (if archived? 0.62 1)
               :textDecoration "none"
               :transition "transform 160ms ease, background-color 160ms ease, border-color 160ms ease"
               "&:hover, &:focus-visible" {:transform "translateY(-2px)"
                                            :backgroundColor "rgba(255,255,255,0.12)"
                                            :borderColor "rgba(255,255,255,0.34)"
                                            :outline "none"}
               "@media (prefers-reduced-motion: reduce)" {:transition "none"
                                                          "&:hover, &:focus-visible" {:transform "none"}}}}
     [box {:component "span"
           :className "project-showcase-card__heading"
           :sx {:display "flex" :alignItems "center" :gap 1}}
      [project-visual project]
      [box {:component "span"
            :className "project-showcase-card__name"
            :sx {:fontWeight 800 :fontSize "0.95rem" :lineHeight 1.25}}
       (:name project)]]
     [box {:component "span"
           :className "project-showcase-card__summary"
           :sx {:fontSize "0.78rem" :lineHeight 1.35 :opacity 0.78}}
      (or (:summary project) "Project details")]
     [box {:component "span"
           :className "project-showcase-card__meta"
           :sx {:display "flex" :alignItems "center" :gap 0.75 :flexWrap "wrap"}}
      [box {:component "span"
            :className "project-showcase-card__tech"
            :sx {:px 0.8
                 :py 0.25
                 :borderRadius "999px"
                 :fontSize "0.68rem"
                 :fontWeight 800
                 :backgroundColor "rgba(158,203,255,0.16)"
                 :border "1px solid rgba(158,203,255,0.34)"}}
       (primary-tech project)]
      (when featured?
        [box {:component "span"
              :className "project-showcase-card__featured"
              :sx {:fontSize "0.68rem" :fontWeight 900 :color "#ffef74"}}
         "Featured"])
      [box {:component "span"
            :className "project-showcase-card__status"
            :sx {:fontSize "0.68rem"
                 :opacity (if (#{:released :archived} status-key) 0.78 1)
                 :fontWeight (if (#{:released :archived} status-key) 600 800)}}
       status-label]]]))

(defn portfolio-panel
  "Render the complete public project inventory as categorized static markup."
  [projects]
  (let [groups (grouped-projects projects)]
    [box {:className "project-showcase"
          :aria-label "Project portfolio"
          :sx {:display "grid" :gap 2}}
     (if (seq groups)
       (for [{:keys [tag title items]} groups]
         ^{:key (name tag)}
         [box {:component "section"
               :className "project-showcase-group"
               :data-project-category (name tag)}
          [box {:component "h3"
                :className "project-showcase-group__title"
                :sx {:m 0 :mb 0.8 :fontSize "0.75rem" :letterSpacing "0.08em"
                     :textTransform "uppercase" :opacity 0.72}}
           title]
          [box {:className "project-showcase-group__grid"
                :sx {:display "grid"
                     :gridTemplateColumns "repeat(auto-fit, minmax(min(205px, 100%), 1fr))"
                     :gap 1}}
           (for [project items]
             ^{:key (:id project)}
             [project-card project])]])
       [:p {:className "project-showcase-empty"} "No public projects available."])]))

(defn- external-link? [href]
  (boolean (re-find #"^https?://" (or href ""))))

(defn project-banner-panel
  "Project portfolio overlay that expands inside the image-backed hero banner."
  [projects]
  (let [visible-projects (public-projects projects)]
    [:section {:id "projects-panel"
               :className "project-banner-panel"
               :role "dialog"
               :aria-modal "true"
               :aria-hidden "true"
               :aria-labelledby "projects-heading"}
     [box {:className "project-banner-panel__header"}
      [:button {:type "button"
                :className "project-panel-back"
                :aria-label "Close Projects panel"}
       "←"]
      [box {:component "h2"
            :id "projects-heading"
            :className "project-banner-panel__title"}
       "Projects"]
      [box {:component "span"
            :className "project-banner-panel__count"}
       (str (count visible-projects) " projects")]]
     [box {:className "project-banner-panel__scroll"
           :tabIndex 0
           :role "region"
           :aria-labelledby "projects-heading"}
      [portfolio-panel visible-projects]]]))

(defn- primary-nav [items]
  [box {:component "nav"
        :className "project-header-primary-nav"
        :aria-label "Primary navigation"
        :sx {:display "flex"
             :alignItems "center"
             :gap {:xs 0.25 :sm 0.7}
             :minWidth 0}}
   (for [{:keys [link text color]} items]
     ^{:key (str link "-" text)}
     [box {:component "a"
           :className (str "site-nav-link" (when (= text "About") " menu-item-about"))
           :href link
           :aria-controls (when (= text "About") "about-panel")
           :aria-expanded (when (= text "About") "false")
           :target (when (external-link? link) "_blank")
           :rel (when (external-link? link) "noreferrer")
           :sx {:display "inline-flex"
                :alignItems "center"
                :justifyContent "center"
                :minHeight "44px"
                :px {:xs 0.45 :sm 0.7}
                :color (or color "inherit")
                :fontSize {:xs "0.79rem" :sm "0.97rem"}
                :fontWeight 800
                :textDecoration "none"
                :whiteSpace "nowrap"
                "&:hover, &:focus-visible" {:textDecoration "underline"
                                             :outline "none"}}}
      text])])

(defn floating-project-header
  "Raw image-backed compact header driven by the existing .nb scroll contract.
   Projects expands the header itself rather than opening a detached popover."
  [projects nav-items image-url]
  (let [visible-projects (public-projects projects)
        blog-item (first nav-items)
        trailing-items (rest nav-items)]
    [box {:component "header"
          :className "nb is-hidden project-floating-header"
          :aria-label "Site navigation and project portfolio"
          :aria-hidden true
          :inert ""
          :sx {:position "fixed"
               :top 0
               :zIndex 2400
               :display "flex"
               :alignItems "flex-start"
               :overflow "hidden"
               :borderRadius 0
               :border 0
               :backgroundColor "#181517"
               :backgroundImage (str "linear-gradient(rgba(0,0,0,0.18), rgba(0,0,0,0.18)), url(" image-url ")")
               :backgroundRepeat "no-repeat"
               :backgroundPosition "center top"
               :backgroundSize "cover"
               :color "#f7f7f8"
               :boxShadow "0 2px 5px rgba(0,0,0,0.28)"}}
     [box {:className "project-floating-header__row"
           :sx {:display "flex"
                :alignItems "center"
                :width "100%"
                :height "68px"
                :px {:xs 0.75 :sm 1.25}
                :gap {:xs 0.15 :sm 0.5}}}
      [primary-nav [blog-item]]
      [:details {:className "project-header-menu"
                 :style {:position "static"}}
       [box {:component "summary"
             :className "project-header-menu__toggle"
             :aria-label "Project portfolio"
             :sx {:display "inline-flex"
                  :alignItems "center"
                  :justifyContent "center"
                  :minHeight "44px"
                  :px {:xs 0.45 :sm 0.7}
                  :cursor "pointer"
                  :listStyle "none"
                  :fontSize {:xs "0.79rem" :sm "0.97rem"}
                  :fontWeight 800
                  :userSelect "none"
                  "&:hover, &:focus-visible" {:textDecoration "underline"
                                               :outline "none"}
                  "&::-webkit-details-marker" {:display "none"}}}
        "Projects"]
       [box {:className "project-showcase-popover"
             :role "region"
             :aria-label "Project portfolio"
             :sx {:position "absolute"
                  :top "68px"
                  :left 0
                  :right 0
                  :bottom 0
                  :overflowY "auto"
                  :p {:xs 1 :sm 1.25}
                  :borderTop "1px solid rgba(255,255,255,0.38)"
                  :background "rgba(0,0,0,0.55)"
                  :color "#f7f7f8"}}
        [box {:className "project-showcase-popover__header"
              :sx {:display "flex"
                   :justifyContent "space-between"
                   :alignItems "baseline"
                   :mb 1}}
         [box {:component "strong"} "Projects"]
         [box {:component "span"
               :sx {:fontSize "0.72rem" :opacity 0.8}}
          (str (count visible-projects) " projects")]]
        [portfolio-panel visible-projects]]]
      [primary-nav trailing-items]
      [box {:component "button"
            :type "button"
            :className "project-header-jump-to-top"
            :aria-label "Back to top and social links"
            :title "Back to top and social links"
            :sx {:display "inline-flex"
                 :alignItems "center"
                 :justifyContent "center"
                 :minWidth "40px"
                 :minHeight "44px"
                 :px 0.4
                 :color "inherit"
                 :fontSize "1.35rem"
                 :background "none"
                 :border 0
                 :cursor "pointer"}}
       "↑"]
      [box {:component "a"
            :href "/blog"
            :className "project-floating-header__brand site-nav-link"
            :sx {:display "inline-flex"
                 :alignItems "center"
                 :justifyContent "flex-end"
                 :minHeight "44px"
                 :px {:xs 0.45 :sm 0.8}
                 :ml "auto"
                 :color "inherit"
                 :fontSize {:xs "1rem" :sm "1.35rem"}
                 :fontWeight 900
                 :letterSpacing "-0.035em"
                 :textAlign "right"
                 :textDecoration "none"
                 :whiteSpace "nowrap"
                 "&:hover, &:focus-visible" {:textDecoration "underline"
                                              :outline "none"}}}
       "fkr.dev"]]]))
