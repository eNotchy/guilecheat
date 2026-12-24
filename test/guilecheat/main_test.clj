(ns guilecheat.main-test
  (:require [clojure.test :refer [deftest is testing are]]
            [guilecheat.main :as sut])) ; system under test

(deftest id-conversion
    (are [id title] (= title (sut/id->title id))
      "getopt_002dlong"                 "getopt-long"
      "The-Scheme-shell-_0028scsh_0029" "The Scheme shell (scsh)"))

(deftest url-generation
    (are [id url] (= url (sut/heading-id->url id))
      "Textual-I_002fO"
      "https://doc.guix.gnu.org/guile/latest/en/html_node/Textual-I_002fO.html"

      "LALR_00281_0029-Parsing"
      "https://doc.guix.gnu.org/guile/latest/en/html_node/LALR_00281_0029-Parsing.html"

      "The-Scheme-shell-_0028scsh_0029"
      "https://doc.guix.gnu.org/guile/latest/en/html_node/The-Scheme-shell-_0028scsh_0029.html"))
