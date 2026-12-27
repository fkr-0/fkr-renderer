(ns fkr.markdown-dialogue
  "Dialogue-fence semantics shared by Markdoc transformation, rendering, and
   generated tables of contents. Kept separate from the generic markdown AST
   renderer so dialogue behavior can evolve independently."
  (:require
   [clojure.string :as str]
   [reagent-mui.material.box :refer [box]]
   [reagent-mui.material.typography :refer [typography]]))

(def roles #{"user" "ai" "commentary"})

(defn role-label [role]
  (case role
    "user" "Human"
    "ai" "AI"
    "commentary" "Commentary"
    (str/capitalize (or role ""))))

(defn role-background [role]
  (case role
    "user" "var(--fkr-dialogue-user-bg)"
    "ai" "var(--fkr-dialogue-ai-bg)"
    "commentary" "var(--fkr-dialogue-commentary-bg)"
    "var(--fkr-dialogue-default-bg)"))

(defn role-border [role]
  (case role
    "user" "var(--fkr-dialogue-user-border)"
    "ai" "var(--fkr-dialogue-ai-border)"
    "commentary" "var(--fkr-dialogue-commentary-border)"
    "var(--fkr-dialogue-default-border)"))

(defn entry-id [index]
  (str "dialogue-" index))

(defn toc-title [index role]
  (str (role-label role) " " index))

(defn next-index! [^js config]
  (let [next-index (inc (or (.-dialogueIndex config) 0))]
    (set! (.-dialogueIndex config) next-index)
    next-index))

(defn Block [{:keys [id role rendered-content]}]
  [box {:id id
        :className (str "dialogue-block dialogue-block--" role)
        :data-dialogue-role role
        :sx {:borderLeft 3
             :borderColor (role-border role)
             :backgroundColor (role-background role)
             :borderRadius 1
             :pl 2
             :pr 2
             :py 1
             :mb 2}}
   [typography {:variant "overline"
                :color "text.secondary"
                :sx {:mb 0.5 :fontWeight 600}}
    (role-label role)]
   rendered-content])

(defn extract-toc-entries [md-str]
  (loop [lines (str/split-lines (or md-str ""))
         in-dialogue? false
         dialogue-index 0
         current-role nil
         out []]
    (if (empty? lines)
      out
      (let [line (first lines)
            next-lines (rest lines)]
        (cond
          (and (not in-dialogue?)
               (re-find #"^\s*```(user|ai|commentary)\s*$" line))
          (let [[_ role] (re-find #"^\s*```(user|ai|commentary)\s*$" line)
                next-index (inc dialogue-index)]
            (recur next-lines true next-index role out))

          (and in-dialogue? (re-find #"^\s*```\s*$" line))
          (recur next-lines false dialogue-index nil
                 (conj out {:id (entry-id dialogue-index)
                            :title (toc-title dialogue-index current-role)
                            :level 2}))

          :else
          (recur next-lines in-dialogue? dialogue-index current-role out))))))
