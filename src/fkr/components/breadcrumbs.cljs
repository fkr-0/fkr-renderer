(ns fkr.components.breadcrumbs
  "Small semantic breadcrumb trail shared by detail pages.")

(defn breadcrumbs
  [{:keys [parent-href parent-label current-label]}]
  [:nav {:className "breadcrumbs" :aria-label "Breadcrumb"}
   [:ol {:className "breadcrumbs__list"}
    [:li {:className "breadcrumbs__item"}
     [:a {:href parent-href :className "breadcrumbs__link"} parent-label]]
    [:li {:className "breadcrumbs__separator" :aria-hidden "true"} "/"]
    [:li {:className "breadcrumbs__item breadcrumbs__item--current"}
     [:span {:aria-current "page"} current-label]]]])
