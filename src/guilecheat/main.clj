(ns guilecheat.main
  (:require
   [clojure.string  :as str]
   [clojure.walk    :as walk]
   [clojure.zip     :as zip]
   [hickory.core    :as hick]
   [hickory.select  :as sel]))

(def base-url "https://doc.guix.gnu.org/guile/latest/en/")
(def external-url (str base-url "guile.html"))

;;; ├──────────────────── Helpers

;; stripped-down version of Bruno Bonacci's where, without the DSL
;; https://github.com/BrunoBonacci/where/
(defn where
  ([comparator value]
   (where identity comparator value))
  ([extractor comparator value]
   (fn [item] (comparator (extractor item) value))))

(def secsel
  (sel/or
    (sel/class :chapter-level-extent)
    (sel/class :section-level-extent)
    (sel/class :subsection-level-extent)
    (sel/class :subsubsection-level-extent)))

(defn up-to-parent-section [loc]
  (sel/up-pred loc secsel))

(def title-replacements
  (into (array-map "-" " ")
        (map (juxt #(format "_%04x" %)
                   #(str (char %))))
        (range 128)))

(defn heading-id->url
  "Return a URL pointing to the manual section."
  [id]
  (str base-url "html_node/" id ".html"))

(defn id->title
  "Turn HTML id's of chapters and sections into readable titles."
  [id]
  (reduce-kv str/replace id title-replacements))

(defn find-level [loc]
  (sel/count-until up-to-parent-section loc nil?))

;;; ├──────────────────── Parsing

(defn parse-html-file
  [filename-or-url]
  (-> filename-or-url
      slurp
      hick/parse
      hick/as-hickory))

(defn parse-index-row
  [row]
  (let [proc-id (subs (get-in row [:content 0 :content 0 :attrs :href]) 1)
        sec-id  (subs (get-in row [:content 1 :content 0 :attrs :href]) 1)]
    {:section-id   sec-id
     :id           proc-id
     :name         (get-in row [:content 0 :content 0 :content 0 :content 0])
     :section-name (get-in row [:content 1 :content 0 :content 0])
     :href         (str base-url "html_node/" sec-id ".html#" proc-id)}))

(defn find-path
  [loc]
  (loop [path   (list (-> loc zip/node :attrs :id))
         parent (up-to-parent-section loc)]
    (if parent
      (recur (cons (-> parent zip/node :attrs :id) path)
             (up-to-parent-section parent))
      (vec path)))) 

(defn extract-info
  [manual]
  (let [sec->procs
        (->> manual
             (sel/select
               (sel/and
                 (sel/descendant
                   (sel/id :Procedure-Index)
                   (sel/tag :tr))
                 (sel/ancestor
                   (sel/tag :tr)
                   (sel/class :printindex-index-entry))))
             (mapv parse-index-row)
             (remove (where :name str/starts-with? "scm_"))
             (remove (where :name str/starts-with? "SCM_"))
             (group-by :section-id))
        
        step
        (fn reduction-step [{:keys [tree levels] :as acc} loc]
          (let [id (get-in (zip/node loc) [:attrs :id])]
            (if-let [procs (sec->procs id)]
              (let [path (find-path loc)]
                (println path)
                {:tree   (assoc-in tree (conj path :procs) procs)
                 :levels (apply assoc levels (interleave path (range)))})
              acc)))
        
        headings    (sel/select-locs secsel manual)
        ids         (mapv #(get-in (zip/node %) [:attrs :id]) headings)
        ordered-map (sorted-map-by #(< (.indexOf ids %1) (.indexOf ids %2)))

        {t :tree, l :levels}
        (reduce step
                {:tree   ordered-map
                 :levels ordered-map}
                headings)]
    {:levels l
     :procs  sec->procs
     :tree   (walk/postwalk #(if (map? %) (into ordered-map %) %) t)}))

;;; ├──────────────────── Markdown rendering

(defn proc->markdown [{:keys [href name]}]
  (format "[%s](%s)" name href))

(defn heading->markdown [sec->procs [id level]]
  (let [indent  (str/join (repeat (+ 2 level) "#")) 
        title   (id->title id)
        heading (str indent \space title)]
    (if-let [procs (sec->procs id)]
      (->> procs
           (mapv proc->markdown)
           (partitionv-all 8) ;; emacs doesn't like long lines
           (mapv #(str/join \space %))
           (str/join \newline)
           (str heading \newline))
      heading)))

(defn render-markdown [{:keys [levels procs]}]
  (->> levels
       (mapv #(heading->markdown procs %))
       (str/join \newline)
       (str "# Guile Cheatsheet\n")))

;;; ├──────────────────── Orgmode rendering

(defn proc->org [{:keys [href name]}]
  (format "[[%s][%s]]" href name))

(defn heading->org [sec->procs [id level]]
  (let [indent  (str/join (repeat (+ 2 level) "*")) 
        title   (id->title id)
        heading (str indent \space title)]
    (if-let [procs (sec->procs id)]
      (->> procs
           (mapv proc->org)
           (partitionv-all 8) ;; emacs doesn't like long lines
           (mapv #(str/join \space %))
           (str/join \newline)
           (str heading \newline))
      heading)))

(defn render-org [{:keys [levels procs]}]
  (->> levels
       (mapv #(heading->org procs %))
       (str/join \newline)
       (str "* Guile Cheatsheet\n")))

;;; ├──────────────────── Main

(defn -main
  [& [dest src]]
  (let [htree   (parse-html-file (or src external-url))
        content (extract-info htree)
        write   (if (and dest (not= "-" dest))
                  (partial spit dest)
                  #'println)]
    (write (cond (nil? dest)                 (render-org content)
                 (str/ends-with? dest "md")  (render-markdown content)
                 (str/ends-with? dest "org") (render-org content)
                 :else                       (render-org content)))))

;;; └──────────────────── end

#_(-main "guile-cheatsheet.org" "local/guile.html")
#_(-main "guile-cheatsheet.md" "local/guile.html")
