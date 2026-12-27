;; == fkr-site/src/fkr/toolbar.cljs ==
(ns fkr.toolbar
  "Header/toolbar wrapper. Static markup; interactivity handled by JS."
  (:require-macros [fkr.projects-data :refer [project-data-when-enabled]])
  (:require
   [reagent-mui.material.box :refer [box]]
   [fkr.components.banner :as banner]
   [fkr.project-showcase :as project-showcase]))

(def header-image-url "/assets/header.jpg")

(def hero-menu-items
  [{:link "/blog" :text "Blog"}
   {:link "#" :text "Projects" :class-name "menu-item-projects"
    :aria-controls "projects-panel" :aria-expanded false}
   {:link "/art" :text "Art"}
   {:link "/writing/" :text "Writing"}
   {:link "#" :text "About" :class-name "menu-item-about"
    :aria-controls "about-panel" :aria-expanded false}])

(def compact-nav-items
  [{:link "/blog" :text "Blog"}
   {:link "/art" :text "Art"}
   {:link "/writing/" :text "Writing"}
   {:link "/about" :text "About"}])

(def header-projects
  ;; projects_data.clj reads the deterministic prepared content snapshot at
  ;; compile time. project-showcase filters this again to :public? entries so
  ;; hidden registry inventory can never leak into global navigation.
  (project-data-when-enabled))

(defn floating-toolbar
  "Render the large hero plus the compact floating project/navigation header.

   The first `.nb` element is the new header, so the existing badger scroll
   runtime continues to own the hero -> compact transition without a second
   listener or hydration state. The legacy compact navbar stays rendered only
   for banner component compatibility and is hidden inside its shell."
  [page-content]
  [:div {:className "site-toolbar-shell"
         :style {:position "relative" :width "100%"}}
   ;; The fixed compact header occupies 68px plus its floating inset. Put the
   ;; offset on the actual document scroll container so fragment navigation and
   ;; focus jumps do not land underneath it.
   [:style {:data-fkr-header-offset "true"}
    "html { scroll-padding-top: 92px; }"]
   [project-showcase/floating-project-header header-projects compact-nav-items header-image-url]
   [box {:className "legacy-banner-shell"
         :sx {"& .nb" {:display "none !important"}}}
    [banner/website-banner
     header-image-url
     "fkr.dev"
     hero-menu-items
     [project-showcase/project-banner-panel header-projects]]]
   page-content])
;; == end/fkr-site/src/fkr/toolbar.cljs ==
