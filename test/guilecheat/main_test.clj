(ns guilecheat.main-test
  (:require [clojure.test :refer [deftest is testing are]]
            [guilecheat.main :as sut])) ; system under test

(deftest id-conversion
    (are [id title] (= title (sut/id->title id))
      "getopt_002dlong"                 "getopt-long"
      "The-Scheme-shell-_0028scsh_0029" "The Scheme shell (scsh)"))
