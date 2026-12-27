(ns fkr.markdown
  (:require
   ["@markdoc/markdoc$default" :as markdoc :refer [Tag]]
   [fkr.components.mui-image :refer [mui-image]]
   [fkr.markdown-dialogue :as dialogue]
   [fkr.markdown-toc :as toc]
   [clojure.string :as str]
   [reagent-mui.material.box :refer [box]]
   [reagent-mui.material.list :refer [list]]
   [reagent-mui.material.list-item-button :refer [list-item-button]]
   [reagent-mui.material.list-item-text :refer [list-item-text]]
   [reagent-mui.material.paper :refer [paper]]
   [reagent-mui.material.typography :refer [typography]]
   [reagent.core :as r]
   [react :as React]))

(def Image  mui-image)
(defn quote-str [x]
  (str x))

(defn unquote-str [x]
  (str x))

;; Global atoms `it` and `hdrs` removed.
;; `le-item` function removed. It will be replaced by logic within the Toc component or its helpers.

(defn- repository-relative-url? [value]
  (let [value (or value "")]
    (and (seq value)
         (not (str/starts-with? value "#"))
         (not (str/starts-with? value "/"))
         (not (str/starts-with? value "//"))
         (not (re-find #"^[A-Za-z][A-Za-z0-9+.-]*:" value)))))

(defn- repository-context [^js config]
  (some-> (aget config "repositoryContext")
          (js->clj :keywordize-keys true)))

(defn- rebase-repository-url [value ^js config kind]
  (if-let [{:keys [github-repo ref directory]} (when (repository-relative-url? value)
                                                 (let [ctx (repository-context config)]
                                                   (when-not (:local-only ctx) ctx)))]
    (let [base-path (cond-> (or directory "")
                      (seq directory) (str "/"))
          resolved (js/URL. value (str "https://repository.invalid/" base-path))
          repository-path (str/replace (.-pathname resolved) #"^/+" "")
          suffix (str (.-search resolved) (.-hash resolved))
          source-root (str "https://github.com/" github-repo)
          raw-root (str "https://raw.githubusercontent.com/" github-repo)]
      (case kind
        :image (str raw-root "/" ref "/" repository-path suffix)
        :link (str source-root
                   (if (str/ends-with? (.-pathname resolved) "/") "/tree/" "/blob/")
                   ref "/" repository-path suffix)
        value))
    value))

(defn- badge-image-src? [src]
  (let [src (or src "")]
    (or (str/includes? src "img.shields.io/")
        (boolean (re-find #"^https://github\.com/.+/actions/.+/badge\.svg(?:\?.*)?$" src)))))

(def node-img
  {:render "Img"
   :attributes {:src {:type 'String :required true}
                :alt {:type 'String}
                :title {:type 'String}}

   :transform (fn [^js node ^js config]
                (let [attrs (.transformAttributes node config)
                      src (rebase-repository-url (.-src attrs) config :image)
                      content-image? (not (badge-image-src? src))
                      image-index (when content-image?
                                    (or (aget config "imageIndex") 0))]
                  (.push (.-variables config) (clj->js {:image attrs}))
                  (when content-image?
                    (aset config "imageIndex" (inc image-index)))
                  (Tag.
                   "Img"
                   (clj->js {:src src
                             :alt (or (.-alt attrs) "")
                             :title (.-title attrs)
                             :image-index image-index}))))})

(def node-link
  {:render "Link"
   :attributes {:content {:type 'String}
                :href {:type 'String :required true}}

   :transform (fn [^js node ^js config]
                (let [url (.-href (.transformAttributes node config))
                      children (.transformChildren node config)]
                  (if (and (:local-only (repository-context config))
                           (repository-relative-url? url))
                    (Tag. "span" #js {:className "repository-reference"} children)
                    (Tag. "Link" #js {:href (rebase-repository-url url config :link)
                                      :content (first children)}))))})

(defn- transformed-node-text
  "Extract plain text from a transformed Markdoc child without assuming that
   inline markup (for example links containing code) has string content."
  [node]
  (cond
    (string? node) node
    (nil? node) ""
    :else
    (let [attributes (.-attributes node)
          content (when attributes (.-content attributes))
          children (.-children node)]
      (cond
        (string? content) content
        (some? content) (transformed-node-text content)
        (seq children) (apply str (map transformed-node-text children))
        :else ""))))

(defn- transformed-heading-id [children]
  (let [text (apply str (map transformed-node-text children))]
    (when (seq text)
      (-> text
          str/lower-case
          (str/replace #"\s+" "-")
          (str/replace #"[^a-z0-9-]" "")))))

(def node-heading
  {:render "Heading"
   :children ["inline"]
   :attributes {:id {:type 'String}
                :level {:type 'Number :required true :default 1}}
   :transform (fn [^js node ^js config]
                (let [attrs (js->clj (.transformAttributes node config) :keywordize-keys true)
                      children (.transformChildren node config)
                      ;; Markdoc typically generates an 'id' attribute from content if not specified.
                      ;; Ensure 'id' is a string. If attrs.id is complex, extract text content.
                      id-val (let [id-attr (:id attrs)]
                               (if (string? id-attr)
                                 id-attr
                                 (when (seq children)
                                   (transformed-heading-id children))))
                      final-attrs (assoc attrs :id id-val)]
                  (Tag. "Heading" (clj->js final-attrs) children)))})
(def md-extract  (list "art_year" "art_details" "title" "abstract"))
(def node-code
  {:render "Code"
   :attributes {:content {:type 'String}}
   :transform
   (fn [^js node ^js config]
     (let [attributes (.transformAttributes node config)
           children (.transformChildren node config)]

       (Tag.
        "Code" (clj->js
                (into (clj->js {:content
                                (.-content attributes)})))
        children)))})
(def node-fence
  {:render "Fence"
   :attributes {:content {:type 'String}
                :language {:type 'String}}
   :transform
   (fn [^js node ^js config]
     (let [attributes (.transformAttributes node config)
           raw-attrs (.-attributes node)
           raw-lang (or (.-language attributes)
                        (when raw-attrs (aget raw-attrs "language"))
                        (when raw-attrs (aget raw-attrs "lang")))
           normalized-lang (let [l (some-> raw-lang str/lower-case)]
                             (case l
                               nil "text"
                               "" "text"
                               "example" "text"
                               "commonlisp" "lisp"
                               "common-lisp" "lisp"
                               "emacs-lisp" "lisp"
                               "shell" "bash"
                               "sh" "bash"
                               l))
           children (.transformChildren node config)
           lang-or-data normalized-lang
           dialogue-id (when (dialogue/roles lang-or-data)
                         (dialogue/entry-id (dialogue/next-index! config)))]
       (when (= lang-or-data "art_year")
         (.push (.-variables config)
                (clj->js {:year (js->clj (.-content (.-attributes (first (.transformChildren node config)))))})))
       (when (= lang-or-data "art_details")
         (.push (.-variables config)
                (clj->js {:details (clj->js (.-content (.-attributes (first (.transformChildren node config)))))})))
       (Tag.
        "Fence"
        (clj->js
         (cond-> {:language normalized-lang
                  :content (.-content attributes)}
           dialogue-id (assoc :dialogue-id dialogue-id)))
        children)))})

(def node-skip {:render "Skip"})

(set! *warn-on-infer* true)

(defn event-value
  [e]
  (.. e -target -value))

(defn Heading
  "Renders a heading with an anchor for linking.
   `id` is generated by Markdoc based on heading content if not explicitly provided.
   `level` is the heading level (1-6).
   `children` is the heading content."
  [{:keys [id level children]}]
  (let [safe-level (if (and (number? level) (<= 1 level 6)) level 3)
        variant (case safe-level
                  1 "h4"
                  2 "h5"
                  3 "h6"
                  "body1")]
    [:<>
     ;; Optional: Add a divider above headings if desired, or style differently.
     ;; [divider {:key (str id "__" level "-div") :sx {:mt 2 :mb 1}}]
     [:a {:id id :key (str id "__anchor") :style {:textDecoration "none" :color "inherit"}}]
     [typography {:variant variant
                  :component (str "h" safe-level)
                  :className (str "markdown-heading markdown-heading--level-" safe-level)
                  :key (str id "__" level)
                  :sx {:pb 1.25 :pt 2 :fontWeight 700}}
      children]]))

(declare node-paragraph node-text node-fence markdoc-components)

(defn- make-markdoc-config
  ([] (make-markdoc-config nil 0))
  ([repository-context]
   (make-markdoc-config repository-context 0))
  ([repository-context initial-image-index]
   (let [config (js-obj
                 "variables" (array)
                 "dialogueIndex" 0
                 "imageIndex" (or initial-image-index 0))]
     (aset config "nodes"
           (clj->js
            {:fence node-fence
             :link node-link
             :image node-img
             :code node-code
             :paragraph node-paragraph
             :text node-text
             :heading node-heading}))
     (when repository-context
       (aset config "repositoryContext" (clj->js repository-context)))
     config)))

(defn- render-inline-markdown [md-str]
  (let [ast (markdoc/parse (or md-str ""))
        config (make-markdoc-config)
        transformed (markdoc/transform ast config)]
    (markdoc/renderers.react
     transformed
     React
     (clj->js {:components markdoc-components}))))

(defn Fence [{:keys [language content dialogue-id]}]
  (let [lang (or (some-> language str/lower-case) "text")]
    (cond
      (dialogue/roles lang)
      [dialogue/Block {:id dialogue-id
                       :role lang
                       :rendered-content (-> content
                                             unquote-str
                                             (str/replace #"(?m)^\\(#{1,6}\s)" "$1")
                                             render-inline-markdown)}]

      (= lang "mermaid")
      [box {:className "markdown-fence markdown-fence--mermaid"
            :data-language "mermaid"
            :sx {:p 0 :pb 2 :mb 2}}
       [:div {:className "mermaid-diagram"
              :data-mermaid-diagram "pending"
              :data-mermaid-label "Architecture diagram"
              :aria-busy "true"}
        [:pre {:className "mermaid-source"}
         [:code
          (unquote-str content)]]]]

      :else
      [box {:className (str "markdown-fence markdown-fence--" lang)
            :data-language lang
            :sx {:p 0 :pb 2 :mb 2}}
       [:pre {:class (str "language-" lang)}
        [:code {:class (str "language-" lang) :style {}}
         (unquote-str content)]]])))

(defn- create-toc-item
  "Creates a Reagent list item for a TOC entry."
  [item-props index]
  (let [href (:href item-props)
        text-content (:content item-props)
        level (:level item-props 1) ; Default to level 1 if not specified
        padding-left (* (- level 1) 2) ; Indent sub-items
        ]
    (when href
      [list-item-button {:key (str "toc-item-" index)
                         :component "a" :href href
                         :sx {:pl padding-left}}
       [list-item-text {:primary text-content
                        :key (str "toc-item-text-" index)}]])))

(defn Toc
  "Renders a Table of Contents.
   Expects a `toc` prop which is a list of heading objects,
   each with :id, :level, and :title (or :content)."
  [{:keys [toc] :as props}] ; Markdoc can inject `toc` variable
  (let [;; Markdoc passes `toc` as a JS array of objects.
        ;; Each object has `id`, `level`, `title`.
        toc-entries (when (seq toc) (js->clj toc :keywordize-keys true))
        toc-items (when (seq toc-entries)
                    (->> toc-entries
                         (map-indexed (fn [idx entry]
                                        (create-toc-item {:href (str "#" (:id entry))
                                                          :content (:title entry) ; Markdoc uses 'title' for TOC items
                                                          :level (:level entry)}
                                                         idx)))
                         (filterv some?)))]
    (when (seq toc-items)
      [:div {:class "toc-paper"}
       [paper {:key "toc-paper"
               :sx {:p 2 :mb 3
                    :borderColor "grey.400" :borderStyle "solid" :borderWidth "1px" :borderRadius "4px"}
               :elevation 1}
        [:a {:id "table-of-contents"
             :key "toc-anchor"
             :style {:textDecoration "none" :color "inherit"}}]
        [typography {:key "toc-header" :class "toc-header" :color "text.primary"
                     :variant "subtitle1" :gutterBottom true :sx {:fontWeight "medium"}}
         "Table of Contents"]
        (into
         [list {:key "toc-list" :class "toc-list" :dense true :disablePadding true}]
         toc-items)]])))

(defn Title [{:keys [id level children]}]
  [typography
   {:variant "h3"
    :component "h1"
    :className "markdown-title"
    :color "primary"
    :sx {:pb 2.25
         :fontWeight 700
         :lineHeight 1.08
         :letterSpacing "-0.035em"}}
   children])

(defn- unresolved-legacy-image-src? [src]
  (let [src (or src "")]
    (or (str/starts-with? src "attachment:")
        (str/starts-with? src "img:")
        (str/starts-with? src "../data/"))))

(defn Img [{:keys [src alt title image-index]}]
  (cond
    (unresolved-legacy-image-src? src)
    [box {:component "figure"
          :className "markdown-image-unavailable"
          :sx {:display "flex"
               :alignItems "center"
               :justifyContent "center"
               :minHeight "88px"
               :mx 0
               :my 2
               :px 2
               :border "1px dashed"
               :borderColor "divider"
               :borderRadius "8px"
               :backgroundColor "action.hover"}}
     [typography {:variant "body2" :component "figcaption" :color "text.secondary"}
      (if (seq alt)
        (str "Archived image unavailable: " alt)
        "Archived image unavailable")]]

    (badge-image-src? src)
    [Image {:alt (or alt "")
            :src src
            :fit "contain"
            :intrinsic-width 120
            :intrinsic-height 20
            :width "100%"
            :height "auto"
            :loading "lazy"
            :decoding "async"
            :wrapper-style {:padding-top "0.5rem"
                            :padding-bottom "0.5rem"
                            :height "auto"
                            :justify-content "flex-start"}
            :style {:display "block"
                    :width "120px"
                    :height "20px"
                    :max-width "100%"}}]

    :else
    (let [lead? (zero? (or image-index 0))
          caption (or title alt "")]
      [:figure {:className (str "markdown-image-frame"
                                (when lead? " markdown-image-frame--lead"))
                :data-image-index (or image-index 0)}
       [:a {:href src
            :className "image-zoom-link markdown-image-zoom-link"
            :target "_blank"
            :rel "noopener"
            :data-image-lightbox "article"
            :data-image-caption caption
            :data-image-alt (or alt "")
            :aria-label (if (seq alt)
                          (str "Open image viewer: " alt)
                          "Open image viewer")}
        [Image {:alt (or alt "")
                :src src
                :fit "contain"
                :width "100%"
                :height "auto"
                :loading (if lead? "eager" "lazy")
                :decoding "async"
                :wrapper-class-name "markdown-image-media"
                :class-name (str "markdown-image-img"
                                 (when lead? " markdown-image-img--lead"))
                :wrapper-style {:height "auto"}
                :style {:display "block"
                        :width "100%"
                        :height "auto"
                        :max-width "100%"}}]]
       (when (seq title)
         [:figcaption {:className "markdown-image-caption"} title])])))

(defn Text [{:keys [content]}]
  (r/as-element [typography {:variant "span"}
                 content]))
(def node-text
  {:render "Text"
   :attributes {:content {:type 'String}}
   :children ["inline"]
   :transform
   (fn [^js node ^js config] ; Type hinting
     (let [at (.transformAttributes node config)
           cntt (.transformChildren node config)]
       (Tag. "Text" at cntt)))})

(defn Skip [& _]
  [:div])

(defn set-title-from-ast [^js tree]
  "Modifies the AST to mark the first heading as a 'Title' node.
   Also skips the original first list if it was intended as a Markdoc-generated TOC."
  (let [article-children (.-children tree)]
    (when (pos? (count article-children))
      (let [first-child (first article-children)]
        ;; Assuming the first element is the main title heading
        (set! (.-name first-child) "Title")
        ;; If the second element was an 'ol' (Markdoc's default TOC), mark it to be skipped
        ;; as we will use the {% toc %} tag or a custom Toc component with injected toc variable.
        (when (> (count article-children) 1)
          (let [second-child (get article-children 1)]
            (when (= (.-name second-child) "ol")
              (set! (.-name second-child) "Skip"))))))
    tree))

(defn extract-toc-entries [md-str]
  (toc/extract-entries md-str))

(defn Link [{:keys [href content]}]
  (r/as-element
   [:a {:href href
        :className "markdown-link"}
    content]))

(defn Paragraph [{:keys [children]}]
  (r/as-element
   [typography {:variant "body1"
                :component "p"
                :className "markdown-paragraph"
                :sx {:pb 3 :lineHeight 1.78 :fontSize "1rem"}}
    children]))

(defn Code [{:keys [content]}]
  (r/as-element
   [typography {:variant "body2"
                :component "code"
                :className "markdown-inline-code"
                :sx {:pb 0.5 :fontSize "0.85rem"}}
    content]))

(def node-paragraph
  {:render "Paragraph"
   :children ["inline"]
   :transform
   (fn [^js node ^js config]
     (let [children ;; (mapv #(-> % (.transform config)) (.-children node))
           (.transformChildren node config)]
       (Tag.
        "Paragraph" (clj->js (into (clj->js {}))) children)))})

(def ^:private markdoc-components
  {"Paragraph" (r/reactify-component Paragraph)
   "Link" (r/reactify-component Link)
   "Heading" (r/reactify-component Heading)
   "Fence" (r/reactify-component Fence)
   "Title" (r/reactify-component Title)
   "Skip" (r/reactify-component Skip)
   "Img" (r/reactify-component Img)
   "Code" (r/reactify-component Code)
   "Text" (r/reactify-component Text)
   "Toc" (r/reactify-component Toc)})

(defn- render-markdoc [processed-ast]
  (markdoc/renderers.react
   processed-ast
   React
   (clj->js {:components markdoc-components})))

(defn- insert-toc-after-title
  "Injects the generated TOC into the Markdoc tree immediately after the title.
   Rendering it in-tree keeps article order title → TOC → body instead of appending
   the TOC after the full article body."
  [processed-ast toc-entries]
  (if (seq toc-entries)
    (let [children (array-seq (.-children processed-ast))
          next-children (array)
          inserted? (volatile! false)
          toc-tag (Tag. "Toc" (clj->js {:toc (clj->js toc-entries)}))]
      (doseq [child children]
        (.push next-children child)
        (when (and (not @inserted?) (= "Title" (.-name child)))
          (.push next-children toc-tag)
          (vreset! inserted? true)))
      (when (not @inserted?)
        (.unshift next-children toc-tag))
      (set! (.-children processed-ast) next-children)
      processed-ast)
    processed-ast))

(defn- render-common
  "Shared render pipeline for markdown content. Returns {:processed-ast :toc-entries :config :extracted-vars :page-title}."
  [md-str & {:keys [extract-vars? repository-context initial-image-index]
             :or {extract-vars? false initial-image-index 0}}]
  (let [raw-md (or md-str "")
        sanitized-md (toc/prepare-markdown raw-md)
        ast (markdoc/parse sanitized-md)
        markdoc-config (make-markdoc-config repository-context initial-image-index)
        transformed-ast (markdoc/transform ast markdoc-config)
        processed-ast (set-title-from-ast transformed-ast)
        toc-entries (extract-toc-entries raw-md)
        extracted-vars (when extract-vars?
                         (let [raw-vars (some-> (.-variables markdoc-config)
                                                (js->clj :keywordize-keys true))]
                           (if (seq raw-vars)
                             (reduce (fn [acc m]
                                       (if (map? m) (merge acc m) acc))
                                     {}
                                     raw-vars)
                             {})))
        page-title (when extract-vars?
                     (let [title-node (first (filter #(= "Title" (.-name %))
                                                     (.-children processed-ast)))]
                       (when title-node
                         (-> title-node .-attributes .-content))))]
    {:processed-ast processed-ast
     :toc-entries toc-entries
     :config markdoc-config
     :extracted-vars extracted-vars
     :page-title page-title}))

(defn artpost [md-str]
  "Parses and transforms a Markdown string for an art post, returning a map with
   extracted variables (like :title, :year, :details) and the rendered React content."
  (let [{:keys [processed-ast toc-entries extracted-vars page-title]}
        (render-common md-str :extract-vars? true)
        react-content (render-markdoc (insert-toc-after-title processed-ast toc-entries))]
    (merge extracted-vars {:title (or (:title extracted-vars) page-title "Untitled")
                           :content react-content})))

(defn article
  "Parses and transforms a general Markdown string to React content. Repository-backed
   content may provide :repository-context so relative links/images remain valid after export."
  ([md-str]
   (article md-str nil))
  ([md-str {:keys [repository-context initial-image-index]}]
   (let [{:keys [processed-ast toc-entries]}
         (render-common md-str
                        :repository-context repository-context
                        :initial-image-index (or initial-image-index 0))]
     (render-markdoc (insert-toc-after-title processed-ast toc-entries)))))

(defn fragment
  "Render short editorial copy without an article title or table of contents."
  [text]
  (let [tree (markdoc/transform (markdoc/parse (or text "")) #js{})]
    (set! (.-name tree) "div")
    (render-markdoc tree)))
