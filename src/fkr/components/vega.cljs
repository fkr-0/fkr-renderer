(ns fkr.components.vega
  "Reagent component for rendering Vega-Lite charts.
   Requires vega, vega-lite, and vega-embed to be loaded in the page."
  (:require
   [reagent.core :as r]
   [reagent.dom :as rd]))

(defn- embed-vega!
  "Embeds a Vega-Lite spec into a DOM node."
  [node spec opts]
  (when (and node spec)
    (let [vega-embed (js* "window.vegaEmbed")]
      (when vega-embed
        (-> (vega-embed node (clj->js spec) (clj->js (or opts {})))
            (.catch (fn [err]
                      (js/console.error "Vega-Lite render error:" err))))))))

(defn vega-lite
  "A Reagent component that renders a Vega-Lite chart.
   Usage: [vega-lite {:spec spec-map :opts embed-opts-map}]
   - spec: A ClojureScript map representing a Vega-Lite JSON spec.
   - opts: Optional map of vega-embed options (renderer, actions, theme, etc.)."
  ([spec]
   [vega-lite spec {}])
  ([{:keys [spec opts]}]
   (let [node-ref (r/atom nil)]
     (r/create-class
      {:display-name "vega-lite"
       :component-did-mount
       (fn [this]
         (let [node (rd/dom-node this)]
           (reset! node-ref node)
           (embed-vega! node spec opts)))
       :component-did-update
       (fn [this old-argv]
         (let [[_ {:keys [spec opts]}] (r/argv this)
               [_ old-spec old-opts] old-argv]
           (when (or (not= spec old-spec) (not= opts old-opts))
             (embed-vega! @node-ref spec opts))))
       :reagent-render
       (fn [{:keys [spec opts]}]
         [:div.vega-lite-chart])}))))
