(ns fkr.components.mui-image
  "A clean, warning-free Reagent component that mirrors `mui-image` behavior
   using modern React/MUI semantics. No `defaultProps`; we merge CLJS defaults
   into user props. Works with Reagent + reagent-mui (MUI v5+).
   replace old impl by requiring: 
   Public API (props map, all optional unless noted):
   - :src                 ;; (required) string
   - :alt                 ;; string
   - :height              ;; number|string   e.g. 240 or \"100%\"
   - :width               ;; number|string   e.g. 320 or \"100%\"
   - :intrinsic-height    ;; positive number; emitted as the <img> height attribute
   - :intrinsic-width     ;; positive number; emitted as the <img> width attribute
   - :position            ;; \"static\"|\"relative\"|\"absolute\"|\"fixed\"|\"sticky\"
   - :fit                 ;; \"contain\"|\"cover\"|\"fill\"|\"none\"|\"scale-down\"
   - :style               ;; map (extra styles for <img>)
   - :class-name          ;; string for <img> class
   - :show-loading        ;; boolean | React node (hiccup). true => default spinner
   - :error-icon          ;; boolean | React node (hiccup). true => default broken-image icon
   - :shift               ;; false|nil|:top|:bottom|:left|:right   (animates from given side)
   - :distance            ;; number|string, how far to shift before load (default 100)
   - :shift-duration      ;; number|null, ms for shift transition (default 0.3 * :duration)
   - :bg-color            ;; string, wrapper background
   - :wrapper-style       ;; map, styles for outer wrapper div
   - :icon-wrapper-style  ;; map, styles for overlay icon wrapper
   - :wrapper-class-name  ;; string, class for wrapper
   - :icon-wrapper-class-name ;; string, class for overlay wrapper
   - :duration            ;; number, ms for materialize animation (default 3000)
   - :easing              ;; CSS timing-function string
   - :on-load             ;; (fn [event]) user hook
   - :on-error            ;; (fn [event]) user hook

   Example:
   (defn about-hero []
     [mui-image {:src \"/img/me.jpg\"
                 :alt \"Portrait\"
                 :height 320
                 :width \"100%\"
                 :fit \"cover\"
                 :bg-color \"#111\"
                 :show-loading true
                 :error-icon true
                 :shift :bottom
                 :distance 80
                 :duration 1500
                 :wrapper-class-name \"hero-img\"
                 :class-name \"rounded-2xl\"}])"
  (:require
   [clojure.string :as str]
   [reagent.core :as r]
   [reagent-mui.styles :as styles]
   [reagent-mui.material.circular-progress :refer [circular-progress]]))

;; -- internal helpers ---------------------------------------------------------

(defn- camel
  "Convert kebab keyword or string to lowerCamelCase string: :background-color -> \"backgroundColor\""
  [k]
  (let [s (cond
            (keyword? k) (name k)
            (symbol?  k) (name k)
            :else        (str k))
        parts (str/split s #"-")]
    (apply str (first parts) (map str/capitalize (rest parts)))))

(defn- ->js-style
  "Convert a CLJ map with kebab/keyword keys into a JS style object with camelCase keys.
   Nil map -> empty JS object."
  [m]
  (let [o (js-obj)]
    (when (map? m)
      (doseq [[k v] m]
        (aset o (camel k) v)))
    o))

(defn- merge-styles->js
  "Merge any number of CLJ style maps (later wins) and return a single JS style object."
  [& ms]
  (reduce (fn [target style-map]
            (.assign js/Object target (->js-style style-map))
            target)
          (js-obj)
          (remove nil? ms)))

(defn- broken-image-icon
  "Default error icon as hiccup SVG (no extra deps)."
  [{:keys [size color] :or {size 56 color "#bdbdbd"}}]
  [:svg {:viewBox "0 0 24 24"
         :width size :height size
         :style {:display "block" :opacity 0.85 :user-select "none"}}
   [:path {:fill color
           :d "M21 5v6.59l-2.29-2.3c-.39-.39-1.03-.39-1.42 0L14 12.59 10.71 9.3a.9959.9959 0 0 0-1.41 0L6 12.59 3 9.58V5c0-1.1.9-2 2-2h14c1.1 0 2 .9 2 2zm-3 6.42
                3 3.01V19c0 1.1-.9 2-2 2H5c-1.1 0-2-.9-2-2v-6.58l2.29 2.29c.39.39 1.02.39 1.41 0l3.3-3.3 3.29 3.29c.39.39 1.02.39 1.41 0l3.3-3.28z"}]])

;; Styled <img/> with local keyframes (MUI styled API via reagent-mui)
(def Img
  ;; NOTE: Theme param not used here, but can be threaded in later for palette-aware filters.
  ;; (r/adapt-react-class

  (styles/styled "img"
                 (fn [_theme]
                   #js {"@keyframes materialize"
                        #js {"0%"   #js {:filter "saturate(20%) contrast(50%) brightness(120%)"}
                             "75%"  #js {:filter "saturate(60%) contrast(100%) brightness(100%)"}
                             "100%" #js {:filter "saturate(100%) contrast(100%) brightness(100%)"}}})))

;; -- core component -----------------------------------------------------------

(def ^:private defaults
  {:alt ""
   :height "100%"
   :width  "100%"
   :position "relative"
   :fit "cover"
   :show-loading false
   :error-icon  true
   :shift false                   ;; or :top/:bottom/:left/:right
   :distance 100
   :shift-duration nil            ;; ms; defaults to 0.3 * :duration when nil
   :bg-color "inherit"
   :duration 3000
   :easing "cubic-bezier(0.7, 0, 0.6, 1)"
   :class-name ""
   :wrapper-class-name ""
   :icon-wrapper-class-name ""})

(defn mui-image
  "Reagent component reimplementing `mui-image` with modern, warning-free semantics."
  [props]
  (r/with-let [loaded?  (r/atom false)
               errored? (r/atom false)]
    (let [p                 (merge defaults props)
          {:keys [src alt height width position fit style class-name
                  show-loading error-icon shift distance shift-duration
                  bg-color wrapper-style icon-wrapper-style
                  wrapper-class-name icon-wrapper-class-name
                  duration easing on-load on-error]} p

          ;; any extra props intended for <img/> (e.g., :src-set, :ref, :loading, :decoding)
          known-keys       (set (keys defaults))
          known-keys       (into known-keys
                                 [:src :style :wrapper-style :icon-wrapper-style
                                  :wrapper-class-name :icon-wrapper-class-name
                                  :on-load :on-error])
          img-extra        (apply dissoc p known-keys)

          ;; compute composed styles
          wrapper-style*   (merge {:width width
                                   :height height
                                   :display "flex"
                                   :justify-content "center"
                                   :align-items "center"
                                   :background-color bg-color}
                                  wrapper-style)
          ;; transition pieces
          shift-key        (when (keyword? shift) (name shift))
          shift-dur-ms     (or shift-duration (Math/round (* 0.3 duration)))
          transition-prop  (str (when shift-key (str shift-key ", ")) "opacity")
          transition-dur   (str (when shift-key (str shift-dur-ms "ms, "))
                                (Math/round (/ duration 2)) "ms")
          base-img-style   {:position position
                            :width "100%" :height "100%"
                            :object-fit fit
                            :transition-property transition-prop
                            :transition-duration transition-dur
                            :transition-timing-function easing
                            ;; SSR/static output must be paint-ready. Hiding every image until a
                            ;; client-side load event forces badger to reveal the page after first
                            ;; paint and creates a visible flash. Optional materialize/shift effects
                            ;; still begin after on-load without changing the initial layout.
                            :opacity 1
                            :animation (when @loaded? (str "materialize " duration "ms 1 " easing))}
          shift-style      (when shift-key
                             {(keyword shift-key) (if @loaded? 0 distance)})
          img-style*       (merge base-img-style shift-style style)

          icon-wrapper*    (merge {:width "100%"
                                   :margin-left "-100%"
                                   :display "flex"
                                   :justify-content "center"
                                   :align-items "center"
                                   :opacity (if @loaded? 0 1)}
                                  icon-wrapper-style)

          ;; choose nodes for loading/error
          error-node       (cond
                             (and (some? error-icon) (not (boolean? error-icon)))
                             error-icon
                             (true? error-icon)
                             [broken-image-icon {:size 56 :color "#bdbdbd"}]
                             :else nil)
          loading-node     (cond
                             (and (some? show-loading) (not (boolean? show-loading)))
                             show-loading
                             (true? show-loading)
                             [circular-progress {:size 56 :thickness 6}]
                             :else nil)

          ;; event handlers
          on-load*         (fn [e]
                             (reset! loaded? true)
                             (reset! errored? false)
                             (when (fn? on-load) (on-load e)))
          on-error*        (fn [e]
                             (reset! errored? true)
                             (reset! loaded? false)
                             (when (fn? on-error) (on-error e)))]

      [:div {:style (merge-styles->js wrapper-style*)
             :class (str "mui-image-wrapper " wrapper-class-name)}
       ;; IMAGE
       [Img (merge {:src src
                    :alt (or alt "")
                    :style (merge-styles->js img-style*)
                    :class (str "mui-image-img " class-name)
                    :on-load on-load*
                    :on-error on-error*}
                   ;; forward any additional <img> attributes
                   img-extra)]
       ;; OVERLAY (error + loading)
       (when (or show-loading error-icon)
         [:div {:style (merge-styles->js icon-wrapper*)
                :class (str "mui-image-iconWrapper " icon-wrapper-class-name)}
          (when (and error-node @errored?)
            error-node)
          (when (and loading-node (not @errored?) (not @loaded?))
            loading-node)])])))

;; == end/mui_image.cljs ==
