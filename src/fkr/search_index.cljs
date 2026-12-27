(ns fkr.search-index
  "Pure construction of the client-side search document set."
  (:require [fkr.editorial :as editorial]
             [clojure.string :as str]
            [fkr.content-selection :as selection]))

(def static-documents
  (into [{:title "Archive" :url "/archive/" :content "Articles, writing, art and projects by topic"}
   {:title "About" :url "/about" :content "About page"}
   {:title "Art Gallery" :url "/art" :content "Art overview page"}
   
   {:title "Blog" :url "/blog" :content "Blog overview"}] editorial/documents))

(defn build
  [{:keys [blog-files art-items project-items projects-enabled?]}]
  (let [blog-docs (selection/blog-search-documents blog-files)
        art-docs (mapv (fn [item]
                         {:title (or (:title item) (str "Artwork #" (:id item)))
                          :url (str "/art/item/" (:id item))
                          :content (or (:description item) "")})
                       art-items)
        project-docs (mapv (fn [project]
                             {:title (:name project)
                              :url (str "/projects/" (:slug project))
                              :content (str (:summary project) " "
                                            (str/join " " (map name (:tags project))))})
                           project-items)
        static-docs (cond-> static-documents
                      projects-enabled?
                      (conj {:title "Projects" :url "/projects" :content "Projects overview"}))]
    (vec (concat static-docs blog-docs art-docs project-docs))))
