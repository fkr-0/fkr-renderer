;; == fkr-site/src/fkr/theme.cljs ==
(ns fkr.theme
  "Single-tree theming with MUI CssVarsProvider (v6 stable / v5 experimental fallback).
   - Provides `[TP ...children]` once at app root.
   - Provides `[init-color-scheme]` for <head> to prevent theme flash (FOUC).
   - Defines :colorSchemes {:light … :dark …}.
   The third browser-visible `deep-dark` mode is a browser-runtime/CSS overlay
   on the MUI dark color scheme rather than a second renderer tree."
  (:require
   [reagent.core :as r]
   [reagent-mui.material.css-baseline :refer [css-baseline]]
   [reagent-mui.styles :as styles]
   ["@mui/material/styles" :as styles-js]))
;; --- internal helpers ---------------------------------------------------------

(defn ^:private js-extend-theme
  "Prefer stable extendTheme; fallback to experimental (MUI v5)."
  [opts]
  (let [stable (.-extendTheme styles-js)
        exp    (.-experimental_extendTheme styles-js)]
    (if stable
      (stable (clj->js opts))
      (exp    (clj->js opts)))))

(def ^:private css-vars-provider*
  "Prefer stable CssVarsProvider; fallback to experimental_CssVarsProvider."
  (let [stable (.-CssVarsProvider styles-js)
        exp    (.-experimental_CssVarsProvider styles-js)]
    (when (or stable exp)
      (r/adapt-react-class (or stable exp)))))

(def ^:private init-color-scheme-script*
  "Prefer stable getInitColorSchemeScript; fallback to experimental."
  (let [stable (.-getInitColorSchemeScript styles-js)
        exp    (.-experimental_getInitColorSchemeScript styles-js)]
    (when (or stable exp)
      (r/adapt-react-class (or stable exp)))))

;; --- shared geometry (from your previous base) --------------------------------

(def base-typography
  {:fontFamily "monospace"
   :lineHeight 1.72
   :body1 {:fontSize "1rem" :lineHeight 1.72}
   :body2 {:fontSize "0.9rem" :lineHeight 1.6}
   :caption {:fontSize "0.75rem" :lineHeight 1.4 :fontWeight 400}
   :h1 {:fontSize "2rem"  :fontWeight 700 :lineHeight 1.2}
   :h2 {:fontSize "1.5rem" :fontWeight 600 :lineHeight 1.3}
   :h3 {:fontSize "1.5rem" :fontWeight 600 :lineHeight 1.35}
   :h4 {:fontSize "1.2rem" :fontWeight 600 :lineHeight 1.45}})

(def breakpoints
  {:values {:xs 400 :sm 600 :md 900 :lg 1200 :xl 1536}})

;; --- color schemes (light / dark) --------------------------------------------

(def light-scheme
  {:palette {:mode "light"
             :primary   {:main "#3d3d3d"}
             :secondary {:main "#469aa9"}
             :background {:paper "#e8e8e8" :default "#f4f4f4"}
             :text {:primary "#1f1f1f" :secondary "#3a3a3a"}}})

(def dark-scheme
  {:palette {:mode "dark"
             :primary   {:main "#77b3c5"}
             :secondary {:main "#3979ea"}
             :background {:paper "#2f252f" :default "#121212"}
             :divider "rgba(255, 255, 255, 0.12)"
             :text {:primary "#f3e4e4" :secondary "#bbbbbb"}}})

;; --- the single theme with CSS variables --------------------------------------

(def cssvars-theme
  (js-extend-theme
   {:cssVarPrefix "fkr"                  ;; => --fkr-palette-primary-main, etc.
    :typography   base-typography
    :breakpoints  breakpoints
    :colorSchemes {:light light-scheme   ;; active for [data-mui-color-scheme=\"light\"]
                   :dark  dark-scheme}})) ;; active for [data-mui-color-scheme=\"dark\"]

;; --- public API ---------------------------------------------------------------

(defn TP
  "Top-level Theme Provider. Wrap your app once:
     [TP
       [app-root …]]"
  [& children]
  (if css-vars-provider*
    (r/as-element
     (into [css-vars-provider* {:theme cssvars-theme}
            [css-baseline]]
           children))
    (r/as-element
     (into [:<>]
           children))))

(defn init-color-scheme
  "SSR: inject in <head> to prevent flash of wrong theme:
     [theme/init-color-scheme]"
  []
  (when init-color-scheme-script*
    [init-color-scheme-script*]))
;; == end/fkr-site/src/fkr/theme.cljs ==
