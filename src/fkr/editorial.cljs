(ns fkr.editorial
  (:require-macros [fkr.macros :refer [site-data]]))
(def site (site-data))
(def essays (:writing site))
(defn href [item] (str "/writing/#" (:id item)))
(def links (mapv (fn [item] [(href item) (:title item)]) essays))
(def documents (mapv (fn [item] {:title (:title item) :url (if (= item (first essays)) "/writing/" (href item)) :content (:lead item)}) essays))

