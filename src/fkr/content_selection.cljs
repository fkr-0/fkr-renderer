(ns fkr.content-selection
  "Pure publication/search/category transformations. This namespace deliberately
   has no filesystem, Git, database, HTTP, or renderer dependencies."
  (:require [clojure.string :as str]))

(defn first-heading-line [s]
  (or (some->> (or s "")
               str/split-lines
               (some #(when (re-find #"^\s*#+\s+" %) %)))
      ""))

(defn clean-title [s]
  (-> (or s "")
      (str/replace #"^\s*#+\s*" "")
      (str/replace #"<[^>]+>" "")
      (str/replace #"(?:\s+(?:BLOG|PUBLISH|ARTICLE|ATTACH|ART|PROJECT|NOTES|ABOUT|BLOG_ABOUT|AI|AI\.PSYCH))+\s*$"
                   (fn [suffix]
                     (if (re-find #"\b(?:BLOG|ARTICLE|PUBLISH|ATTACH)\b" suffix) "" suffix)))
      str/trim))

(defn clean-art-title [title]
  ;; Some Org exports concatenate a heading, its anchor and its repeats.
  (or (second (re-find #"^#\s+(.+?)\^#\s+\1##\s+\1\s+#\s+\1$" (or title "")))
      title))

(defn content-tags
  "Extract uppercased tag-like tokens retained in markdown content. Source
   provenance should use :source-tags instead; this remains useful for topic UI."
  [content]
  (let [s (or content "")
        heading (some-> (first-heading-line s)
                        (str/replace #"^\s*#+\s*" "")
                        (str/replace #"<[^>]+>" "")
                        str/trim)
        colon-tags (->> (re-seq #":([A-Za-z0-9_-]+):" s) (map second))
        html-tags (->> (re-seq #"tag-name=\"([A-Za-z0-9_-]+)\"" s) (map second))
        heading-suffix-tags (when (seq heading)
                              (loop [words (reverse (str/split heading #"\s+"))
                                     tags []]
                                (if-let [word (first words)]
                                  (cond
                                    (re-matches #":([A-Za-z0-9_.-]+):" word)
                                    (recur (rest words)
                                           (conj tags (second (re-matches #":([A-Za-z0-9_.-]+):" word))))

                                    (re-matches #"^[A-Z][A-Z0-9_.-]*$" word)
                                    (recur (rest words) (conj tags word))

                                    :else tags)
                                  tags)))]
    (->> (concat colon-tags html-tags heading-suffix-tags)
         (map str/upper-case)
         set)))

(defn published-blog-item? [item]
  ;; Publication is an explicit editorial decision, never inferred from a
  ;; directory name, post category, or bundled-source presence.
  (let [tags (or (:source-tags item) (content-tags (:content item)))]
    (and (every? #(contains? tags %) ["BLOG" "ARTICLE" "PUBLISH"])
         (not-any? #(contains? tags %) ["ART" "NOTES" "ABOUT" "BLOG_ABOUT"])
         (not= :static-page (:content-kind item)))))

(defn- bundled-blog-source? [item]
  ;; Old content snapshots predate :source-authority; keep their origin explicit.
  (or (= :bundled (:source-authority item))
      (and (nil? (:source-authority item))
           (boolean (re-find #"(^|/)resources/blog/"
                             (str/replace (or (:file-path item) "") "\\" "/"))))))

(defn exclude-bundled-blog-items
  "Bundled demonstration articles are opt-in, even when tagged PUBLISH."
  [items include-bundled-blog?]
  (if include-bundled-blog?
    (vec items)
    (into [] (remove bundled-blog-source?) items)))

(defn blog-item-ai-psych? [item]
  (let [tags (into (content-tags (:content item)) (:source-tags item))]
    (or (contains? tags "AI")
        (contains? tags "AI.PSYCH"))))

(defn annotate-blog-item [item]
  (assoc item :ai-psych? (blog-item-ai-psych? item)))

(defn- blog-source-priority [item]
  ;; External blog exports are authoritative when the same post-id is also
  ;; shipped as a renderer-owned fallback. Category precedence remains the
  ;; tie-breaker within one authority tier and for legacy snapshots.
  (+ (* 10 (case (:source-authority item)
             :external 2
             :bundled 0
             1))
     (case (:category item)
       :article 3
       :blog 2
       1)))

(defn dedupe-blog-items [items]
  (->> items
       (reduce (fn [acc item]
                 (update acc (:post-id item)
                         (fn [old]
                           (if (and old (>= (blog-source-priority old)
                                           (blog-source-priority item)))
                             old
                             item))))
               {})
       vals
       vec))

(defn project-linked-post-ids [projects]
  (->> projects (mapcat :article-post-ids) set))

(defn- bundled-published-blog-item? [item]
  ;; Renderer-owned bundled posts are deliberate publication fallbacks, not
  ;; project drafts. Linking one to a project must not make its canonical blog
  ;; route disappear when ordinary project articles are hidden.
  (and (= :bundled (:source-authority item))
       (published-blog-item? item)))

(defn exclude-project-linked-blog-items [items projects include-project-articles?]
  (if include-project-articles?
    (vec items)
    (let [linked-post-ids (project-linked-post-ids projects)]
      (->> items
           (remove #(and (contains? linked-post-ids (:post-id %))
                         (not (bundled-published-blog-item? %))))
           vec))))

(defn static-page-blog-item?
  "Detect static exports from explicit ingestion provenance. Legacy path/content
   fallbacks are retained for old test fixtures and pre-cache snapshots."
  [item]
  (let [source-tags (or (:source-tags item) #{})
        file-path (some-> (:file-path item) str/lower-case)
        legacy-tags (content-tags (:content item))]
    (or (= :static-page (:content-kind item))
        (contains? source-tags "ABOUT")
        (contains? source-tags "BLOG_ABOUT")
        (contains? legacy-tags "BLOG_ABOUT")
        (= "about" (some-> (:post-id item) str/lower-case))
        (boolean (some-> file-path (str/includes? "/about.md"))))))

(defn exclude-static-page-blog-items [items]
  (->> items (remove static-page-blog-item?) vec))

(defn public-blog-files [items projects include-project-articles?]
  (-> items
      exclude-static-page-blog-items
      (exclude-project-linked-blog-items projects include-project-articles?)))

(defn blog-search-documents [items]
  (mapv (fn [item]
          {:title (clean-title (first-heading-line (:content item)))
           :url (str "/blog/" (:post-id item))
           :content (subs (or (:content item) "")
                          0
                          (min 240 (count (or (:content item) ""))))})
        items))

(defn paginate-art-items [items page-size]
  (let [sorted-items (vec (sort-by :id > items))
        item-count (count sorted-items)
        total-pages (max 1 (int (Math/ceil (/ (max 1 item-count) page-size))))]
    {:landing {:items (subvec sorted-items 0 (min page-size item-count))
               :page 1
               :total-pages total-pages}
     :overview-items (mapv (fn [page]
                             (let [start (* (dec page) page-size)
                                   stop (min item-count (+ start page-size))]
                               {:kind :overview
                                :page page
                                :total-pages total-pages
                                :items (subvec sorted-items start stop)}))
                           (range 1 (inc total-pages)))
     :detail-items (mapv #(assoc % :kind :detail) sorted-items)}))

(defn build-project-post-tags [projects]
  (reduce
   (fn [acc project]
     (reduce (fn [post-acc post-id]
               (assoc post-acc post-id (:name project)))
             acc
             (:article-post-ids project)))
   {}
   projects))

(defn released-project?
  "True only when the registry explicitly records a formal project release."
  [project]
  (true? (:released? project)))

(defn public-project?
  "True only when the project is explicitly allowed onto public fkr.dev project surfaces.
   Missing/legacy annotations fail closed rather than becoming public by accident."
  [project]
  (true? (:public? project)))

(defn public-projects [projects]
  (->> (or projects [])
       (filter public-project?)
       vec))

(defn attach-project-articles [projects blog-files]
  (let [by-post-id (into {} (map (fn [item] [(:post-id item) item]) blog-files))]
    (mapv
     (fn [project]
       (let [article-items (->> (:article-post-ids project)
                                (keep by-post-id)
                                (mapv (fn [item]
                                        {:post-id (:post-id item)
                                         :title (clean-title (first-heading-line (:content item)))
                                         :date (:last-edit item)})))]
         (assoc project :articles article-items)))
     projects)))
