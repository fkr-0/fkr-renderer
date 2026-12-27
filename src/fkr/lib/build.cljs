(ns fkr.lib.build
  (:require ["fs" :as fs]
            [bidi.bidi :as b]
            [reagent.dom.server :as rdom-server]
            [clojure.string :as str]
   [fkr.content-selection :as selection]
            [fkr.lib.hiccup :as volcano-hiccup]))

(defn- empty-dir!
  "Remove all children below dir without deleting dir itself.
This works for bind-mounted export/html directories, where deleting the mount
root can fail even though clearing its contents is fine."
  [dir]
  (if (fs/existsSync dir)
    (doseq [entry (array-seq (fs/readdirSync dir))]
      (fs/rmSync (str dir "/" entry) #js{:recursive true :force true}))
    (fs/mkdirSync dir #js{:recursive true})))

(defn copy-resources!
  "Copies all non-excluded files from resource-dir to target-dir."
  [{:keys [resource-dir target-dir exclude-files exclude-dirs]}]
  (println "Copying static resources to" target-dir "...")
  (empty-dir! target-dir)
  (when (fs/existsSync resource-dir)
    (fs/cpSync resource-dir target-dir #js{:recursive true}))
  (doseq [file (into (set exclude-files) ["projects.edn" "blog-publication-dates.edn"])
          :let [path (str target-dir "/" file)]]
    (when (fs/existsSync path)
      (fs/rmSync path #js{:force true})))
  ;; Developer-only assets are not production resources, regardless of whether
  ;; a previous devcards compile populated the directory.
  (doseq [dir (into (set exclude-dirs) ["devcards" "projects" "article" "blog"])
          :let [path (str target-dir "/" dir)]]
    (when (fs/existsSync path)
      (fs/rmSync path #js{:recursive true :force true}))))

(defn write-search-index!
  "Writes client-side search index to <target-dir>/search-index.json."
  [{:keys [target-dir search-index]}]
  (let [path (str target-dir "/search-index.json")
        payload (or search-index [])]
    (fs/writeFileSync path (js/JSON.stringify (clj->js payload)))))

(defn- xml-escape [value]
  (-> (str (or value ""))
      (str/replace #"&" "&amp;")
      (str/replace #"<" "&lt;")
      (str/replace #">" "&gt;")
      (str/replace #"\"" "&quot;")
      (str/replace #"'" "&apos;")))

(defn- blog-title [content]
  (or (not-empty (selection/clean-title (selection/first-heading-line content)))
      "Untitled post"))

(defn- blog-summary [content]
  (let [lines (str/split-lines (or content ""))
        after-heading (drop-while #(or (str/blank? %)
                                       (re-find #"^\s*#+\s+" %))
                                  lines)
        raw-paragraph (->> after-heading
                           (drop-while str/blank?)
                           (take-while #(not (str/blank? %)))
                           (str/join " "))
        paragraph (-> raw-paragraph
                      (str/replace #"!\[([^]]*)\]\([^)]+\)" "$1")
                      (str/replace #"\[([^]]+)\]\([^)]+\)" "$1")
                      (str/replace #"[`*_~]" "")
                      (str/replace #"<[^>]+>" "")
                      str/trim)]
    (if (seq paragraph)
      (subs paragraph 0 (min 280 (count paragraph)))
      (str "Article: " (blog-title content)))))

(defn- published-date-instance [item]
  (when-let [raw (:published-at item)]
    (let [parsed (js/Date. raw)]
      (when (js/isNaN (.getTime parsed))
        (throw (js/Error. (str "Invalid canonical pubDate for " (:post-id item)
                               ": " (pr-str raw)))))
      parsed)))

(defn- rss-date [item]
  (some-> (published-date-instance item) (.toUTCString)))

(defn- published-time-ms [item]
  (some-> (published-date-instance item) (.getTime)))

(defn- feed-limit [value]
  (if (and (integer? value) (pos? value)) value 20))

(defn- write-rss-feed!
  "Generates a deterministic RSS 2.0 feed from the authoritative public blog items."
  [{:keys [target-dir feed-items rss-feed-limit]}]
  (let [site-url "https://fkr.dev"
        ;; An undated post has no factual RSS pubDate: omit it from RSS until
        ;; publication provenance is established rather than inventing one.
        items (->> (or feed-items [])
                   (filter :published-at)
                   (sort-by (juxt published-time-ms :post-id) #(compare %2 %1))
                   (take (feed-limit rss-feed-limit)))
        rss-items (->> items
                       (map (fn [item]
                              (let [post-url (str site-url "/blog/" (:post-id item) "/")]
                                (str "    <item>\n"
                                     "      <title>" (xml-escape (blog-title (:content item))) "</title>\n"
                                     "      <link>" (xml-escape post-url) "</link>\n"
                                     "      <guid isPermaLink=\"true\">" (xml-escape post-url) "</guid>\n"
                                     "      <description>" (xml-escape (blog-summary (:content item))) "</description>\n"
                                     "      <pubDate>" (rss-date item) "</pubDate>\n"
                                     "      <dc:creator>fkr</dc:creator>\n"
                                     "    </item>"))))
                       (str/join "\n"))
        newest-date (some-> (first items) rss-date)
        rss (str "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                 "<rss version=\"2.0\" xmlns:atom=\"http://www.w3.org/2005/Atom\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n"
                 "  <channel>\n"
                 "    <title>. devblog</title>\n"
                 "    <description>Code, art, and other musings</description>\n"
                 "    <link>" site-url "/blog/</link>\n"
                 "    <language>en</language>\n"
                 "    <generator>fkr.dev-renderer</generator>\n"
                 "    <atom:link href=\"" site-url "/rss.xml\" rel=\"self\" type=\"application/rss+xml\" />\n"
                 (when newest-date (str "    <lastBuildDate>" newest-date "</lastBuildDate>\n"))
                 rss-items "\n"
                 "  </channel>\n"
                 "</rss>\n")]
    (fs/writeFileSync (str target-dir "/rss.xml") rss)))

(defn- write-robots!
  "Writes the public crawler policy and canonical sitemap location."
  [{:keys [target-dir]}]
  (fs/writeFileSync (str target-dir "/robots.txt")
                    (str "User-agent: *\n"
                         "Allow: /\n"
                         "Sitemap: https://fkr.dev/sitemap.xml\n")))

(defn- write-404-page!
  "Generates a simple 404.html page."
  [{:keys [target-dir]}]
  (let [html (str "<!DOCTYPE html>\n"
                  "<html lang=\"en\">\n"
                  "<head>\n"
                  "  <meta charset=\"UTF-8\">\n"
                  "  <title>404 - Page Not Found | . devblog</title>\n"
                  "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                  "  <meta name=\"robots\" content=\"noindex, nofollow\">\n"
                  "  <style>body{font-family:monospace;display:flex;justify-content:center;align-items:center;"
                  "min-height:100vh;margin:0;background:#f5f5f5;color:#333}"
                  ".c{text-align:center}h1{font-size:4rem;margin:0}p{font-size:1.2rem}"
                  "a{color:#236f7c}@media(prefers-color-scheme:dark){body{background:#111827;color:#f3f4f6}"
                  "a{color:#8bd5e3}}</style>\n"
                  "</head>\n"
                  "<body>\n"
                  "  <main class=\"c\">\n"
                  "    <h1>404</h1>\n"
                  "    <p>Page not found.</p>\n"
                  "    <p><a href=\"/\">Return home</a></p>\n"
                  "  </main>\n"
                  "</body>\n"
                  "</html>")]
    (fs/writeFileSync (str target-dir "/404.html") html)))

(defn- page-route [routes pages page-id]
  (or (:output-path (get pages page-id))
      (b/path-for routes page-id)))

(defn- canonical-route-path [route]
  (cond
    (= route "/") "/"
    (str/blank? route) "/"
    :else (str (str/replace route #"/+$" "") "/")))

(defn- write-sitemap!
  "Generates a sitemap.xml listing all pages with their URLs."
  [{:keys [target-dir routes pages]}]
  (let [site-url "https://fkr.dev"
        urls (->> (keys pages)
                  (keep (fn [page-id]
                          (try
                            (let [route-path (page-route routes pages page-id)]
                              (when route-path
                                (str site-url (canonical-route-path route-path))))
                            (catch :default _ nil))))
                  distinct
                  sort)
        url-entries (->> urls
                         (map (fn [url]
                                (str "  <url>\n"
                                     "    <loc>" url "</loc>\n"
                                     "    <changefreq>weekly</changefreq>\n"
                                     "    <priority>0.8</priority>\n"
                                     "  </url>")))
                         (str/join "\n"))
        sitemap (str "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                     "<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n"
                     url-entries "\n"
                     "</urlset>")]
    (fs/writeFileSync (str target-dir "/sitemap.xml") sitemap)))

(defn- generate-hiccup
  "Generates a hiccup from the given template with inserted hiccups, expanded resources and styles."
  [page-id {:keys [default-template resources routes pages scripts] :as config}]
  (let [{:keys [hiccups template head] :or {template default-template}} (get pages page-id)
        resources' (assoc resources
                          :volcano/hiccups hiccups
                          :volcano/head (or head []))
        scripts (set scripts)]
    (->> template (volcano-hiccup/expand-resources resources' scripts)
         (volcano-hiccup/replace-paths (b/path-for routes page-id) config))))

(defn- insert-before [content marker fragment]
  (if (str/includes? content marker)
    (str/replace-first content marker (str fragment marker))
    (str content fragment)))

(defn- add-page-runtime-assets
  "Adds optional renderer assets only when the emitted page contains matching markup.
   The global interaction bundle stays in the template; syntax highlighting, charts,
   and TeX are intentionally pay-for-what-you-use."
  [content]
  (let [code? (str/includes? content "class=\"language-")
        vega? (str/includes? content "vega-lite-chart")
        ;; Shell snippets commonly contain `$$`; remove code blocks before
        ;; deciding whether TeX delimiters are actual article content.
        math-scan (-> content
                      (str/replace #"<pre[\s\S]*?</pre>" "")
                      (str/replace #"<code[\s\S]*?</code>" ""))
        math? (or (str/includes? math-scan "\\(")
                  (str/includes? math-scan "\\[")
                  (str/includes? math-scan "$$"))
        content (if code?
                  (insert-before content "</head>"
                                 "<link href=\"/assets/css/prism_nohover.css\" rel=\"stylesheet\" type=\"text/css\"/>")
                  content)
        scripts (str
                 (when code?
                   "<script src=\"/assets/js/prism.js\" type=\"text/javascript\" defer></script>")
                 ;; Vega-Embed requires both Vega and Vega-Lite to exist first.
                 (when vega?
                   (str "<script src=\"/assets/js/vega.js\" type=\"text/javascript\" defer></script>"
                        "<script src=\"/assets/js/vega-lite.js\" type=\"text/javascript\" defer></script>"
                        "<script src=\"/assets/js/vega-embed.js\" type=\"text/javascript\" defer></script>"))
                 (when math?
                   "<script src=\"/assets/js/tex-chtml.js\" id=\"MathJax-script\" defer></script>"))]
    (if (seq scripts)
      (insert-before content "</body>" scripts)
      content)))

(defn- build-page!
  "Build a single page-id of the given keyword and hiccup."
  [page-id {:keys [pages routes target-dir] :as config}]
  (println "Building page" page-id "...")
  (let [route (page-route routes pages page-id)
        path (str target-dir (if (= "/" route) "/index.html" (str route "/index.html")))
        hiccup (generate-hiccup page-id config)
        content (try
                  (-> (rdom-server/render-to-static-markup hiccup)
                      (str/replace #"volcanoon" "on")
                      add-page-runtime-assets)
                  (catch js/Error e
                    (let [msg (.-message e)]
                      (throw (js/Error. (str "Page build failed for " page-id ": " msg))))))]
    ;; (println "output-path" output-path "...")
    ;; (println "Writing" path "...")
    ;; (println "Route:" route)
    (let [dir (str/split path #"/")
          dir (str/join "/" (butlast dir))]
      (when (not (fs/existsSync dir))
        (fs/mkdirSync dir #js{:recursive true}))
      (fs/writeFileSync path content)
      (when (= route "/")
        (fs/mkdirSync (str target-dir "/blog") #js{:recursive true})
        (fs/writeFileSync (str/replace path #"/index.html" "/index.html") content)
        (fs/writeFileSync (str/replace path #"/index.html" "/blog/index.html") content)))))

(defn- build-pages!
  "Builds all sites."
  [{:keys [pages] :as config}]
  (println "Building pages...")
  (doseq [page-id (keys pages)]
    (println page-id))
  (doseq [page-id (keys pages)]
    (build-page! page-id config)))

(defn build-web!
  [{:keys [target-dir] :as config}]
  (let [start-time (system-time)]
    (println "Building website into" target-dir "...")
    (copy-resources! config)
    (write-search-index! config)
    (write-rss-feed! config)
    (write-sitemap! config)
    (write-robots! config)
    (write-404-page! config)
    (build-pages! config)
    (println "Build done in" (js/Math.round (- (system-time) start-time)) "ms.")))
