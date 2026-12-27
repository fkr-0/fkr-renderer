;; == fkr-site/src/fkr/components/banner.cljs ==
(ns fkr.components.banner
  "Static banner + compact navbar. Do NOT use atoms/scroll logic here.
   The badger browser runtime decides which one to show. Geometry belongs to
   the static stylesheet so it is correct before JavaScript initializes."
  (:require
   [reagent.core :as r]
   [reagent-mui.material.app-bar :refer [app-bar]]
   [reagent-mui.material.grid :refer [grid]]
   [reagent-mui.material.link :refer [link]]
   [reagent-mui.material.menu-item :refer [menu-item]]
   [reagent-mui.material.toolbar :refer [toolbar]]
   [reagent-mui.material.typography :refer [typography]]
   [fkr.components.icons :refer [icon-bar]]
   [fkr.pages.about :refer [about-bar]]))

(defn ^:private nav-content [menu-items title compact? show-menu?]
  [toolbar {:style {:display "flex"
                    :flexDirection "column"
                    :justifyContent (if (and compact? (not show-menu?)) "center" "flex-end")
                    :alignItems (if (and compact? (not show-menu?)) "center" "flex-end")
                    :height "100%"
                    :minHeight (if compact? "78px" "100%")
                    :paddingTop (if compact? "4px" "0px")
                    :paddingBottom (if compact? "6px" "0px")}}
   (when show-menu?
     [grid {:style {:display "flex" :flexDirection "column"}}
      (for [item menu-items]
        ^{:key (str (:link item) "-" (:text item))}
        [menu-item {:dense false
                    :className (:class-name item)
                    :style {:justifyContent "flex-end"
                            :alignItems "flex-end"
                            :display "flex"
                            :flexDirection "row"}}
         [link {:underline "none"
                :className "site-nav-link"
                :fontWeight "600"
                :fontSize (if compact? "1.08rem" "1.18rem")
                :color (or (:color item) "inherit")
                :variant "button"
                :sx (or (:sx item) {})
                :href (:link item)
                :aria-controls (:aria-controls item)
                :aria-expanded (:aria-expanded item)}
          (:text item)]])])
   [typography {:variant (if compact? "h4" "h2")
                :className "nav-bar-title"
                :color "inherit"
                :padding 1
                :fontWeight "600"
                :align (if (and compact? (not show-menu?)) "center" "right")}
    title]])

(defn ^:private bg-style [is-banner image-url]
  {:backgroundImage (str "url(" image-url ")")
   :backgroundRepeat "no-repeat"
   :backgroundPosition "top"
   :backgroundSize (if is-banner "125%" "115%")
   :display "flex"
   :flexDirection "column"
   :justifyContent "flex-end"
   :alignItems (if is-banner "flex-end" "center")
   :backgroundColor "transparent"
   :width "100%"})

(defn website-banner
  "SSR/static banner + navbar containers with recognizable classnames:
   - .bnr  => big banner (always rendered)
   - .nb   => compact navbar (paint-hidden by static CSS until scroll progress reveals it)
   badger observes the banner title and transitions the compact navbar.
   Optional expanded-panel is static markup toggled by the Badger header runtime."
  ([image-url title menu-items]
   (website-banner image-url title menu-items nil))
  ([image-url title menu-items expanded-panel]
   (let [banner-style (bg-style true image-url)
         nav-style    (bg-style false image-url)]
     [grid {:container true}
      [grid {:item true :xs 12}
       ;; Compact navbar starts in the exact progress=0 state defined by static CSS.
       [app-bar {:className "nb" :position "fixed" :style nav-style}
        [nav-content menu-items title true false]]
       ;; Big banner (observed sentinel)
       [app-bar {:className "bnr" :position "static" :style banner-style}
        [icon-bar {:className "top-banner-icons"}]
        [nav-content menu-items title false true]
        [about-bar]
        expanded-panel]]])))
;; == end/fkr-site/src/fkr/components/banner.cljs ==
