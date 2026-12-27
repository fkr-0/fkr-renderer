(ns fkr.pages.about
  "Provides components and the PageRenderer for the 'About' page."
  (:require [fkr.editorial :as editorial]
   [fkr.markdown :as md]
            
   [reagent-mui.material.typography :refer [typography]]
   [reagent-mui.material.box :refer [box]]
   [fkr.pages.renderer :refer [PageRenderer]]
   [fkr.components.icons :refer [github mastodon maillock fastrewind search theme-switch-icon instagram rss]]
   [reagent-mui.material.paper :refer [paper]]))

(def txt (:about editorial/site))

(defrecord AboutLandingPageRenderer [data]
  ;; "PageRenderer for the static '/about' page."
  PageRenderer
  (render-head [_this]
    {:title "About"
     :description "About page"
     :author "fkr"
     :keywords ["about" "fkr" "blog"]})
  (url [_this] "about")
  (page-key [_this] :about)
  (render-body [_this]
    [:div {:class "about-page-content" :style {:paddingTop "1rem"}}
     [typography {:variant "h3" :component "h1" :gutterBottom true :sx {:textAlign "center"}} "About Me"]
     [paper {:elevation 1 :sx {:p 3 :mt 2}}
      [typography {:variant "body1" :component "div" :sx {:whiteSpace "pre-line"}} (md/fragment txt)]]
     ;; The animated in-banner panel is rendered by fkr.components.banner;
     ;; this route remains the durable standalone /about page.
     ]))

(defn about-bar
  "In-banner about content panel animated by badger runtime."
  []
  [:section {:id "about-panel"
             :className "about-bar"
             :role "dialog"
             :aria-modal "true"
             :aria-hidden "true"
             :aria-labelledby "about-heading"}
   [box {:className "about-bar-left"}
    [box {:className "about-back-wrap"} fastrewind]
    [box {:className "about-icon-column"}
     github
     mastodon
     search
     maillock
     theme-switch-icon
     instagram
     rss]]
   [box {:className "about-bar-right"
         :tabIndex 0
         :role "region"
         :aria-labelledby "about-heading"}
    [typography {:id "about-heading" :variant "h4" :component "h2" :className "about-heading"} "About"]
    [typography {:variant "body1" :component "div" :className "about-copy"} (md/fragment txt)]]])
