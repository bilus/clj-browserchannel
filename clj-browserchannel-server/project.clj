(defproject bilus/clj-browserchannel-server "0.1.3"
  :description "BrowserChannel server implementation in Clojure"
  :url "https://github.com/bilus/clj-browserchannel"
  :license {:name "MIT"
            :url  "https://opensource.org/licenses/MIT"}
  :dependencies [[ring/ring-core "1.3.1"]
                 [org.clojure/data.json "0.2.5"]]
  :deploy-repositories [["clojars" {:url "https://clojars.org/repo"
                                    :username :env/clojars_username
                                    :password :env/clojars_password
                                    :sign-releases false}]]
  :profiles {:provided
              {:dependencies
                [[org.clojure/clojure "1.6.0"]]}})
