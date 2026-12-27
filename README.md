# fkr-renderer

Static ClojureScript renderer for a separate Markdown publication. Use Java 21, Clojure, Node 22, pnpm 10.28, Python 3.10+, ImageMagick, Git and Bash.

    pnpm install --frozen-lockfile
    bash scripts/pages.sh ../fkr.dev
    python3 -m http.server 8080 --directory build

Use the renderer commit recorded by the site. The build stages assets under target/public, validates and assembles Markdown plus EDN metadata into target/fkr-content.edn, compiles the browser and static code, builds responsive images and audits local links. No Org, SQLite or source repository access is required. The site owns the Pages workflow.

The default local build targets https://fkr.dev/. Set SITE_URL=https://fkr-0.github.io/fkr.dev for project Pages and serve build under /fkr.dev/ when previewing. Preserve the output URLs and review the theme and vendor licenses before redistribution. Generated resources, config, compiler caches and build outputs are disposable.
