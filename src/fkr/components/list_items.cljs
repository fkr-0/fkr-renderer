(ns fkr.components.list-items
  "Provides Reagent components for rendering list items,
   particularly for blog posts or similar content summaries."
  (:require
   [clojure.string :as str]
   [fkr.content-selection :as selection]
   [reagent.core :as r]
   [reagent-mui.material.box :refer [box]]
   [reagent-mui.material.link :refer [link]]
   [reagent-mui.material.list :refer [list]]
   [reagent-mui.material.list-item-text :refer [list-item-text]]
   [reagent-mui.material.typography :refer [typography]]
   [reagent-mui.material.list-item :as list-item]))

(defn- extract-display-title [content]
  (selection/clean-title (selection/first-heading-line content)))

(defn- normalize-label-text [value]
  (some-> value str str/trim str/upper-case))

(defn- post-title-labels [item project-tag]
  (let [topic-labels (cond-> []
                       (:ai-psych? item) (conj {:kind :topic :text "AI.PSYCH"})
                       (seq (:topic-tags item)) (into (map (fn [tag]
                                                             {:kind :topic
                                                              :text (normalize-label-text tag)})
                                                           (:topic-tags item))))
        project-labels (if-let [label (normalize-label-text project-tag)]
                         [{:kind :project :text label}]
                         [])]
    (->> (concat topic-labels project-labels)
         (remove #(str/blank? (:text %)))
         (reduce (fn [{:keys [seen labels]} {:keys [kind text] :as label}]
                   (let [key [kind text]]
                     (if (contains? seen key)
                       {:seen seen :labels labels}
                       {:seen (conj seen key) :labels (conj labels label)})))
                 {:seen #{} :labels []})
         :labels)))

(defn- render-post-title-label [{:keys [kind text]}]
  [:span {:className (str "post-title-label post-title-label--" (name kind))}
   (str "[" text "]")])

(defn display-post-title
  "Build the visible title for a landing-page post row."
  [item project-tag]
  (let [title (extract-display-title (:content item))
        labels (post-title-labels item project-tag)]
    (if (seq labels)
      [:span {:className "post-title-with-labels"}
       (for [label labels]
         ^{:key (str (:kind label) ":" (:text label))}
         [render-post-title-label label])
       [:span {:className "post-title-text"} title]]
      title)))

(defn render-post-list-item
  "Renders a list item for a blog post or similar content item.
   `item` is a map containing post data (e.g., :post-id, :content, :modification-details, :last-edit).
   `category-str` is the string representation of the category (e.g., \"blog\")."
  ([item category-str]
   (render-post-list-item item category-str nil))
  ([item category-str {:keys [project-tag]}]
   (let [display-title (display-post-title item project-tag)
         last-edit-str (some-> (:updated-at item) (subs 0 10))
         published (some-> (:published-at item) (subs 0 10))
         edit-count (when (seq (:updated-at item)) (:number-of-modifications item))
         secondary-text (str "Published: " (or published "Unverified")
                             (when last-edit-str (str " | Last edit: " last-edit-str))
                             (when (and edit-count (> edit-count 1))
                               (str " | Git revisions: " edit-count)))]
    [list-item/list-item {:key (str "item-" (:post-id item))
                          :disablePadding true ; Adjust padding as needed, or use ListItemButton for clickable items
                          :sx {:display "block"
                               :mb 2}} ; Margin bottom for spacing between items
     [link {:key (str "link-" (:post-id item))
            :className "post-list-link"
            :color "secondary.main"
            :underline "hover" ; More standard underline behavior
            :href (str "/" category-str "/" (:post-id item))
            :sx {:textDecoration "none"}} ; Remove underline from link itself if ListItemButton is not used
      [list-item-text
       {:primary (r/as-element
                  [typography {:variant "h6"
                               :component "h2"
                               ;; The link owns the semantic/theme color. Inheriting here avoids
                               ;; a stale MUI light-scheme text color painting black titles in
                               ;; the classic dark renderer.
                               :color "inherit"
                               :sx {:fontWeight "medium"
                                    :mb 0.5}}
                   display-title])
        :secondary (when (seq secondary-text)
                     (r/as-element
                      [typography {:variant "caption"
                                   :className "post-list-meta"
                                   :color "inherit"}
                       secondary-text]))
        :key (str "text-" (:post-id item))}]]])))
