(ns fkr.pages.writing
  (:require [fkr.pages.renderer :refer [PageRenderer]]
            [fkr.editorial :refer [essays]]
            [fkr.markdown :as md]))

(defn entry [{:keys [id cover alt pdf title emphasis lead meta details]}]
  [:article {:id id}
   (when cover
     [:a.wr-cover {:href pdf :aria-label (str title " als PDF öffnen")}
      [:img {:src cover :alt alt :width 800 :height 1131}]])
   [:div.wr-copy
    [:div.wr-meta meta]
    [:h2 (if (and (seq emphasis) (.endsWith title emphasis))
           [:<> (subs title 0 (- (count title) (count emphasis))) [:em emphasis]]
           title)]
    [:div.wr-lead (md/fragment lead)]
    (when pdf
      [:div.wr-read [:a {:href pdf} "Essay lesen " [:span {:aria-hidden true} "↗"]]
       [:span details]])]])

(defrecord WritingLandingPageRenderer [data]
  PageRenderer
  (render-head [_]
    (let [{:keys [title lead cover]} (first essays)]
      {:title (str "Writing · " title) :description lead :image cover :image-alt title}))
  (page-key [_] :writing)
  (url [_] "writing")
  (render-body [_]
    (into [:section.writing {:lang "de" :aria-labelledby "writing-title"}
           [:link {:rel "stylesheet" :href "/assets/writing/writing.css"}]
           [:h1#writing-title "Writing"]]
          (map entry essays))))

