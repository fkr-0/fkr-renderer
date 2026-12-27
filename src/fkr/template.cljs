(ns fkr.template)

(def template
  [:html {:lang "en"}
   [:head
    :volcano/head
    ;; Apply the persisted theme before CSS can paint. This stays external because the
    ;; production CSP intentionally permits only same-origin scripts, not inline JS.
    [:script {:src "/assets/js/theme-prepaint.js", :type "text/javascript"}]
    ;; The header is the primary above-the-fold image. The production image optimizer
    ;; rewrites this JPEG reference to the generated WebP alongside the CSS background.
    [:link {:href "/assets/header.jpg", :rel "preload", :as "image", :fetchpriority "high"}]
    ;; Critical CSS must be render-blocking before the static banner/about markup is painted.
    [:link {:href "/assets/css/style.css", :rel "stylesheet", :type "text/css"}]]
   ;; Body style should be handled by CSS and Material UI's CssBaseline via the theme.
   [:body
    ;; :volcano/hiccups is where the main content rendered by fkr.pages.base/render will be injected.
    ;; This content already includes CssBaseline from Material UI, which handles body styling.
    :volcano/hiccups

    ;; Runtime enhancement bundle.
    ;; Optional Prism/Vega/MathJax resources are injected by fkr.lib.build only on
    ;; pages whose rendered markup needs them.
    [:script {:src "/assets/js/badger.js", :type "text/javascript", :defer true}]]])
