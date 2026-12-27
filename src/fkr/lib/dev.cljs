(ns fkr.lib.dev
  (:require [reagent.core :as r]
            [accountant.core :as accountant]
            [bidi.bidi :as b]
            [fkr.lib.hiccup :as volcano-hiccup]
            [goog.dom :as gdom]
            [reagent.dom :as r-dom]
            ["react-dom/client" :refer [createRoot]]))

;; (devtools/install!)
;; (devtools/enable!)
(defonce root (createRoot (gdom/getElement "app")))

(defonce current-route (r/atom nil))

(defn- update-route
  "Callback for accountant. Updates `current-route` based on the matched bidi route."
  [routes path]
  (let [matched-route (b/match-route routes path)]
    (let [new-route-handler (:handler matched-route)]
      ;; (js/console.log "Updating route to:" new-route-handler "from path:" path)
      (reset! current-route new-route-handler))))

(defn- render-nav-bar
  "Renders a simple development navigation bar.
   Lists all page keys from the config and links to them."
  [{:keys [pages routes]}]
  [:div {:style {:display          :flex
                 :background-color "black"
                 :justify-content  "center"
                 :width            "100%"
                 :flex-wrap        "wrap"}}
   (mapv (fn [page-id] ; Use mapv for realizing into a vector of Hiccup elements
           [:div {:key   page-id
                  :style {:padding     5
                          :font-weight (when (= page-id @current-route) "bold")}}
            [:a {:href  (b/path-for routes page-id)
                 :style {:color "white"}} (name page-id)]]) ; Use name for keyword
         (sort (keys pages)))])

(defn render
  "The main Reagent root component. Renders the page corresponding to the @current-route.
   It uses `volcano-hiccup/expand-resources` to process the page's single Hiccup root.
   Optionally renders a nav-bar if `(:nav-bar config)` is true."
  [{:keys [pages resources nav-bar] :as config}]
  (let [page-data (get pages @current-route)
        hiccups (:hiccups page-data)]
    (if @current-route
      [:<>
       (when nav-bar (render-nav-bar config))
       (if hiccups
         (volcano-hiccup/expand-resources resources nil hiccups)
         [:div "Page " (name @current-route) " not found. Hiccup missing."])]
      [:div "No current route set."])))

(defn load-scripts!
  "Evaluates JavaScript code for specified script resources.
   The `config` map should contain a `:scripts` key (a sequence of resource IDs)
   and a `:resources` key (a map of resource IDs to their content)."
  [{:keys [resources scripts]}]
  (doseq [script-id scripts]
    (when-let [script-content (get resources script-id)]
      (try
        ;; Assuming script-content is a string of JS code
        (js/goog.global.eval (first script-content)) ; Assuming content is wrapped in a seq
        (catch :default e
          (js/console.error (str "Error evaluating script: " script-id) e))))))

(defn set-routing!
  "Initializes client-side routing using Accountant.
   Sets the initial @current-route based on the current window location
   or falls back to :default-route from config."
  [{:keys [routes default-route pages] :as config}]
  (let [initial-path (-> js/window .-location .-pathname)
        matched-initial-route (:handler (b/match-route routes initial-path))]
    (reset! current-route (if (and matched-initial-route (contains? pages matched-initial-route))
                            matched-initial-route
                            default-route))
    ;; (js/console.log "Initial route set to:" @current-route "from path:" initial-path)
    (accountant/configure-navigation!
     {:nav-handler       (partial update-route routes)
      :path-exists?      (fn [path] (:handler (b/match-route routes path)))
      :reload-same-path? true}))
  (accountant/dispatch-current!)) ; Ensure initial route is processed by handlers

(defn mount-root!
  "Mounts the main application component into the DOM element with id 'app'.
   Also loads any specified scripts."
  [config]
  (load-scripts! config)
  (.render root
           (r/as-element
            [:<> [render config]])))

(defn init!
  "Initializes the application: sets up routing and mounts the root component.
   This is intended to be the main entry point called by the :init-fn in shadow-cljs."
  [config]
  (set-routing! config)
  (mount-root! config))
