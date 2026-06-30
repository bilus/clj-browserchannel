(defproject bilus/clj-browserchannel-jetty-adapter "0.0.7"
  :description "Jetty async adapter for BrowserChannel"
  :url "https://github.com/bilus/clj-browserchannel"
  :license {:name "MIT"
            :url  "https://opensource.org/licenses/MIT"}
  :dependencies [[ring/ring-core "1.3.1"]
                 [ring/ring-servlet "1.3.1"]
                 [org.eclipse.jetty/jetty-server "8.1.16.v20140903"];; includes ssl
                 [bilus/clj-browserchannel-server "0.1.3"]]
  :deploy-repositories [["clojars" {:url "https://clojars.org/repo"
                                    :username :env/clojars_username
                                    :password :env/clojars_password
                                    :sign-releases false}]]
  :profiles {:provided
              {:dependencies
                [[org.clojure/clojure "1.6.0"]]}})
