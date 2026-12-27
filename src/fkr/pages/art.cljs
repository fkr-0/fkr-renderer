(ns fkr.pages.art
  "Art overview and detail pages with static pagination routes."
  (:require
   ;; ["mui-image$default" :as Image]

   [fkr.components.breadcrumbs :refer [breadcrumbs]]
   [fkr.components.mui-image :refer [mui-image]]
   [fkr.pages.renderer :as renderer]
   [reagent-mui.material.box :refer [box]]
   [reagent-mui.material.container :refer [container]]
   [reagent-mui.material.divider :refer [divider]]
   [reagent-mui.material.link :refer [link]]
   [reagent-mui.material.list :refer [list]]
   [reagent-mui.material.list-item :refer [list-item]]
   [reagent-mui.material.paper :refer [paper]]
   [reagent-mui.material.typography :refer [typography]]))

(def art-page-size 100)
(def Image mui-image)
(defn image-component [{:keys [src alt title]}]
  [box {:className "art-detail-image-wrap" :sx {:mt 1}}
   [:a {:href src
        :className "image-zoom-link"
        :target "_blank"
        :rel "noopener"
        :aria-label (str "Open full-size image: " (or alt title "artwork"))}
    [Image {:src src
            :alt (or alt title "Art image")
            :showLoading true
            :duration 300
            :loading "lazy"
            :decoding "async"
            :style {:width "100%" :height "auto" :maxWidth "100%"}}]]])

(defn instagram-quote [{:keys [caption]}]
  (when (seq caption)
    [paper {:className "instagram-quote"
            :variant "outlined"
            :sx {:mt 2 :p 2 :borderStyle "dashed"}}
     [typography {:variant "overline" :sx {:display "block" :mb 1}}
      "Instagram caption"]
     [typography {:variant "body2" :sx {:whiteSpace "pre-line"}}
      caption]]))

(defn image-detail [item]
  (let [img-src (:image item)
        title (:title item)
        date (or (:creation_date item) (:insert_date item) (:year item))
        details (:description item)]
    [paper {:className "art-detail-page" :elevation 2 :sx {:p {:xs 2 :sm 3}}}
     [image-component {:src img-src :alt title :title title}]
     [divider {:sx {:my 2}}]
     [:section {:className "art-detail-meta"}
      (when title
        [typography {:variant "h4" :component "h1" :sx {:mb 1}} title])
      (when date
        [typography {:variant "subtitle2" :sx {:mb 0.5}} (str "Date: " date)])
      (when (:art-type item)
        [typography {:variant "subtitle2" :sx {:mb 0.5}} (str "Type: " (:art-type item))])
      (when (:dimensions item)
        [typography {:variant "subtitle2" :sx {:mb 0.5}} (str "Measures: " (:dimensions item))])
      (when (:format item)
        [typography {:variant "subtitle2" :sx {:mb 0.5}} (str "Format: " (:format item))])
      (when (:wip item)
        [typography {:variant "caption" :sx {:display "inline-block" :mb 1 :px 1 :py 0.25 :bgcolor "warning.light"}}
         "WIP"])
      (when details
        [typography {:variant "body1" :sx {:whiteSpace "pre-line"}} details])
      [instagram-quote {:caption (:instagram-caption item)}]]]))

(defn detail-page [item]
  [container {:maxWidth "md" :sx {:mt 3}}
   [breadcrumbs {:parent-href "/art"
                 :parent-label "Art"
                 :current-label (or (:title item) (str "Artwork #" (:id item)))}]
   [image-detail item]])

(defrecord ArtDetailPageRenderer [category-instance item-data]
  renderer/PageRenderer
  (url [_this] (str "/item/" (:id item-data)))
  (page-key [_this] (keyword (str "art-" (:id item-data))))
  (render-head [_this]
    {:title (or (:title item-data) "Art")
     :description (or (:description item-data) "Art detail page")
     :author "fkr"
     :keywords ["art" "gallery"]})
  (render-body [_this]
    [detail-page item-data]))

(defn- gallery-item [image-item category-url]
  [:article {:className "art-gallery-item" :key (str "art-gallery-item-" (:id image-item))}
   [link {:href (str "/" category-url "/item/" (:id image-item))
          :underline "none"
          :className "art-gallery-link"}
    [Image {:src (:image image-item)
            :alt (or (:title image-item) (str "Artwork #" (:id image-item)))
            :showLoading true
            :duration 250
            :fit "contain"
            :loading "lazy"
            :decoding "async"
            :style {:width "100%" :height "260px"}
            :wrapperStyle {:height "100%"}}]
    [typography {:variant "body2" :className "art-gallery-caption"}
     (let [cap (:instagram-caption image-item)]
       (if (seq cap)
         (subs cap 0 (min 50 (count cap)))
         (or (:title image-item) (str "Artwork #" (:id image-item)))))]]])

(defn MaterialImageList [images category-url]
  [:section {:id "art-gallery" :className "art-gallery"}
   (map #(gallery-item % category-url) images)])

(defn- static-pagination-links [category-url page total-pages]
  [:nav {:className "art-pagination-links"}
   [list {:dense true :sx {:display "flex" :flexDirection "row" :gap 2 :p 0}}
    (when (> page 1)
      [list-item {:disablePadding true :sx {:width "auto"}}
       [link {:href (str "/" category-url "/" (dec page)) :underline "hover"} "Prev"]])
    [list-item {:disablePadding true :sx {:width "auto"}}
     [typography {:variant "body2"} (str "Page " page " / " total-pages)]]
    (when (< page total-pages)
      [list-item {:disablePadding true :sx {:width "auto"}}
       [link {:href (str "/" category-url "/" (inc page)) :underline "hover"} "Next"]])]])

(defn- art-overview-body [{:keys [items page total-pages]}]
  (let [category-url "art"]
    [:section {:className "art-overview-page"}
     [typography {:variant "h4" :component "h1" :gutterBottom true :className "art-overview-title"}
      "Art Gallery"]
     [typography {:variant "body2" :className "art-overview-subtitle"}
      "Browse selected works."]
     (if (seq items)
       [MaterialImageList items category-url]
       [:section {:id "art-gallery" :className "art-gallery"}
        [:article {:className "art-gallery-item art-gallery-empty"}
         [typography {:sx {:mt 2 :textAlign "center"}} "No art items to display."]]])
     [static-pagination-links category-url page (max 1 total-pages)]]))

(defrecord ArtLandingPageRenderer [data]
  renderer/PageRenderer
  (url [_this] "art")
  (page-key [_this] :art-landing)
  (render-head [_this]
    {:title "Art"
     :description "Art overview"
     :author "fkr"
     :keywords ["art" "gallery" "painting"]})
  (render-body [_this]
    [art-overview-body (:landing data)]))

(defrecord ArtOverviewPageRenderer [category-instance item-data]
  renderer/PageRenderer
  (url [_this] (str "/" (:page item-data)))
  (page-key [_this] (keyword (str "art-overview-" (:page item-data))))
  (render-head [_this]
    {:title (str "Art - Page " (:page item-data))
     :description "Art overview"
     :author "fkr"
     :keywords ["art" "gallery" "painting"]})
  (render-body [_this]
    [art-overview-body item-data]))

(defn ->ArtPageRenderer [category-instance item-data]
  (case (:kind item-data)
    :overview (->ArtOverviewPageRenderer category-instance item-data)
    (->ArtDetailPageRenderer category-instance item-data)))
