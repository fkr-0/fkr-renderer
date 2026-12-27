(ns fkr.markdown-toc
  "Markdown normalization and generated table-of-contents extraction."
  (:require
   [clojure.string :as str]
   [fkr.markdown-dialogue :as dialogue]))

(defn- slugify-heading [s]
  (-> (or s "")
      str/lower-case
      str/trim
      (str/replace #"\s+" "-")
      (str/replace #"[^a-z0-9-]" "")))

(defn- strip-org-anchors [md-str]
  (str/replace (or md-str "") #"<a id=\"org[a-f0-9]+\"></a>" ""))

(defn- strip-heading-tag-suffixes [md-str]
  (->> (str/split-lines (or md-str ""))
       (map (fn [line]
              (if (re-find #"^\s*#+\s+" line)
                (-> line
                    (str/replace #"(?:\s*<span class=\"tag\"[^>]*>.*?</span>\s*)+$" "")
                    (str/replace #"\s+:(?:[A-Z0-9_@#%+-]+:)+\s*$" "")
                    str/trim)
                line)))
       (str/join "\n")))

(defn- normalize-fence-info-strings [md-str]
  (->> (str/split-lines (or md-str ""))
       (map (fn [line]
              (if-let [[_ lang] (re-find #"^\s*```\s+([A-Za-z0-9_+-]+)\s*$" line)]
                (str "```" lang)
                line)))
       (str/join "\n")))

(defn- normalize-indented-fenced-blocks [md-str]
  (loop [remaining (str/split-lines (or md-str ""))
         out []
         in-indented-fence? false]
    (if (empty? remaining)
      (str/join "\n" out)
      (let [line (first remaining)]
        (cond
          (and (not in-indented-fence?) (re-find #"^\s{4}```" line))
          (let [stripped (subs line 4)
                normalized (if-let [[_ lang] (re-find #"^```\s+([A-Za-z0-9_+-]+)\s*$" stripped)]
                             (str "```" lang)
                             stripped)]
            (recur (rest remaining) (conj out normalized) true))

          in-indented-fence?
          (let [stripped (if (str/starts-with? line "    ") (subs line 4) line)
                closing? (boolean (re-find #"^```" stripped))]
            (recur (rest remaining) (conj out stripped) (not closing?)))

          :else
          (recur (rest remaining) (conj out line) false))))))

(defn prepare-markdown [md-str]
  (let [lines (str/split-lines (-> (or md-str "")
                                   strip-org-anchors
                                   strip-heading-tag-suffixes
                                   normalize-indented-fenced-blocks
                                   normalize-fence-info-strings))]
    (loop [remaining lines
           out []
           skipping? false]
      (if (empty? remaining)
        (str/join "\n" out)
        (let [line (first remaining)
              next-rest (rest remaining)
              table-of-contents-heading? (boolean (re-find #"^#{1,6}\s+Table of Contents\s*$" line))
              list-line? (boolean (re-find #"^\s*(\d+\.|-|\*)\s+.*$" line))
              indented-list-line? (boolean (re-find #"^\s{2,}(\d+\.|-|\*)?\s*.*$" line))
              heading-line? (boolean (re-find #"^#{1,6}\s+.+$" line))]
          (cond
            table-of-contents-heading? (recur next-rest out true)
            (and skipping? (or (str/blank? line) list-line? indented-list-line?))
            (recur next-rest out true)
            (and skipping? heading-line?) (recur next-rest (conj out line) false)
            skipping? (recur next-rest (conj out line) false)
            :else (recur next-rest (conj out line) false)))))))

(defn- extract-heading-entries [md-str]
  (let [heading-lines (loop [lines (str/split-lines (or md-str ""))
                             in-fence? false
                             out []]
                        (if (empty? lines)
                          out
                          (let [line (first lines)
                                next-lines (rest lines)
                                fence-line? (boolean (re-find #"^\s*```" line))
                                next-in-fence? (if fence-line? (not in-fence?) in-fence?)]
                            (if (or in-fence? fence-line?)
                              (recur next-lines next-in-fence? out)
                              (if-let [[_ hashes title] (re-find #"^(#{1,6})\s+(.+?)\s*$" line)]
                                (recur next-lines next-in-fence?
                                       (conj out {:level (count hashes) :title (str/trim title)}))
                                (recur next-lines next-in-fence? out))))))]
    (->> heading-lines
         (remove #(= "Table of Contents" (:title %)))
         (drop 1)
         (mapv (fn [{:keys [level title]}]
                 {:id (slugify-heading title) :title title :level level})))))

(defn extract-entries [md-str]
  (let [dialogue-entries (dialogue/extract-toc-entries md-str)]
    (if (seq dialogue-entries)
      dialogue-entries
      (extract-heading-entries md-str))))
