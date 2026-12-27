(ns fkr.content-schema)

(def blog-post-schema
  "Canonical shape emitted by the content prebuild for a blog/source markdown file."
  [:map
   [:post-id :string]
   [:category-str {:optional true} [:maybe :string]]
   [:category {:optional true} [:maybe :keyword]]
   [:source-relative-path :string]
   [:source-tags [:set :string]]
   [:content-kind :keyword]
   [:source-authority {:optional true} [:enum :external :bundled]]
   [:file-path :string]
   [:content :string]
   [:last-edit :string]
   ;; Canonical editorial publication timestamp. Nil is intentional when no
   ;; trustworthy public date is available; never substitute export mtime.
   [:published-at {:optional true} [:maybe :string]]
   [:published-source {:optional true} [:maybe :keyword]]
   [:first-git-commit-at {:optional true} [:maybe :string]]
   [:updated-at {:optional true} [:maybe :string]]
   [:number-of-modifications :int]
   [:modification-details [:vector :string]]])

(def art-item-schema
  "Canonical art item shape shared by ingestion and ClojureScript configuration."
  [:map
   [:id :int]
   [:creation_date {:optional true} [:maybe :string]]
   [:insert_date {:optional true} [:maybe :string]]
   [:last_update {:optional true} [:maybe :string]]
   [:filepath :string]
   [:title {:optional true} [:maybe :string]]
   [:description {:optional true} [:maybe :string]]
   [:available {:optional true} [:maybe :boolean]]
   [:materials {:optional true} [:maybe :string]]
   [:image :string]
   [:source {:optional true} [:maybe :keyword]]
   [:instagram-caption {:optional true} [:maybe :string]]
   [:dimensions {:optional true} [:maybe :string]]
   [:format {:optional true} [:maybe :string]]
   [:art-type {:optional true} [:maybe :string]]
   [:wip {:optional true} [:maybe :boolean]]])

(def project-link-schema
  "One curated public/project-resource link. Kinds are deliberately open so
   new surfaces can be added without changing the renderer schema."
  [:map
   [:kind :keyword]
   [:url :string]
   [:label {:optional true} :string]])

(def project-release-schema
  "Formal release facts, independent of fkr.dev publication visibility."
  [:map
   [:version {:optional true} :string]
   [:tag {:optional true} :string]
   [:released-at {:optional true} :string]])

(def project-media-schema
  "One evidence image. Closed so misspelled or unrecognized fields fail validation."
  [:map {:closed true}
   [:src :string]
   [:alt :string]
   [:caption :string]
   [:provenance :string]
   [:kind [:enum :photo :screenshot :diagram]]])

(def project-schema
  "Canonical project-registry entry. Formal release state and fkr.dev
   publication state are separate, mandatory decisions."
  [:map
   [:id :string]
   [:slug :string]
   [:name :string]
   [:type [:enum :code :writing]]
   [:released? :boolean]
   [:public? :boolean]
   [:summary :string]
   [:description :string]
   [:stack [:vector :string]]
   [:category [:enum :tooling :app :library :service :game :creative :infrastructure]]
   [:status [:enum :active :archived :experimental]]
   [:features [:vector :string]]
   [:featured? {:optional true} :boolean]
   [:logo {:optional true} :string]
   [:intro {:optional true} :string]
   [:intro-path {:optional true} :string]
   [:tags {:optional true} [:set :keyword]]
   [:links {:optional true} [:vector project-link-schema]]
   [:release {:optional true} project-release-schema]
   [:article-post-ids {:optional true} [:vector :string]]
   [:media {:optional true} [:vector project-media-schema]]
   [:case-study-post-id {:optional true} :string]
   [:last-changed {:optional true} :string]
   [:code {:optional true} :map]
   [:writing {:optional true} :map]])

(def content-cache-schema
  [:map
   [:version [:= 1]]
   [:blog-data [:map
                [:in-dir :string]
                [:files [:vector blog-post-schema]]]]
   [:art-items [:vector art-item-schema]]
   [:projects [:vector project-schema]]])
