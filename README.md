# guilecheat
A cheatsheet for Guile, and the program that generates it.

## Running the generator
Clojure needs to be installed on your machine.

Generate a Markdown version of the cheatsheet from a local copy of the [Guile reference manual](https://doc.guix.gnu.org/guile/latest/en/guile.html):
``` shell
clojure -M:run-m guile-cheatsheet.md resources/guile.html
```

Fetch the latest version of the manual directly from the web and generate the Markdown cheatsheet from it:
``` shell
clojure -M:run-m guile-cheatsheet.md
```

Same thing, but generate the Orgmode version (the script checks the file extension of the filename you give it):
``` shell
clojure -M:run-m guile-cheatsheet.org
```

## TODO 
- Make an HTML version with a search bar, similar to [Andy Fingerhut's Clojure cheatsheet](https://jafingerhut.github.io/cheatsheet/clojuredocs/cheatsheet-tiptip-no-cdocs-summary.html).
- Put Scheme variables into their own sections
- Capture all Scheme procedures (the current version of the generator program misses a lot of them)

## License
- The generator program in this repository is released under the terms of the MIT license.
- Its output, the cheatsheet itself, is derivative of the Guile Reference Manual and therefore released under the terms of the same license, the [GNU Free Documentation License](https://doc.guix.gnu.org/guile/3.0.11/en/html_node/GNU-Free-Documentation-License.html).

## Screenshots
This is how the Org version looks like in Doom Emacs:
![screenshot of Emacs displaying the Guile cheatsheet](./org_version_in_emacs.png)
