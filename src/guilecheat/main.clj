(ns guilecheat.main
  (:require
   [clojure.string  :as str]
   [clojure.zip     :as zip]
   [hickory.core    :as hick]
   [hickory.select  :as sel])) 

(defonce !document (atom nil))

(def external-url "https://doc.guix.gnu.org/guile/latest/en/guile.html")

(def secsel
  (sel/or
    (sel/class :chapter-level-extent)
    (sel/class :section-level-extent)
    (sel/class :subsection-level-extent)
    (sel/class :subsubsection-level-extent)))

(defn getem [zipper]
  {:heading (-> zipper
                (sel/up-pred secsel)
                zip/node
                :attrs
                :id)
   :name    (->> zipper
                 zip/node
                 (sel/select (sel/descendant (sel/class :def-name)))
                 first
                 :content
                 first)
   :index   (->> zipper
                 zip/node
                 (sel/select (sel/attr :id #(str/starts-with? % "index-")))
                 first
                 :attrs
                 :id)})

(def !deffns
    (->> @!document
         (sel/select-locs (sel/class :deffn))
         (mapv getem)
         delay))
     
(def !heading->deffns
  (delay (group-by :heading @!deffns)))

(def url-replacements
  (into (array-map)
        (map (juxt #(format "_%04x" %)
                   #(str (char %))))
        (range 128)))

(def title-replacements
  (into (array-map "-" " ")
        url-replacements))

(defn heading-id->url
  "Turn HTML id's of chapters and sections into URLs on the GNU homepage"
  [id]
  (format "https://doc.guix.gnu.org/guile/latest/en/html_node/%s.html"
          (reduce-kv str/replace id url-replacements)))

(defn id->title
  "Turn HTML id's of chapters and sections into readable titles"
  [id]
  (reduce-kv str/replace id title-replacements))

(defn deffn->md [{:keys [heading name index]}]
  (format "[%s](%s#%s)" name (heading-id->url heading) index))

(defn deffn->org [{:keys [name index heading]}]
  (format "[[%s#%s][%s]]" (heading-id->url heading) index name))


(defn heading->md [loc]
  (let [indentation (cond ((sel/class :chapter-level-extent) loc)       "##"
                          ((sel/class :section-level-extent) loc)       "###"
                          ((sel/class :subsection-level-extent) loc)    "####"
                          ((sel/class :subsubsection-level-extent) loc) "#####")
        node        (zip/node loc)
        id          (get-in node [:attrs :id])
        title       (id->title id)
        has-deffns? (pos? (count (sel/select (sel/descendant (sel/class :deffn)) node)))
        items       (mapv deffn->md (@!heading->deffns id))]
    (cond (seq items) (str indentation \space title \newline (str/join \newline items))
          has-deffns? (str indentation \space title)
          :else       nil)))

(defn heading->org [loc]
  (let [indentation (cond ((sel/class :chapter-level-extent) loc)       "**"
                          ((sel/class :section-level-extent) loc)       "***"
                          ((sel/class :subsection-level-extent) loc)    "****"
                          ((sel/class :subsubsection-level-extent) loc) "*****")
        node        (zip/node loc)
        id          (get-in node [:attrs :id])
        title       (id->title id)
        has-deffns? (pos? (count (sel/select (sel/descendant (sel/class :deffn)) node)))
        items       (mapv deffn->org (@!heading->deffns id))]
    (cond (seq items) (str indentation \space title \newline (str/join \space items))
          has-deffns? (str indentation \space title)
          :else       nil)))

(defn render-markdown [htree]
  (->> (sel/select-locs secsel htree)
       (keep heading->md)
       (str/join \newline)
       (str "# Guile Cheatsheet\n")))

(defn render-org [htree]
  (->> (sel/select-locs secsel htree)
       (keep heading->org)
       (str/join \newline)
       (str "* Guile Cheatsheet\n")))

(defn -main
  [& args]
  (let [src    (or (second args) external-url)
        dest   (first args)
        html   (slurp src)
        htree  (->> html
                    hick/parse
                    hick/as-hickory
                    (reset! !document))
        output (cond (nil? dest)                 (render-org htree)
                     (str/ends-with? dest "md")  (render-markdown htree)
                     (str/ends-with? dest "org") (render-org htree)
                     :else                       (render-org htree))]
    (if (nil? dest)
      (println output)
      (spit dest output))))
