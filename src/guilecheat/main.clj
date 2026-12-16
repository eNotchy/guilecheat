(ns guilecheat.main
  (:require
   [clojure.string  :as str]
   [clojure.zip     :as zip]
   [hickory.core    :as hick]
   [hickory.select  :as sel]))

(def external-url "https://doc.guix.gnu.org/guile/latest/en/guile.html")

(def secsel
  (sel/or
    (sel/class :chapter-level-extent)
    (sel/class :section-level-extent)
    (sel/class :subsection-level-extent)
    (sel/class :subsubsection-level-extent)))

(defn up-to-parent-section [loc]
  (sel/up-pred loc secsel))

(def url-replacements
  (into (array-map)
        (map (juxt #(format "_%04x" %)
                   #(str (char %))))
        (range 128)))

(def title-replacements
  (into (array-map "-" " ")
        url-replacements))

(defn heading-id->url
  "Return an URL pointing to the manual section."
  [id]
  (format "https://doc.guix.gnu.org/guile/latest/en/html_node/%s.html"
          (reduce-kv str/replace id url-replacements)))

(defn id->title
  "Turn HTML id's of chapters and sections into readable titles."
  [id]
  (reduce-kv str/replace id title-replacements))

(defn find-level [loc]
  (sel/count-until up-to-parent-section loc nil?))

(defn deffn->name+index [node]
  {:name  (->> node
               (sel/select (sel/class :def-name))
               first
               :content
               first)
   :index (->> node
               (sel/select (sel/attr :id #(str/starts-with? % "index-")))
               first
               :attrs
               :id)})

;;; ├──────────────────── Markdown rendering

(defn deffn->markdown [heading {:keys [name index]}]
  (format "[%s](%s#%s)" name (heading-id->url heading) index))

(defn heading->markdown [loc]
  (let [indent    (-> loc
                      find-level
                      inc
                      (repeat "#")
                      str/join)
        node      (zip/node loc)
        id        (get-in node [:attrs :id])
        title     (id->title id)
        from-subs (->> (assoc-in node [:attrs :class] "")
                       (sel/select (sel/descendant secsel (sel/class :deffn)))
                       set)
        deffns    (->> node
                       (sel/select (sel/class :deffn))
                       (remove from-subs)
                       (mapv deffn->name+index)
                       (mapv #(deffn->markdown id %))
                       (str/join \space))]
    (if (str/blank? deffns)
      (str indent \space title)
      (str indent \space title \newline deffns))))

(defn render-markdown [htree]
  (->> htree
       (sel/select-locs (sel/and secsel (sel/has-descendant (sel/class :deffn))))
       (mapv heading->markdown)
       (str/join \newline)
       (str "# Guile Cheatsheet\n")))

;;; ├──────────────────── Orgmode rendering

(defn deffn->org [heading {:keys [name index]}]
  (format "[[%s#%s][%s]]" (heading-id->url heading) index name))

(defn heading->org [loc]
  (let [indent    (-> loc
                      find-level
                      inc
                      (repeat "*")
                      str/join)
        node      (zip/node loc)
        id        (get-in node [:attrs :id])
        title     (id->title id)
        from-subs (->> (assoc-in node [:attrs :class] "")
                       (sel/select (sel/descendant secsel (sel/class :deffn)))
                       set)
        deffns    (->> node
                       (sel/select (sel/class :deffn))
                       (remove from-subs)
                       (mapv deffn->name+index)
                       (mapv #(deffn->org id %))
                       (str/join \space))]
    (if (str/blank? deffns)
      (str indent \space title)
      (str indent \space title \newline deffns))))

(defn render-org [htree]
  (->> htree
       (sel/select-locs (sel/and secsel (sel/has-descendant (sel/class :deffn))))
       (mapv heading->org)
       (str/join \newline)
       (str "* Guile Cheatsheet\n")))

;;; ├──────────────────── Main

(defn -main
  [& args]
  (let [src   (or (second args) external-url)
        dest  (first args)
        htree (-> src
                  slurp
                  hick/parse
                  hick/as-hickory)
        write (if (and dest (not= "-" dest))
                (partial spit dest)
                #'println)]
    (write (cond (nil? dest)                 (render-org htree)
                 (str/ends-with? dest "md")  (render-markdown htree)
                 (str/ends-with? dest "org") (render-org htree)
                 :else                       (render-org htree)))))
