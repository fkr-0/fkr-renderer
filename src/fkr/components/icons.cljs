(ns fkr.components.icons
  (:require
   [reagent-mui.material.box :refer [box]]
   [reagent-mui.material.icon-button :refer [icon-button]]
   [reagent-mui.material.stack :refer [stack]]))

(def icon-size 21)
(def back-button-size 42)

(defn- icon [path-d]
  [:svg {:width icon-size :height icon-size :viewBox "0 0 24 24"}
   [:path {:d path-d :fill "currentColor"}]])

(def github
  [icon-button {:href "https://github.com/fkr-0" :aria-label "GitHub profile" :sx {:color "white"}}
   (icon "M12 2a10 10 0 0 0-3.16 19.49c.5.08.68-.22.68-.49v-1.69c-2.78.6-3.37-1.34-3.37-1.34-.46-1.16-1.11-1.47-1.11-1.47-.91-.62.07-.61.07-.61 1 0 1.53 1.03 1.53 1.03.9 1.53 2.37 1.09 2.95.84.09-.65.35-1.09.63-1.35-2.22-.25-4.56-1.11-4.56-4.95 0-1.09.39-1.98 1.03-2.68-.1-.25-.45-1.26.1-2.62 0 0 .84-.27 2.75 1.02a9.5 9.5 0 0 1 5 0c1.9-1.29 2.74-1.02 2.74-1.02.56 1.36.21 2.37.1 2.62.65.7 1.03 1.59 1.03 2.68 0 3.85-2.35 4.7-4.59 4.94.36.31.68.92.68 1.86v2.75c0 .27.18.58.69.48A10 10 0 0 0 12 2z")])

(def mastodon
  [icon-button {:href "https://mastodon.social/@cbadger" :aria-label "Mastodon profile"
                :target "_blank" :rel "me noreferrer" :sx {:color "white"}}
   ;; Official Mastodon icon silhouette from Simple Icons (CC0).
   (icon "M23.268 5.313c-.35-2.578-2.617-4.61-5.304-5.004C17.51.242 15.792 0 11.813 0h-.03c-3.98 0-4.835.242-5.288.309C3.882.692 1.496 2.518.917 5.127.64 6.412.61 7.837.661 9.143c.074 1.874.088 3.745.26 5.611.118 1.24.325 2.47.62 3.68.55 2.237 2.777 4.098 4.96 4.857 2.336.792 4.849.923 7.256.38.265-.061.527-.132.786-.213.585-.184 1.27-.39 1.774-.753a.057.057 0 0 0 .023-.043v-1.809a.052.052 0 0 0-.02-.041.053.053 0 0 0-.046-.01 20.282 20.282 0 0 1-4.709.545c-2.73 0-3.463-1.284-3.674-1.818a5.593 5.593 0 0 1-.319-1.433.053.053 0 0 1 .066-.054c1.517.363 3.072.546 4.632.546.376 0 .75 0 1.125-.01 1.57-.044 3.224-.124 4.768-.422.038-.008.077-.015.11-.024 2.435-.464 4.753-1.92 4.989-5.604.008-.145.03-1.52.03-1.67.002-.512.167-3.63-.024-5.545zm-3.748 9.195h-2.561V8.29c0-1.309-.55-1.976-1.67-1.976-1.23 0-1.846.79-1.846 2.35v3.403h-2.546V8.663c0-1.56-.617-2.35-1.848-2.35-1.112 0-1.668.668-1.67 1.977v6.218H4.822V8.102c0-1.31.337-2.35 1.011-3.12.696-.77 1.608-1.164 2.74-1.164 1.311 0 2.302.5 2.962 1.498l.638 1.06.638-1.06c.66-.999 1.65-1.498 2.96-1.498 1.13 0 2.043.395 2.74 1.164.675.77 1.012 1.81 1.012 3.12z")])

(def maillock
  [icon-button {:href "/assets/key.asc" :aria-label "Download PGP public key" :sx {:color "white"}}
   (icon "M17 8h-1V6a4 4 0 0 0-8 0v2H7a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-8a2 2 0 0 0-2-2zm-6 0V6a2 2 0 1 1 4 0v2h-4z")])

(def instagram
  [icon-button {:href "https://www.instagram.com/fkr.0.aix/"
                :aria-label "Instagram profile"
                :target "_blank"
                :rel "noreferrer"
                :sx {:color "white"}}
   (icon "M7 2h10a5 5 0 0 1 5 5v10a5 5 0 0 1-5 5H7a5 5 0 0 1-5-5V7a5 5 0 0 1 5-5zm10 2H7a3 3 0 0 0-3 3v10a3 3 0 0 0 3 3h10a3 3 0 0 0 3-3V7a3 3 0 0 0-3-3zm-5 3.5A4.5 4.5 0 1 1 7.5 12 4.5 4.5 0 0 1 12 7.5zm0 2A2.5 2.5 0 1 0 14.5 12 2.5 2.5 0 0 0 12 9.5zm4.8-3.2a1.2 1.2 0 1 1-1.2 1.2 1.2 1.2 0 0 1 1.2-1.2z")])

(def fastrewind
  [icon-button {:id "about-back-button" :aria-label "Close About panel" :sx {:color "white"}}
   [:svg {:width back-button-size :height back-button-size :viewBox "0 0 24 24"}
    [:path {:d "M11 18V6l-8.5 6zm.5-6 8.5 6V6z" :fill "currentColor"}]]])

(def search
  [icon-button {:className "search-toggle" :id "site-search-toggle" :type "button" :aria-label "Open site search" :sx {:color "white"}}
   (icon "M15.5 14h-.79l-.28-.27A6.5 6.5 0 1 0 14 15.5l.27.28v.79L20 22l2-2-6.5-6zM9.5 14A4.5 4.5 0 1 1 14 9.5 4.5 4.5 0 0 1 9.5 14z")])

(def rss
  [icon-button {:href "/rss.xml"
                :aria-label "RSS feed"
                :title "RSS feed"
                :rel "alternate"
                :type "application/rss+xml"
                :sx {:color "white"}}
   (icon "M5 3a16 16 0 0 1 16 16h-3A13 13 0 0 0 5 6V3zm0 6a10 10 0 0 1 10 10h-3a7 7 0 0 0-7-7V9zm1.75 7.5A2.25 2.25 0 1 1 4.5 18.75 2.25 2.25 0 0 1 6.75 16.5z")])

(def theme-switch-icon
  [icon-button {:id "light-switch-button" :className "light-switch" :aria-label "Switch color theme" :sx {:color "white"}}
   [:svg {:id "switch-button-light" :width icon-size :height icon-size :viewBox "0 0 24 24" :display "block"}
    [:path {:d "M12 3a9 9 0 1 0 9 9c0-.46-.04-.92-.1-1.36A7 7 0 0 1 12 3z" :fill "currentColor"}]]
   [:svg {:id "switch-button-dark" :width icon-size :height icon-size :viewBox "0 0 24 24" :display "none"}
    [:path {:d "M6.76 4.84 5.34 3.42 3.93 4.83l1.41 1.41zm10.45 14.33 1.41 1.41 1.41-1.41-1.41-1.41zM12 5a7 7 0 1 0 7 7 7 7 0 0 0-7-7z" :fill "currentColor"}]]])

(defn icon-bar
  ([] (icon-bar {}))
  ([props]
   (let [extra-class (:className props)
         attrs (merge (dissoc props :className)
                      {:className (cond-> "icon-bar"
                                    extra-class (str " " extra-class))
                       :sx {:display "flex"
                            :flexDirection "row"
                            :p 2
                            :m 0
                            :alignItems "flex-start"
                            :justifyContent "top"
                            :justifyItems "right"
                            :flexGrow 1
                            :height "12px"
                            :width "auto"}})]
     [box attrs
      [:div {:className "icon-items" :style {:display "flex" :flexDirection "row" :gap "0.25rem"}}
       [stack {:style {:flexDirection "row"}}
        github mastodon instagram rss search maillock theme-switch-icon]]
      [:div {:className "icon-search-shell" :style {:display "none" :alignItems "center" :gap "0.5rem"}}
       [:input {:id "site-search-input" :type "search" :placeholder "Search" :aria-label "Search site"}]
       [icon-button {:id "site-search-close" :type "button" :aria-label "Close site search" :sx {:color "white"}}
        (icon "M18.3 5.71 12 12l6.3 6.29-1.41 1.42L10.59 13.4 4.29 19.71 2.88 18.3 9.17 12 2.88 5.71 4.29 4.29l6.3 6.3 6.29-6.3z")]
       [:div {:id "site-search-results"}]]])))
