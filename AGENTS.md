# UI Framework — Agent Guide

A cross-target component library for Clojure, ClojureScript (Replicant), and Squint (Eucalypt). Components are `.cljc` files using reader conditionals. CSS is generated from EDN tokens via Babashka.

## Installation (Git Dependency)

**NEVER use git submodules or worktrees** — they cause stale checkouts, missing theme CSS, and broken builds across repos.

Add as a **git dependency** in `bb.edn` or `deps.edn`:

```edn
{:deps {clj-ui-framework/clj-ui-framework
        {:git/url "https://github.com/floscr/clj-ui-framework"
         :sha "<latest-sha>"}}
 :paths ["src"]}
```

Babashka/Clojure resolves the dependency automatically — no manual path or submodule needed.

### CSS — CRITICAL

All component CSS and design tokens are bundled into **one CSS string** by `ui.css.gen/build-css`. This function finds default tokens and component CSS files on the classpath automatically — no paths to configure.

**Add a bb task** in your app's `bb.edn`:

```edn
ui:css
{:doc "Generate UI framework CSS"
 :requires ([ui.css.gen :as css])
 :task (css/build-css {:output "resources/public/ui.css"})}
```

Then run `bb ui:css` and include it in your HTML:

```html
<link rel="stylesheet" href="/ui.css">
```

**Custom theme** — pass token overrides (deep-merged with defaults):

```edn
;; Blue accent instead of purple
ui:css
{:requires ([ui.css.gen :as css])
 :task (css/build-css {:output "resources/public/ui.css"
                       :scales {:color {:accent {:hue 220}}}})}
```

**Generate at server boot** — `build-css` returns a CSS string, no file needed:

```clojure
(require '[ui.css.gen :as css])
(def theme-css (css/build-css))           ; default theme
(def theme-css (css/build-css {:tokens {:accent "var(--accent-600)"}})) ; override
```

**Do not duplicate theme tokens** in your app's CSS. If colors/spacing look wrong, you're missing the generated CSS.

**Watch mode** — auto-rebuild CSS when component styles or tokens change:

```edn
watch:css
{:doc "Watch and rebuild UI CSS on changes"
 :requires ([ui.css.gen :as css])
 :task (css/watch-css {:output "resources/public/ui.css"})}
```

`watch-css` automatically watches all `src/ui/*.css` component styles and `theme/tokens.edn` from the classpath. Pass `:watch` to add extra files or directories:

```edn
watch:css
{:requires ([ui.css.gen :as css])
 :task (css/watch-css {:output "resources/public/ui.css"
                       :watch ["src/my-app.css" "src/styles/"]
                       :scales {:color {:accent {:hue 220}}}})}
```

Options (in addition to all `build-css` options):
- `:watch` — vector of extra file paths or directories to watch
- `:interval` — poll interval in ms (default 500)
- `:on-rebuild` — callback `(fn [{:keys [output css]}])` called after each successful rebuild

The function blocks the calling thread. Run it as a standalone bb task (`bb watch:css`).

### JS Runtime — Components with Client-Side Interactivity

Some components (context menus, tooltips, etc.) need browser-side JS for positioning and event handling. The JS runtime is pre-built and bundled in the repo — no build step required.

**Get the JS string** (e.g. to inline in `<script>`):

```clojure
(require '[ui.css.gen :as css])
(def runtime-js (css/build-js))           ; returns JS string
```

**Write to a file:**

```clojure
(css/build-js {:output "resources/public/ui-runtime.js"})
```

**Add to your HTML** — load before app code:

```html
<script>{runtime-js}</script>
<!-- or as external file -->
<script src="/ui-runtime.js"></script>
```

Without this script, components that need client-side interactivity (context menus, tooltips) won't work in hiccup/server-rendered targets.

**Squint apps** — squint can't resolve git deps. Use `ui.setup/setup!` which symlinks sources AND generates CSS. Add `lib/ui` and `lib/theme.css` to `.gitignore`.

**Updating** — bump the `:sha` in `bb.edn`/`deps.edn`, then re-run `bb ui:css` (or `bb frontend:setup` for squint apps).

### Example: Babashka Server

A full working example lives in `examples/babashka-server/`. It demonstrates:
- Using the framework as a git dep
- Generating CSS at server boot (no build step, no static CSS files)
- Rendering components via hiccup on the server

**`bb.edn`:**

```edn
{:deps {clj-ui-framework/clj-ui-framework
        {:git/url "https://github.com/floscr/clj-ui-framework"
         :git/sha "<sha>"}}
 :paths ["src"]

 :tasks
 {serve
  {:doc "Start the example server"
   :requires ([example.server :as server])
   :task (do (server/start! {:port 8090})
             (deref (promise)))}}}
```

**Server pattern** — generate CSS once, inline it in `<style>`:

```clojure
(ns example.server
  (:require [org.httpkit.server :as http]
            [hiccup2.core :as h]
            [ui.css.gen :as css]
            [ui.button :as button]))

(def theme-css (css/build-css))  ; generated once at boot
(def runtime-js (css/build-js))  ; pre-built JS for interactive components

(defn page []
  (str (h/html
    [:html
     [:head [:style (h/raw theme-css)]]
     [:body
      (button/button {:variant :primary} "Click me")
      [:script (h/raw runtime-js)]]])))
```

The JS runtime is only needed for components with client-side interactivity (context menus, tooltips, etc.). If you only use static components like buttons and cards, you can skip it.

```clojure
(defn handler [_]
  {:status 200
   :headers {"Content-Type" "text/html"}
   :body (page)})

(defn start! [{:keys [port]}]
  (http/run-server #'handler {:port port}))
```

Run with `bb serve`. No build step required — CSS is generated from tokens at startup.

## Project Structure

```
src/
  theme/tokens.edn          # Design tokens (colors, borders, shadows, radii)
  ui/
    theme.cljc               # Token helpers (css-var)
    theme_model.cljc         # Parametric themes → CSS custom properties (see Theme System)
    themes.cljc              # Built-in theme catalog (light + dark pairs)
    button.cljc              # Button component (reference implementation)
    button.css               # Button component styles (read by gen.clj)
    page.cljc / settings.cljc / metric.cljc / list_row.cljc
                             # The page layer: container, header, sections,
                             # settings rows, metrics, record rows (see
                             # § Composing a Screen)
    css/gen.clj              # EDN → CSS generator (babashka)
    js/                      # Shared JS runtime (squint source → compiled IIFE)
      squint.edn             # Squint compiler config for this directory
      context_menu.cljs      # Context menu JS runtime
dist/
  theme.css                  # Generated CSS (tokens + component styles)
  ui-runtime.js              # Compiled JS runtime (squint → esbuild bundle)
test/ui/
  button_test.clj            # Unit tests for button-classes, button component
  theme_test.clj             # Unit tests for CSS generation
  theme_model_test.clj       # Parametric themes, the built-in catalog
dev/
  index.html                 # Tab shell with iframes for all 3 targets
  hiccup/src/dev/hiccup.clj  # Babashka httpkit server (port 3003): shell, routes, target pages
  hiccup/src/dev/site.clj    # Catalogue site: / (by category), /components/<id> (examples with
                             # Preview/Code + sidecar sections), /components/<id>/markdown, /llms.txt
  shared/src/dev/example.cljc          # Example helpers (example, row, column, sx, cls)
  shared/src/dev/examples/<name>.cljc  # Per-component example sets, registered in
  shared/src/dev/examples/registry.cljc # dev.examples.registry (all three targets render from it)
  replicant/                 # shadow-cljs + Replicant (port 3001)
  squint/                    # Vite + Squint + Eucalypt (port 3002)
```

## Commands

```sh
bb build-theme    # Generate dist/theme.css, copy to dev targets
bb build-js-runtime # Compile squint JS runtime into dist/ui-runtime.js
bb test           # Run all unit tests
bb dev            # Start all dev servers in tmux (ui-dev session)
bb dev:stop       # Stop dev tmux session
bb dev:restart    # Restart all dev servers
bb dev:attach     # Attach to dev tmux session
bb dev:logs       # Show recent dev server logs
bb dev:status     # Show dev server status
bb dev-hiccup     # Start hiccup server only (port 3003)
bb dev-replicant  # Start replicant dev only (port 3001)
bb dev-squint     # Start squint dev only (port 3002)
bb list-components        # List all components + public API
bb list-icons             # List all icons (* = dedicated filled variant)
bb gen-docs               # Regenerate docs/components.md
bb scan-consumers         # Find repos depending on this framework
bb sync-consumer-agents   # Upsert UI-framework note into consumers' AGENTS.md
```

Replicant and squint need `npm install` in their dev directories first.

## Deploying / Releasing — CRITICAL

**Release with `bb release` — never push remotes by hand.** It runs the
whole pipeline: tests, rebuilds the JS runtime and both demo SPAs, commits
changed build artifacts, pushes `master` to **all three remotes**, and
prints the sha consumers pin:

```sh
bb release
```

The three remotes it covers (a sha that reaches only one of the git-dep
mirrors breaks consumers pinning the other — this has happened):

- `origin` (git.example.com, gitea) — source-of-truth mirror most
  consumers pull as a git dependency.
- `github` (`github.com/floscr/clj-ui-framework`) — some consumers
  (currently **xi**) pin the GitHub URL instead.
- `hetzner` — the deploy target: its post-receive hook regenerates
  `dist/theme.css`, copies assets to dev targets, and restarts the
  running service.

Why the demo builds are part of the release: the production server
(ui.example.com) serves hiccup live, but the Replicant and Squint
SPAs as **committed static builds** at `/replicant/` and `/squint/` (the
server has no node/npm — same reason `src/ui/ui-runtime.js` is committed).
`bb release` rebuilds them (`bb build-demos`) and commits the artifacts
before pushing.

Releasing pushes shared remotes and restarts the demo service — a
hard-to-reverse action. Only run `bb release` when explicitly asked.

## Rolling Out a Shared Resource to All Consumers

When a shared component/feature/fix is added here and should reach the
consumer apps ("update all consumers"), follow this pipeline. Steps 2+
are shared/hard-to-reverse — only run them when explicitly asked to roll
out/deploy.

1. **Verify in the framework**: `bb check-dev`, and `bb gen-docs`
   (if components/icons changed). Commit.
2. **Release**: `bb release` — runs the tests, rebuilds + commits the
   build artifacts, pushes all three remotes (origin, github, hetzner)
   and prints the new full sha to pin.
3. **Find consumers**: `bb scan-consumers` — lists every consumer project
   and marks stale pins.
4. **Bump the active consumers** (sed-replace the old full sha with the new
   one — shas are pinned in full 40-char form):
   - `~/.config/dotfiles/modules/services/bb-services/server-lib/{bb.edn,deps.edn}`
     — covers all bb-services transitively (photos, music-server,
     explorer, image-editor, media-server, …). Commit only those two
     files — the dotfiles repo often has unrelated WIP.
   - `~/Code/Projects/xi/deps.edn` — xi ALSO carries checked-in static
     assets; refresh them from here:
     `cp dist/theme.css  ~/Code/Projects/xi/resources/public/theme.css`
     `cp dist/ui-runtime.js ~/Code/Projects/xi/resources/public/ui-runtime.js`
     (theme.css only needed for CSS changes, ui-runtime.js only for
     `src/ui/js/` changes)
   - other scanned repos (clj-ui-org, docscan, xi-* …) are bumped on
     demand, not part of the standard rollout
5. **New JS runtime module?** Squint/Replicant SPAs only bundle modules
   they require — add a side-effect require (e.g. `[ui.js.gestures]`) to
   each SPA main: `photos/app/photos/main.cljs`,
   `music-server/app/music/main.cljs`, `explorer/app/explorer/main.cljs`.
   Hiccup/server-rendered apps and xi get it free via `ui-runtime.js`.
6. **Rebuild consumer SPAs**:
   - bb-services: `bb build` in `photos` (plus `bb collector:build` — the
     collector builds from inside the photos dir), `music-server`,
     `explorer`, `image-editor` (dist dirs are untracked — nothing to commit)
   - xi: `bb web:build`
7. **Commit the consumer repos** (dotfiles + xi) with the sha bump +
   rebuilt assets.
8. **Deploy to the home server**: `hey push:home-server --no-build` (the
   host is whatever `hosts/home-services.nix` `host` points at; since
   Oct 2026 that is thinknixx1 = `100.64.0.4`, before it was the pi4 at
   `100.64.0.3`). Then verify over tailscale `http://100.64.0.4:<port>`
   (NOT the LAN alias): xi 1414, media 8096, music 8097, photos 8100,
   ebook 8101, editor 8102, willhaben 8113, share 8114, service-theme
   8116, streaks 8121. Poll until every port returns 200 (services take
   1 to 2 min to restart while they fetch the new sha), then grep a served
   page / `theme.css` / bundle for a marker string from the change to
   confirm the new version is actually live. No bb-service pins its own
   sha any more (ebook-reader, lights and desktop-remote-control dropped
   theirs 2026-11-15): every one moves with server-lib.

   **xi has uncommitted work?** The full deploy rebuilds xi from its
   working tree and would ship that work. Deploy only the bb-services
   instead with `hey push:home-server --service a,b,...` (builds their SPAs,
   rsyncs dotfiles, restarts just those units, skips xi unless `xi-agent`
   is listed), and leave the xi bump for its next full deploy. List the
   pi's app units with:
   `nix eval --json .#nixosConfigurations.pi4.config --apply 'c: builtins.filter (n: (c.modules.services.${n}.enable or false) && (c.systemd.services ? ${n}) && ((c.systemd.services.${n}.serviceConfig.Type or "simple") != "oneshot")) (builtins.attrNames c.modules.services)'`
9. **AGENTS sync**: if the consumer set changed, run
   `bb sync-consumer-agents` (idempotent) so new consumers get the
   UI-framework section.

## Reader Conditional Order — CRITICAL

Squint reads `.cljc` files and matches `:cljs` if it appears before `:squint`. **Always put `:squint` first:**

```clojure
;; CORRECT — squint picks :squint
#?(:squint (do-squint-thing)
   :cljs   (do-cljs-thing)
   :clj    (do-clj-thing))

;; WRONG — squint picks :cljs, never reaches :squint
#?(:clj    (do-clj-thing)
   :cljs   (do-cljs-thing)
   :squint (do-squint-thing))
```

For conditional defs, use the splicing form inside `do`:

```clojure
(do
  #?@(:squint []
      :cljs [(defn some-cljs-only-fn [x] ...)]))
```

## Target Differences at a Glance

| Concern | `:clj` (Hiccup) | `:cljs` (Replicant) | `:squint` (Eucalypt) |
|---------|------------------|---------------------|----------------------|
| Keywords | Clojure keywords | CLJS keywords | Strings |
| `name` | `clojure.core/name` | `cljs.core/name` | Not available — stub it |
| `:class` | String `"btn btn--primary"` | Vector `["btn" "btn--primary"]` | String `"btn btn--primary"` |
| `:style` | String `"color: red;"` | Map `{:color "red"}` | Map `{"color" "red"}` (string keys) |
| Events | None (use onclick string or HTMX) | `:on {:click handler}` | `:on-click handler` |
| Children | Lazy seqs OK (hiccup2 flattens) | Lazy seqs OK (replicant flattens) | Must use `into` to flatten |

## Shared Helpers (`ui.util`)

`src/ui/util.cljc` holds the tiny cross-target shims every component needs, so
they aren't re-defined in each file. Require it as `[ui.util :as util]`.

| Helper | Targets | Purpose |
|--------|---------|---------|
| `util/kw-name` | all | Coerce a keyword (or string) prop to its plain string name. Squint: identity (keywords are already strings). `:clj`/`:cljs`: `(name kw)`, with a defensive `str` fallback for non-keywords. Use instead of raw `name`. |
| `util/conj-classes` | `:cljs` only | Append a class onto a Replicant class **vector**. Splits a space-joined string (e.g. from another component's `*-classes` fn) into individual DOMTokenList tokens, splices in a collection, and no-ops on nil. Prevents Replicant's `InvalidCharacterError`. |

**When to use `conj-classes`:** only in the `:cljs` branch, and only when the
incoming `:class` prop may be a space-joined string. If `:class` is always a
single token, a plain `(conj cls class)` is fine. It's `:cljs`-only because
`:clj`/`:squint` build class **strings** directly and never touch class vectors.

**Adding a new shared helper:** put it in `ui.util` only if it's genuinely
cross-target boilerplate (papering over `:clj`/`:cljs`/`:squint` differences).
Keep target-specific helpers local to their component.

## How to Add a New Component

### 1. Create `src/ui/COMPONENT.cljc`

Follow the button pattern:

```clojure
(ns ui.card
  (:require [clojure.string :as str]
            [ui.util :as util]))

;; Pure function for class generation — shared across all targets
;; util/kw-name is the shared squint-safe keyword→string helper (see ui.util)
(defn card-class-list
  "Returns a vector of CSS class strings."
  [{:keys [variant]}]
  (let [v (or (some-> variant util/kw-name) "default")]
    ["card" (str "card--" v)]))

(defn card-classes
  "Returns a space-joined class string."
  [opts]
  (str/join " " (card-class-list opts)))

;; Component with per-target rendering
(defn card
  [{:keys [variant class attrs] :as _props} & children]
  #?(:squint
     (let [classes (cond-> (card-classes {:variant variant})
                     class (str " " class))
           base-attrs (merge {:class classes} attrs)]
       (into [:div base-attrs] children))

     :cljs
     ;; Replicant needs a vector of individual class tokens. If `class` may be
     ;; a space-joined string (e.g. from another component's *-classes fn), use
     ;; (util/conj-classes cls class) instead of (conj cls class) to split it.
     (let [cls (card-class-list {:variant variant})
           classes (cond-> cls
                     class (conj class))
           base-attrs (merge {:class classes} attrs)]
       (into [:div base-attrs] children))

     :clj
     (let [classes (cond-> (card-classes {:variant variant})
                     class (str " " class))
           base-attrs (merge {:class classes} attrs)]
       (into [:div base-attrs] children))))
```

Key rules:
- **`:cljs` branch**: `:class` must be a vector, `:style` must be a keyword-keyed map
- **`:squint` branch**: `:class` is a string, `:style` is a string-keyed map, events are flat (`:on-click`)
- **`:clj` branch**: `:class` and `:style` are both strings, no event handlers

### 2. Add CSS file `src/ui/COMPONENT.css`

Create a plain CSS file next to the `.cljc` file. The generator automatically reads all `.css` files from `src/ui/`:

```css
/* src/ui/card.css */
.card {
  padding: 1rem;
  border-radius: var(--radius-md);
  background: var(--bg-1);
}

.card-elevated {
  box-shadow: var(--shadow-1);
}
```

No changes needed in `gen.clj` — it collects all `src/ui/*.css` files automatically.

CSS conventions:
- Utility-style flat classes: `.component`, `.component-variant`, `.component-size`
- Use `var(--token-name)` for all colors, borders, shadows, radii
- Use `var(--size-N)` for spacing/padding/gap/line-height — no raw `rem` values
- Use `var(--font-*)` for font-size — no raw `rem` values
- Include hover/focus/disabled states
- Keep specificity flat — no nesting beyond `:hover:not(:disabled)`

### 3. Add unit tests in `test/ui/COMPONENT_test.clj`

Test the pure class-generation functions (they run in `:clj` via Babashka):

```clojure
(ns ui.card-test
  (:require [clojure.test :refer [deftest is testing]]
            [ui.card :as card]))

(deftest card-class-list-test
  (testing "default variant"
    (is (= ["card" "card-default"] (card/card-class-list {}))))
  (testing "explicit variant"
    (is (= ["card" "card-elevated"] (card/card-class-list {:variant :elevated})))))
```

Register new test namespaces in `bb.edn`:

```clojure
test
{:requires ([clojure.test :as t]
            [ui.button-test]
            [ui.card-test]      ;; <-- add
            [ui.theme-test])
 :task (let [{:keys [fail error]} (t/run-tests 'ui.button-test 'ui.card-test 'ui.theme-test)] ...)}
```

### 4. Add to dev test pages

Add the component to all three dev targets so it renders in the visual test page. Each target has its own rendering style — see existing button examples in `dev/*/src/dev/*.cljs`.

### 5. Add the metadata sidecar `src/ui/COMPONENT.edn` — CRITICAL

Every component carries an EDN sidecar next to its `.cljc`. It is the
single source for the agent docs (`docs/components/<id>.md`,
`docs/llms.txt`, `docs/llms-full.txt`) and, later, the demo site pages.
Squint bundles never see it (only bb tooling reads it). Shape:

```edn
{:id :card                      ; file name with - instead of _
 :title "Card"
 :summary "One sentence, what it is for."
 :category :data                ; :actions :inputs :disclosure :feedback :data :layout :media :text
 :group "Surfaces"              ; sidebar sub-group
 :keywords ["card" "panel"]
 :when-to-use ["..." "..."]
 :when-not-to-use ["Use X when ..."]   ; name the better component
 :usage "(card/card {} ...)"           ; one code sample (string)
 :examples [{:title "..." :code "..."}]
 :api [{:fn "card" :doc "..." :children "..."
        :props [{:name :class :type "string" :default "..." :doc "..."}]}]
 :keyboard [["Enter" "Activates"]]
 :accessibility ["..."] :motion ["..."] :responsive ["..."]
 :targets {:clj "..." :cljs "..." :squint "..."}   ; per-target differences
 :runtime ["ui.js.popover"]                        ; JS runtime modules it needs
 :notes-for-ai ["..."]
 :related [:dialog :popover]}
```

Rules (enforced by `ui.registry-test` and `bb gen-docs`): required keys are
`:id :title :summary :category :when-to-use :api`; every `:api` `:fn` must
be a public fn and every prop `:name` must be destructured by that fn;
`:related` ids must exist. Write copy in sentence case, no em dashes, and
name the better alternative in "when not to use". `ui.theme` and `ui.util`
are helpers and need no sidecar.

### 6. Run verification

```sh
bb build-theme   # Regenerate CSS with new component styles
bb lint-css      # Design-system rules (tokens, motion, weights, uppercase)
bb test          # All tests pass (includes sidecar validation)
bb gen-docs      # Refresh docs/components.md, docs/components/*.md, docs/llms*.txt
```

### 7. Never start dev servers from the agent — CRITICAL

**Do not run `bb dev`, `bb dev-hiccup`, `bb dev-replicant`, `bb dev-squint`, or any long-running server process from the agent.** The user manages dev servers via `bb dev` (tmux-dev session `ui-dev`). Starting servers from the agent blocks the session, spawns orphan processes, and can break existing tmux panes.

The agent may only:
- Run short commands: `bb test`, `bb build-theme`, `curl`, `wc -l`, `grep`
- Inspect tmux panes via `tmux capture-pane`
- Touch files to trigger recompilation: `touch src/ui/<module>.cljc`

If a dev server needs restarting, **tell the user** — don't do it yourself.

### 8. Check running dev servers before committing — CRITICAL

A tmux session `ui-dev` runs all three dev servers (`bb dev`). **Always run the check script before committing:**

```sh
bb check-dev
```

This checks all tmux panes for compile errors (shadow-cljs failures, Vite/Squint errors, Babashka exceptions), verifies the hiccup server responds with content, ensures all squint `.mjs` files have content (catches silent empty-file bugs), and confirms replicant JS is compiled.

Do **not** commit if `bb check-dev` exits non-zero. Fix errors first.

If a compiled squint file is empty (1 line = just the import), touch the source to trigger rewatch:
```sh
touch src/ui/<module>.cljc
```

## Consumer Tooling & Docs

`bb gen-docs` generates everything under `docs/` that agents read, from the
component sidecars (`src/ui/*.edn`, see § How to Add a New Component):

- `docs/llms.txt` — the entry point for assistants: install, rules, every
  component by category with a one-line summary and a link
- `docs/llms-full.txt` — the same with every component page inlined
- `docs/components/<id>.md` — one page per component: when to use, when not,
  usage, props, keyboard, accessibility, motion, responsive, targets, notes
  for AI
- `docs/components.md` — index with public API per component plus every icon

Regenerate whenever a component, sidecar or icon changes — consumers'
AGENTS.md files point to these.

- `bb scan-consumers [roots...]` — walks `~/Code` and `~/.config/dotfiles`
  (or the given roots) for `bb.edn`/`deps.edn` that depend on this
  framework: git deps under any coordinate name, vendored
  `deps/clj-ui-framework` checkouts, and transitive consumers via
  `:local/root` libs (e.g. bb-services through server-lib). Reports each
  project's pinned sha vs the current HEAD (`STALE` markers show who needs
  a bump after a release).
- `bb sync-consumer-agents [roots...]` — upserts a marker-delimited
  "UI Framework" section (`<!-- clj-ui-framework:begin/end -->`) into each
  consumer project's `AGENTS.md`, pointing agents at this repo's AGENTS.md
  and `docs/components.md`. Idempotent; run it after changing the section
  template in `scripts/tools/consumers.clj` or when new consumers appear.

The implementation lives in `scripts/tools/` (`tools.registry`,
`tools.consumers`) — local bb tasks only, not shipped to consumers
(`deps.edn` `:paths` stays `["src"]`).

## Theme System

### Token naming

Semantic + scale tokens in `src/theme/tokens.edn`:

- **Backgrounds**: `bg-0` (page: white in light, near-black in dark),
  `bg-1` (surface: cards, floating panels, fields: a breath off the page, so
  a card parts from it by its border, not its fill), `bg-2` (muted: hover
  fills, boxed groups). Surfaces, text and the two default borders are
  exact colors between the gray steps, not steps themselves.
- **Elevation** (colors; a `-line` is a border's color alone, not the
  shorthand): `frame` (the gutter a shell's sidebar and panel lie on;
  `frame-active` a card lifted off it such as the current nav item,
  `frame-line` its border, `frame-shadow` its shadow's color), `well` (a
  region sunk into the page that holds content, e.g. a calendar grid;
  `hatch` over `hatch-bg` marks what is out of range in it), `sunken` +
  `sunken-line` (a track or field sunk into the page: a segmented control),
  `raised` + `raised-hover` / `raised-line` / `raised-shadow` (a control
  standing on the page: round toolbar buttons, the chosen segment), `line`
  and `line-soft` (hairlines inside a region: grid lines, list rows, half
  hours). Light gives the lift by shadow, dark by a lighter fill and border.
- **Accent mark**: `accent-mark`, a small solid accent (the now line,
  today's number, a count badge): `accent-600` in light, `accent-500` in dark.
- **Foregrounds**: `fg-0` (primary text), `fg-1` (secondary), `fg-2` (muted)
- **Semantic**: `accent`, `danger`, `success`, `warning` + `fg-on-*` for
  contrast text. `accent-strong` (hover/pressed accent), `accent-subtle`
  (translucent accent tint behind selected rows, active nav, accent icons)
- **Accent fills**: `accent-fill` + `fg-on-accent-fill` for a filled
  surface under text (loud button, user chat bubble, today/selected/active
  pills), `accent-fill-strong` on hover (deeper, never paler). It is
  `accent-600` in both modes, so white text passes 4.5:1. `--accent` itself
  is `accent-400` in dark, light enough for links and icons but not for a
  fill under white text: never pair `background: var(--accent)` with text.
  A parametric theme's `:bubble` palette color sets the fill.
- **Controls**: `control-track`, `control-thumb` (switches, sliders)
- **Chart series**: `series-1..4`
- **Borders**: `border-subtle` (dividers inside a surface), `border-0`
  (default), `border-1/2` (inputs, emphasis) — full shorthand
  `1px solid var(--gray-N)`
- **Shadows**: `shadow-floating` for layers that float (menus, popovers,
  dialogs, toasts). Cards rest on a border with **no shadow**. `shadow-0..3`
  remain for the rare lifted control (segmented thumb, switch thumb).
- **Radii, concentric**: `radius-control` (inputs, menu items),
  `radius-panel` (menus, popovers, toasts, alerts, accordions), `radius-surface`
  (cards, dialogs, command palette), `radius-pill` (buttons, badges, chips, tracks).
  `radius-xs/sm/md/lg` stay for small details. A nested corner is the outer
  radius minus the padding between them so the curves stay parallel:
  `.boxed { border-radius: var(--radius-control); padding: var(--size-1); }`
  `.boxed > .item { border-radius: calc(var(--radius-control) - var(--size-1)); }`
- **Focus**: `focus-outline` — one shared keyboard ring from the base styles.
  Never draw rings on pointer focus; never hand-write `outline: 2px solid`.

### Static tokens (`:static` in tokens.edn)

Theme-independent, emitted into `:root` only. Override via `build-css {:static {...}}`.

- **Type**: `font-body`, `font-display` (h1/h2; defaults to the body face —
  swap in a self-hosted face with one token), `font-mono`, `weight-regular`
  400 / `weight-medium` 500 / `weight-semibold` 600 (**medium is the default
  emphasis**; semibold is the one heavier weight, for what a screen hangs on:
  a page title, the current item of a navigation, an event's title. Always
  `var(--weight-semibold)`, never a literal 600. The base styles set headings
  and `th` to medium, while `b`/`strong` keep the browser's bold so emphasis
  in user content still reads), `tracking-display`, `leading-display`,
  `leading-body`.
- **Motion**: `duration-fast` 160ms (hover, color, small state), `duration-standard`
  240ms (panels, menus), `duration-considered` 480ms (rare reveals);
  `ease-standard` (default), `ease-enter`, `ease-exit`, `ease-spring`.
  Every `transition` in component CSS uses these — no literal `150ms ease`.
  Animate transform, opacity and color; the base styles collapse all motion
  under `prefers-reduced-motion`.
- **Control heights**: the 8 + 20 + 8 ladder: `control-sm` 28px (compact
  toolbars), `control-md` 36px, `control-lg` 44px on desktop;
  `html.clj-ui-touch` (mobile.css) raises them to 36 / 44 / 48px, the phone
  tap minimum. **Every control pins `min-height` to one of these**
  (`.btn`, `.form-input`, `.form-select`, `.select-trigger`, `.number-field`,
  `.tag-input-area`), so a row of mixed controls lines up. A new control
  must do the same; never size a control by padding alone.
- **Buttons are pills**, at every size (`radius-pill`); an icon button is a
  circle. Fields keep `radius-control`.
- **Buttons are quiet by default**: `:primary` is neutral ink on the page
  color (`fg-0` on `bg-0`), `:secondary` a bordered surface, `:danger` and
  `:success` outlined with a colored label. `:loud true` swaps in the filled,
  saturated version (accent / red / green) for the one action on a screen
  that has to dominate. Fields (`.form-input`, select, number field, tag
  input) sit on `bg-1`, never `bg-0`, so they read as controls inside a
  card instead of holes; focus is the border turning accent, no glow.

### Accents (`:accents` in tokens.edn)

`<html data-accent="blue">` swaps the accent without rebuilding CSS. Orchid
purple (hue 306) is the default; `neutral`, `blue`, `teal`, `green`, `amber`, `orange`,
`red`, `pink` are generated. `{:scale :blue}` remaps `--accent-50..950` onto
another scale, plus `:fill 700` (or another step) when that scale's 600 is
too light under white text (teal, green, orange, amber); `{:tokens {..}
:dark {..}}` overrides semantic tokens
directly (`neutral` flips `fg-on-accent` with the theme). Spend the accent
with intent: active nav, selected row, progress, one emphasized data series.
Status colors (`danger`, `success`, `warning`) mean status, always with a label.

### Design rules (enforced by `bb lint-css`)

- No raw hex/rgb in component CSS (`/* lint-allow */` for the rare legit case)
- No literal transition durations or easings — motion tokens only
- No literal `font-weight` above 500 (`var(--weight-semibold)` where it is meant), no `text-transform: uppercase`, no eyebrow labels
- No hand-made focus outlines, no `filter: brightness` hovers
- Raw `rem` is reported as a warning (`bb lint-css --warn`)
- Copy is sentence case, buttons are verb + object, no em dashes in UI text
- Press feedback: `.btn:active` scales to 0.97 (icon buttons 0.94); reuse the
  pattern on other tappable controls instead of inventing new feedback

### Algorithmic scales

Defined in `:scales` in `tokens.edn`. Generated into `:root` only (not duplicated in dark theme blocks).

**Size scale** — linear: `--size-N = base × N`

```edn
:size {:base 0.25 :unit "rem" :steps 16}
```

Produces `--size-1: 0.25rem` through `--size-16: 4rem`. Use for all spacing, padding, gap, and line-height values.

**Font scale** — a hand-tuned ramp: `--font-{label} = base × multiplier`

```edn
:font {:base 1 :unit "rem"
       :steps [["xs" 0.75] ["sm" 0.8125] ["base" 0.875] ["md" 1]
               ["lg" 1.25] ["xl" 1.75] ["2xl" 2.25] ["3xl" 3]]}
```

Produces 12 / 13 / 14 / 16 / 20 / 28 / 36 / 48px at a 16px root: the five
styles of Fluid Functionalism (`skill load fluid-typography`). `xs` is the
caption (meta rows, descriptions), `sm` the body and every control label
(the `body` font size), `base` the subtitle (card titles, emphasized rows),
`md` the section title, `xl` the page title; `lg` and up are display sizes
for dialogs and marketing. The geometric form (`[power label]` steps plus
`:ratio`) is still accepted. The base styles set the ramp on headings
(`h1` xl, `h2` md, `h3` base, `h4` to `h6` sm, all with `margin: 0`,
`text-wrap: balance`; `p` gets `text-wrap: pretty`): an `h1` is a 28px page
title, not a hero, and apps must not restyle it. Use the scale for all
font-size values.

**Color scales** — OKLCH-based for perceptual uniformity, via `jon.color-tools`:

```edn
:color {:gray {:hue 285 :chroma 0.025
               :steps [[50 0.975 0.003] [100 0.955 0.005] ... [950 0.145 0.011]]}}
```

Each step is `[label lightness]` (uses default chroma), `[label lightness chroma]` (per-step override) or `[label lightness chroma hue-offset]`: the last turns that one step away from the scale's hue by so many degrees. The gray scale uses it: violet (hue 293) from 400 down, where the dark surfaces live, and its light steps 186.5° away, a trace of warmth. Overriding `:hue` still turns the whole scale. OKLCH ensures equal lightness steps = equal perceived brightness across hues. Produces `--gray-50: oklch(0.985 0.001 106.5)` through `--gray-950: oklch(0.186 0.010 293)`.

Available color scales: `gray`, `accent`, `danger`, `success`, `warning`. Each generates 11 stops (50, 100, 200–900, 950).

**To change the gray tone** (e.g. warm gray, cool blue-gray, purplish), change `hue`:
- `293` → near neutral with a trace of violet (current)
- `255` → blue-gray
- `60` → warm/sandy gray
- any hue with chroma `0` → pure neutral gray

**To change the accent color**, change `hue` in the accent scale:
- `306` → orchid purple (current)
- `255` → blue
- `165` → green
- `25` → red

Semantic tokens reference scale variables: `var(--gray-50)`, `var(--accent-500)`, etc. Dark theme overrides switch which stop is used (e.g. `bg-0` goes from `gray-50` → `gray-950`).

To adjust the entire scale, change `hue`, `saturation`, or `steps` — all values recompute on `bb build-theme`.

**Usage in component CSS:**

```css
.btn {
  padding: var(--size-2) var(--size-4);
  font-size: var(--font-sm);
  line-height: var(--size-5);
}
```

**Rule: never use raw `rem` values in component CSS** — always reference a scale variable.
**Rule: never use raw hex colors in component CSS** — always reference a token or scale variable.

### Adding tokens

Add to both `:tokens` (light) and `:themes > :dark` in `tokens.edn`. They must have the same keys — the `tokens-roundtrip-test` enforces this. Scale config (`:scales`), `:static` and `:accents` are theme-independent and live at the top level; accent overrides may only name existing semantic tokens (also tested).

### Dark mode

Each mode block also names its `color-scheme` (`light` / `dark`), so native
controls and scrollbars follow the theme and **component CSS writes a
per-mode pair as `light-dark(a, b)`** instead of a `[data-theme="dark"]`
twin rule plus its `prefers-color-scheme` copy. Reach for it when a rule
needs a value the tokens don't carry per mode (a mixing ratio, a
transparent in one mode); a color that is a token already has both modes.

The CSS layers are generated in this order:
1. `:root { ... }` — light defaults + static tokens + all scales (size, font, color)
2. `[data-theme="dark"] { ... }` — explicit dark override (semantic tokens only)
3. `@media (prefers-color-scheme: dark) { :root:not([data-theme="light"]) { ... } }` — auto dark
4. `[data-accent="…"]` variants (light, dark attr, dark media)
5. base styles (type, focus ring, reduced motion), then component CSS

Color scales are generated once in `:root` and never duplicated. Dark theme just reassigns which scale stop each semantic token points to.

Toggle with: `document.documentElement.dataset.theme = "dark" | "light"`

### Parametric themes (`ui.theme-model`, `ui.themes`)

A runtime theme a user picks or edits, applied as CSS custom properties on
`<html>` (clj + cljs; not squint):

- **`ui.theme-model`** — pure: theme parameters (gray/accent hue + chroma,
  the two page colors, status colors, size/type/radius scales, `:font-body`
  / `:font-mono` family lists) plus optional exact per-mode palettes under
  `:light` / `:dark` (`palette-keys`: text, surface, border, sidebar,
  accent, status, code highlighting). `(css-vars params)` → `{"--gray-500"
  "oklch(…)" …}`; set each on `document.documentElement.style`, remove the
  rest of `var-names`. The default parameters reproduce `tokens.edn`.
- **Per-mode hook.** Inline properties can't differ by mode, so per-mode
  colors go out as `--theme-<token>-<mode>` (`mode-vars`). The generated
  CSS reads them first for every token in `themable-tokens`
  (`ui.css.gen/themable`): `--accent: var(--theme-accent-light,
  var(--accent-500))`. Unset, the token falls back to its normal mapping.
- **`ui.themes`** — the built-in catalog, light + dark pairs (Tokyo
  Night, Catppuccin, Gruvbox, Nord, Rosé Pine, Nezumi).
  `(themes/params :gruvbox)` → full parameters, scales filled from the
  palette (`params-from-palette`). A new entry needs every palette key in
  both modes; `theme-model-test` checks that and the text contrast.
- A consumer with its own parameters passes them to `normalize-params` as
  `{:ranges … :color-keys …}` (Xi's `xi.web.theme` adds sidebar, syntax and
  diff tokens this way).

## Composing a Screen — the page layer

Apps must not hand-roll a page shell (a `.container` / `.app-shell` with
its own max-width, padding, font or heading sizes): that is where every
ugly first draft came from. The framework owns that layer:

| Need | Component |
|------|-----------|
| The one container, title row, titled sections, a submit row | `ui.page`: `page` (:width :narrow 640 / :reading 720 / :wide 1200 / :full), `page-header` (h1 + description + actions), `page-section` (h2 + description + content), `action-row` |
| Preferences: label + hint on the left, control on the right | `ui.settings`: `settings-group`, `settings-row` |
| Headline numbers (KPI row, record stats) | `ui.metric`: `metric` (label, value, unit, delta, trend, hint, :flush), `metric-row` |
| A number's course, a ranking, the shares of a whole (dashboard charts) | `ui.chart`: `chart` (title, description, `:actions` for the range picker; goes in a card) around `area-chart` (points with `:value` and an optional `:compare`, crosshair and value card without JS), `bar-list` (ranked rows with a rail, `:href` rows), `donut` (segments + legend), and `sparkline` in a metric's `:chart` |
| Records as rows (playlists, saved items, devices) | `ui.list-row`: `list-rows`, `list-row` (icon or thumb, title, description, meta, trailing controls, :href / :on-click / :active) |
| What a list shows: presets, sort / group / hide rules, columns, display options | `ui.filters`: `filters` + `filter-band` (labeled bands), `preset-bar` / `preset` (the changed preset carries Save and Revert), `rule-list` / `rule` (every rule a sentence with its verb in the kind's `:tone`, a `:menu` on the row; without words a plain row, which is how a table's columns are listed), `filter-toggle` (display options), `filter-disclosure` (the filter as one line that opens), `filter-footer` |
| Three to five exclusive modes (Auto / Light / Dark) | `ui.button-group` with `:variant :boxed`, one `:active` item |
| A view with nothing in it | `ui.empty-state` with `:fill true`, a `.empty-state-title` line and one action |

Rhythm comes from these components (24px between regions, 16px inside a
section, 32px between sections, 8px between buttons); children never add
margins. One h1 per page (the page-header title), one `:primary` button
per page, `:loud` only when that action must dominate. A filter view is
always `ui.filters`: never a hand-rolled panel of section headings,
switch rows and a footer of save buttons. New cross-target
components build their attribute map with `util/class-attrs` instead of
three reader-conditional branches (see `ui.page` for the pattern).

## Utility Classes

`src/ui/utilities.css` provides lightweight utility classes. Use these instead of inline styles or one-off CSS. All spacing/sizing values reference scale tokens.

| Category | Classes |
|----------|---------|
| **Layout** | `.flex`, `.flex-col`, `.flex-row`, `.flex-wrap`, `.items-center`, `.justify-center`, `.justify-between`, `.justify-end` |
| **Stacks** | `.hstack` (horizontal, centered, gap-4, wrapping), `.vstack` (vertical, gap-3) |
| **Spacing** | `.gap-{1,2,3,4}`, `.mt-{2,4,6}`, `.mb-{2,4,6}`, `.p-4` |
| **Flex** | `.flex-1` (flex: 1 + min-width: 0), `.shrink-0` |
| **Typography** | `.text-xs`, `.text-sm`, `.font-semibold`, `.font-mono`, `.uppercase`, `.tracking-wide` |
| **Alignment** | `.align-left`, `.align-center`, `.align-right`, `.text-right` |
| **Color** | `.text-muted` (fg-1), `.text-faint` (fg-2) |
| **Sizing** | `.w-full` |
| **A11y** | `.sr-only` (visually hidden, screen-reader accessible) |
| **Hover reveal** | `.hover-reveal` (container) + `.hover-reveal-item` (controls) — hidden until hover, but only on hover-capable devices; always visible on touch |
| **Hit area** | `.hit-area` + `.hit-area-{2,3,4,6}` (expand clickable area via `::before` pseudo-element) |
| **Full bleed** | `.full-bleed` (escape body padding), `.full-bleed-padded` (escape + re-apply padding inside), `.full-bleed-flush` (escape + strip border/radius) — requires `--body-padding-inline` on ancestor |

### Hit area expand

`.hit-area` uses a `::before` pseudo-element to expand the clickable/tappable area beyond visual bounds. Combine with a size class or set custom properties:

```html
<!-- Uniform expansion -->
<button class="hit-area hit-area-4">×</button>

<!-- Per-side via custom properties -->
<button class="hit-area" style="--hit-area-t: 8px; --hit-area-l: 12px">×</button>

<!-- Custom uniform via --hit-area -->
<button class="hit-area" style="--hit-area: 20px">×</button>
```

Custom properties: `--hit-area` (all sides), `--hit-area-t`, `--hit-area-r`, `--hit-area-b`, `--hit-area-l` (per-side overrides).

## Mobile & Touch Friendliness — CRITICAL

### The iOS first-tap-as-hover bug

Any bare `:hover` rule that **reveals or hides content** (opacity, visibility,
display, generated content, size changes) makes iOS Safari treat the first tap
as a hover: the reveal happens, but that tap's click is suppressed — the user
must tap **twice** to activate the element. This is the single most common
mobile bug in consumer apps (e.g. a photo tile whose checkbox appears on
`.tile:hover` needed a double-tap to open the lightbox).

Style-only hovers (background, color, filter, underline) do **not** trigger
this and need no guard.

### The build gates `:hover` for you — automatically

You do **not** need to hand-wrap `:hover` in `@media (hover: hover)` anymore.
`ui.css.gen/wrap-hover-media` runs at build time and rewrites **every** rule
whose selector contains `:hover` into a `@media (hover: hover)` block — for the
generated framework theme (`generate-css`) *and* for every consumer's
`style.css` (server-lib's `frontend.clj` routes inlined/emitted CSS through it
before esbuild minify). It's idempotent (skips rules already inside a
`@media (hover: …)`) and splits grouped selectors so non-hover parts
(`:focus-visible`, state classes) stay ungated. **Author plain `:hover`;** the
build makes it touch-safe.

What the build still can't do for you:

- **Design the touch/default state.** The build moves your `:hover` rule into
  the media query verbatim — it does not invent an always-visible fallback.
  For a *reveal*, the ungated default must already be the visible state (hide
  only inside `:hover`, which the build then gates away on touch).
- **Keyboard access.** Pair `:hover` with `:focus-within` / `:focus-visible`
  yourself — the build gates `:hover` behind `hover: hover`, and keyboard
  users on touch devices would otherwise lose the reveal.

The manual pattern below still documents the *end result* the build produces,
and is what you'd write if authoring CSS outside the build pipeline.

### Rule: gate every hover-reveal behind `@media (hover: hover)`

```css
/* WRONG — iOS needs a double-tap to click .card */
.card .card-actions { opacity: 0; }
.card:hover .card-actions { opacity: 1; }

/* CORRECT — touch devices never get the hover trap; controls stay visible */
@media (hover: hover) {
  .card .card-actions { opacity: 0; }
  .card:hover .card-actions,
  .card:focus-within .card-actions { opacity: 1; }
}
```

On touch devices the ungated default applies — design it so that's the
**always-visible** state (hide only inside the media query, never outside it).
Add `:focus-within` so keyboard users can reach the controls too.

### Prefer the `.hover-reveal` utility

For the common "controls appear when the container is hovered" pattern, use
the built-in utility instead of writing custom CSS:

```html
<div class="tile hover-reveal">
  <img src="...">
  <button class="tile-check hover-reveal-item">✓</button>
</div>
```

- `.hover-reveal` — the hoverable container
- `.hover-reveal-item` — each control to hide until hover/focus-within
- On touch devices (`hover: none`) the items are simply always visible

### Baseline mobile optimizations — automatic

The framework ships mobile hardening on two layers; apps must **not**
duplicate these per-app:

**CSS (`ui/mobile.css`, part of the generated theme):**

- `text-size-adjust: 100%` — no text inflation on orientation change
- `-webkit-tap-highlight-color: transparent` — no gray tap flash
- `touch-action: manipulation` on interactive elements (`a`, `button`,
  inputs, `label`, `summary`, `[role=button]`) — kills double-tap-to-zoom
  and the 300ms click delay while keeping scrolling intact

**JS runtime (`ui.js.touch`, touch devices only):**

- Rewrites (or creates) the viewport meta to
  `width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no`
  — disables the zoom gesture on Android and iOS zoom-on-input-focus
- Deliberately does **not** add `viewport-fit=cover`: in an iOS standalone
  PWA it draws the page under the status bar, where iOS 26+ lays a
  progressive blur/fade over the top edge (washes out tabs/headers). Keep
  it out of app HTML too, and don't set
  `apple-mobile-web-app-status-bar-style: black-translucent` (same blur).
- Blocks the iOS Safari pinch gesture (`gesturestart` preventDefault),
  which ignores `user-scalable=no`
- Desktop is untouched (trackpad pinch zoom keeps working)

Apps keep a plain `<meta name="viewport" content="width=device-width, initial-scale=1.0">`
in their HTML — the runtime upgrades it on touch devices. Don't hand-write
`user-scalable=no` metas or `gesturestart` handlers in apps.

### Checklist for new components

1. **No bare hover-reveals** — the build auto-gates `:hover` behind
   `@media (hover: hover)`, so don't hand-wrap. Do make sure the *default*
   (ungated) state is always-visible for reveals, since that's what touch gets.
2. **Decide the touch state** — always-visible (default outside the media
   query) or an explicit `.clj-ui-touch` override (see next section).
3. **Tap targets** — use `.hit-area` / `--hit-area-*` so controls hit ≥44px.
4. **Keyboard** — pair `:hover` with `:focus-within`/`:focus-visible`.

Framework components already following this: tooltip (`ui/tooltip.css`,
`ui/form.css` error tooltips) and the player-bar scrubber
(`ui/player_bar.css`).

## Touch Alternatives (`.clj-ui-touch`)

The class `.clj-ui-touch` on `<html>` activates touch-friendly alternatives throughout the UI.

### How it's applied — automatic via the JS runtime

The `ui.js.touch` runtime module detects touch devices and applies/removes the
class on `<html>` automatically. Detection uses `matchMedia("(hover: none)")`
— the primary input can't hover — mirroring the `@media (hover: hover)` gating
in component CSS, and stays in sync when the media query changes (e.g.
attaching a mouse to a tablet). `window.__uiTouch()` re-syncs on demand.

Apps get it for free depending on target:

- **Hiccup/server-rendered apps** — nothing to do; it's bundled in
  `ui-runtime.js` (`css/build-js`).
- **Squint/Replicant SPAs** — add a side-effect require, same as the other
  runtime modules:

  ```clojure
  (:require [ui.js.touch])
  ```

Do **not** write per-app detection snippets (`'ontouchstart' in window`
etc.) — use the runtime module so detection stays consistent.

### What changes

| Component | Desktop (default) | Touch (`.clj-ui-touch`) |
|-----------|-------------------|-------------------------|
| Player bar scrubber | Shown on hover | Always visible |

### Adding touch alternatives in CSS

Use `.clj-ui-touch` as an ancestor selector to override hover-dependent interactions:

```css
/* Default: hidden, shown on hover — gated so touch never gets the
   first-tap-as-hover trap (see "Mobile & Touch Friendliness") */
@media (hover: hover) {
  .my-handle { opacity: 0; }
  .my-container:hover .my-handle { opacity: 1; }
}

/* Touch: always visible */
.clj-ui-touch .my-handle { opacity: 1; }
```

**Convention:** touch rules go directly after the hover rule they override, with a `/* Touch: ... */` comment. The hover rules themselves must live inside `@media (hover: hover)`.

## Long-Press → Context Menu (`ui.js.gestures`) — automatic

iOS Safari never fires `contextmenu` from a long-press (Android does), so
right-click menus would be unreachable on iPhone. The `ui.js.gestures`
runtime module (bundled in ui-runtime.js) fixes this globally: a
document-level long-press recognizer (Pointer Events, touch pointers only)
dispatches a **synthetic `contextmenu` MouseEvent** on the pressed element
after 500ms. Every existing contextmenu wiring — `context-menu-trigger`
wrappers, app-level `:on-context-menu` handlers, hiccup inline handlers —
works on touch with zero changes.

**Opt-in surface** (which elements respond to long-press):

- `.context-menu-trigger` — everything wrapped in
  `ui.context-menu/context-menu-trigger` gets it automatically
- `[data-long-press]` — add this attribute to any element with a custom
  `contextmenu` handler (e.g. an imperative `window.__uiContextMenu` call)

```clojure
;; custom handler + touch long-press support:
[:div {:data-long-press "true"
       :on-context-menu (fn [e] (open-my-menu! e))}
 ...]
```

**Built-in behaviors** — do NOT reimplement these per-app:

- movement beyond 10px or release before 500ms cancels the press
- a native contextmenu during the press (Android long-press) cancels the
  synthetic one — no double-open
- the click following a fired long-press is suppressed, so the press
  doesn't also activate the element underneath
- the pressed element gets `.clj-ui-pressing` while the press is pending —
  CSS scales it down slightly (`scale(0.97)`, iOS-style press feedback);
  the scale is held while the context menu is open and animates back when
  the menu dismisses (the runtime menu fires a `clj-ui-menu-dismiss`
  document event; next-pointerdown is the fallback for custom handlers)
- `.clj-ui-touch` CSS disables the iOS press callout / text selection on
  the opt-in surface (ui/context_menu.css)
- while a runtime menu is open, `<html>` carries `.clj-ui-menu-open`: text
  selection is off for the whole page, and any further `contextmenu`
  (right-click, Shift+F10, long-press) is swallowed and only closes the
  menu — no second menu, no browser menu (ui/js/context_menu)

**Rule: never hand-roll long-press recognizers in apps** (touchstart
timers, click-suppression atoms, etc.) — add `data-long-press` (or use the
trigger wrapper) and handle `contextmenu`.

Imperative API: `window.__uiLongPress(el, x, y)` dispatches the same
synthetic contextmenu (rarely needed).

Squint/Replicant SPAs that don't load ui-runtime.js get it with a
side-effect require, like the other runtime modules:

```clojure
(:require [ui.js.gestures])
```

## Lightbox (`ui.lightbox` + `ui.js.lightbox`) — runtime-owned behaviour

`ui.lightbox/lightbox` renders a viewer (`.ui-lightbox[data-lightbox]`) for
one image (`:src`) or a gallery (`:items`); the `ui.js.lightbox` runtime
(in ui-runtime.js) owns everything that moves. **Don't hand-roll zoom,
swipe, keys or a close animation in apps.** Squint/Replicant SPAs without
ui-runtime.js add `(:require [ui.js.lightbox])`.

Two ways to drive it:

- **Host-controlled** (Replicant / Squint): render it while open with
  `:index`; `:on-change` gets the new index after a swipe / key / button;
  `:on-close` fires *after* the close animation, and is where the host
  unmounts it. The runtime reports through non-bubbling `change` / `close`
  events on the root (`onchange` / `onclose` are GlobalEventHandlers, so
  Eucalypt's `:on-close` and Replicant's `:on {:close}` both bind them).
- **Managed** (any target, the only way on `:clj`): render it with `:id`
  and `:open false`; `image-thumbnail {:lightbox id :index i}` opens it.

What the runtime does:

- **open / close:** notices a viewer mounting or unhiding through the CSS
  `ui-lightbox-mount` animation (no document-wide MutationObserver). The
  thumbnail (`[data-lightbox-key]`, matching the slide's `data-key` =
  item `:key`, else `:thumb`, else `:src`) **morphs** into the slide with
  FLIP + WAAPI (clip-path un-crops an `object-fit: cover` tile and keeps
  its radius) and back on close, from the current zoom / pull pose; it
  fades when the thumbnail is gone or off screen. The thumbnail is hidden
  (`[data-lightbox-source]`) while it is "in" the viewer. No View
  Transitions on purpose: ramka's list of per-browser VT workarounds
  (Android URL-bar aborts, WebKit named groups, Firefox full-bleed capture,
  iOS swallowed frames) is not worth it for this.
- **gallery:** native scroll-snap slides (`scroll-snap-stop: always`). A
  swipe in flight locks key / button navigation (a programmatic scroll
  can't cancel a compositor fling); settle on `scrollend` with a quiet-gap
  fallback (Safari < 17.4 has no `scrollend`, Firefox drops it after a
  snap, iOS after a rubber band). Keys and buttons jump instantly and slide
  the new photo in, so key repeat never waits for a smooth scroll.
- **images:** the markup never has a `src` (so a VDOM re-render can't reset
  it): the runtime shows `:thumb` first, sized to the fit box, then swaps
  in the full image once `decode()`d; only the shown slide ±1 load. The img
  box is always the fit box in px (from `:width`/`:height`, the loaded
  image or the thumbnail), never upscaled past a known natural size.
- **zoom:** pinch (focal, rubber band past the bounds, a two-finger slide
  only pans until the fingers really pinch), one-finger / mouse pan with
  momentum, double-tap toggle, ctrl+wheel and trackpad pinch to the cursor
  (Chrome/Firefox send pinch as ctrl+wheel *without* a Control keydown:
  elastic; a real Ctrl+wheel hard-clamps), Safari desktop trackpad pinch
  via `GestureEvent` (never on touch screens: iOS fires it for a second
  finger mid-scroll), a plain wheel pans when zoomed (`:scroll-to-zoom`
  makes it zoom), `+ - 0` keys and buttons. Bounds are measured against
  the slide, not the window; max zoom = the image's own resolution (2×–8×).
- **video:** a `:type :video` item renders `ui.video-player` (`:fit :fill`)
  in a box sized to the video's aspect (`:width`/`:height`, else its
  metadata, else 16:9). The player gets its source (`data-src`, from
  `data-lightbox-src`) only when its slide is shown; leaving the slide
  pauses it; `:autoplay` / `:muted` / `:loop` apply on show. `:player`
  passes video-player props through. Presses on the player never start a
  lightbox gesture, and with focus inside it, arrows / Home / End / zoom
  keys are the player's; Escape closes an open player menu first.
- **pull to dismiss:** vertical drag (touch, pen, mouse) or a vertical
  trackpad flick at 1× (a notched mouse wheel never dismisses: a few
  notches would pass the threshold); `--lightbox-pull-progress` (0 → 1) on
  the root drives the backdrop; past 22% of the height or a flick closes.
- **keys:** Escape, ←/→ (pan when zoomed), ↑/↓ (pan), Home/End, `+ = - _ 0`.
  Unmodified only: ctrl/cmd + plus stays the browser's page zoom.
- **page:** `html[data-lightbox-open]` locks the page scroll (the scrollbar
  width is kept as padding); on touch screens it also sets `user-select:
  none` (iOS selects the page behind during a zoomed tap and pan). Wheel
  and gesture listeners only exist while something is open, passive on
  WebKit: a non-passive wheel listener above a scroller drops Safari's
  momentum scrolling.
- **hosts that re-create nodes:** a viewer removed while open and mounted
  again within 250ms (Eucalypt resets a whole tree when it can't patch) is
  taken over in the same tick: no second morph, no second history entry.
- **legacy overlays:** hand-built `.lightbox-overlay` + `.lightbox-image`
  markup (apps not yet on `ui.lightbox`) keeps the old zoom (bare wheel
  zooms, CSS-transition snap-back, reset on image load) and gets the page
  lock.
- the click that ends a drag is swallowed (for 400ms: a touch drag ending
  in `pointercancel` has no click, so a stale flag must not eat the next
  one); a backdrop click closes only when the press started on it too.

## Video Player (`ui.js.video-player`) — runtime-owned state

`ui.video-player/video-player` renders the markup once; the
`ui.js.video-player` runtime (in ui-runtime.js) finds every
`[data-video-player]` (MutationObserver) and owns playback: hls.js when the
page loaded it (`window.Hls`, `ui.video-player/hls-script-url`) and the
source is a .m3u8, scrubbing, volume (persisted in localStorage), captions
drawn from the video's text tracks, idle hiding, fullscreen, the up-next
countdown and the popovers.

- **State lives in attributes the render never changes** (`data-paused`,
  `data-idle`, `data-muted`, `data-fullscreen`, … on the root; aria-checked
  of built-in options; CSS variables), so a Replicant/Squint re-render
  doesn't fight the runtime (vdom diffs only patch what the render
  changed). Don't re-render on timeupdate.
- **A mouse click on the picture plays or pauses; a tap toggles the
  controls** (hidden → shown, shown → hidden); `:click-to-pause?`
  (`data-click-pause`) makes a tap pause too. The pointer type and
  whether the controls were hidden are read in a capture-phase
  pointerdown, since the idle listener's own pointerdown shows them
  before the click. On touch screens (`hover: none`) the centre
  pause/skip buttons show with the controls while playing, so pausing
  stays one tap away.
- **With `:back` the whole top chip is the link** (arrow and title), not
  only the arrow.
- **Changing `:src`** (the root's `data-src`) loads the new source;
  removing the root destroys its hls.js instance.
- **Controls are data**: built-ins `:subtitles :quality :speed :autonext
  :pip :fullscreen`, custom `:buttons` (menus with their own panel,
  `:type :toggle`, `:type :action`). A custom button with a built-in id
  replaces the built-in.
- **Reporting**: a non-bubbling `change` CustomEvent on the root, detail
  `{kind id value on}`. The component wires it to `:on-select :on-toggle
  :on-action :on-next` (eucalypt sets `:on-*` as element properties, so
  only standard event names like `change` work there). Hiccup pages listen
  themselves. Custom option values travel as strings; the component maps
  them back to the original value.
- `window.__uiVideoPlayer(root)` → `{video play pause seek toast load
  segments levels}` for host scripts (progress saving, resume).
- **Quality under native HLS** (Safari on iOS): the page can't read or set
  the level, so the built-in Quality menu hides. A host that can serve a
  single level calls `levels(heights, current)` (-1 = Auto); a pick emits
  `change` `{kind select id quality value <height>}` and the host reloads
  at that level (`data-src`, `data-start-at`, `load`). media-server's
  YouTube watch page is the user.
- Squint/Replicant SPAs without ui-runtime.js add
  `(:require [ui.js.video-player])` and load hls.js themselves.

## Icons (`ui.icon`)

Inline SVG icons using Lucide-compatible 24×24 paths. All icons are defined in `src/ui/icon.cljc`.

### Usage

```clojure
(icon/icon {:icon-name :play :size :sm})
(icon/icon {:icon-name :play :size :lg :filled true})
(icon/icon {:icon-name :home :class "extra" :attrs {:id "nav-icon"}})
```

### Props

| Prop | Type | Default | Description |
|------|------|---------|-------------|
| `:icon-name` | keyword | required | Icon name (e.g. `:home`, `:play`, `:search`) |
| `:size` | keyword | `:md` | `:sm` (16px), `:md` (20px), `:lg` (24px), `:xl` (32px) |
| `:filled` | boolean | `false` | Render filled variant (solid shapes instead of strokes) |
| `:class` | string | `nil` | Additional CSS classes |
| `:attrs` | map | `nil` | Extra HTML/SVG attributes merged onto the `<svg>` element |

### Outline vs Filled

By default icons render as **stroked outlines** (`fill: none`, `stroke: currentColor`). Pass `:filled true` to get **solid fills** (`fill: currentColor`, `stroke: none`).

Filled variants live in `filled-icon-paths`. When a filled variant isn't defined for an icon, it falls back to the outline paths with filled SVG attrs.

Icons with dedicated filled path data: `:play`, `:pause`, `:skip-back`, `:skip-forward`, `:repeat`, `:volume-2`.

**Special cases:**
- **`:music`** — filled by default (note-head circles have `fill: currentColor` baked into path attrs), no need for `:filled true`
- **`:shuffle`** — no filled variant (inherently stroke-based)
- **`:volume-2`** filled — speaker body fills, wave arcs keep their stroke via per-element attr overrides
- **`:repeat`** filled — arrow chevrons close into solid triangles, arc paths keep their stroke

### Adding a new icon

1. Add an entry to `icon-paths` with a keyword name and a vector of hiccup SVG child elements (`:path`, `:rect`, `:circle`, etc.)
2. If it needs a filled variant with different paths, add a matching entry to `filled-icon-paths`
3. For elements that must keep their stroke in filled mode, add per-element attrs: `{:fill "none" :stroke "currentColor" :stroke-width "2"}`

## JS Runtime (`src/ui/js/`) — Shared Browser Logic

The hiccup target renders static HTML on the server — there is no ClojureScript runtime in the browser. Any component that needs **client-side interactivity in hiccup** (positioning, dismiss-on-click, keyboard navigation, etc.) must use a shared JS runtime.

**Always put shared browser logic in `src/ui/js/`.** Do not write inline `onclick` strings for anything beyond trivial one-liners. Do not duplicate DOM-manipulation code across targets.

### Architecture

```
src/ui/js/
  squint.edn              # Squint compiler config
  context_menu.cljs       # Context menu runtime (squint source)
  .compiled/              # Squint output (gitignored)
dist/
  ui-runtime.js           # Bundled IIFE (~12kb), loaded via <script>
```

- **Source**: squint `.cljs` files in `src/ui/js/` — write ClojureScript, compiled to JS
- **Build**: `bb build-js-runtime` compiles via squint → esbuild → `dist/ui-runtime.js`
- **Consumed by all targets**: loaded as a `<script>` tag before app code
- **Bridge**: functions are attached to `window` (e.g. `window.__uiContextMenu`)

### How it works across targets

The `.cljc` component file uses reader conditionals for the **trigger** (how items get to the runtime), but all three targets call the **same JS runtime** for DOM creation:

| Target | Trigger mechanism | Runtime call |
|--------|-------------------|--------------|
| `:clj` (Hiccup) | JSON in `data-*` attribute + inline `oncontextmenu` | `window.__uiFn(event)` reads data attr |
| `:squint` | Event handler passes JS objects directly | `window.__uiFn(event, items)` |
| `:cljs` (Replicant) | Event handler passes `(clj->js items)` | `window.__uiFn(event, items)` |

### When to use `src/ui/js/`

**Use it when a component needs browser-side behavior that hiccup can't do with pure HTML/CSS:**
- Floating/positioned UI (menus, tooltips, popovers, dropdowns)
- Click-outside dismiss, Escape handling
- Keyboard navigation within a widget
- Drag and drop, resize handles
- Any DOM measurement (getBoundingClientRect, viewport clamping)

**Don't use it for:**
- Pure CSS interactions (hover states, transitions, `:focus-visible`)
- Things that only squint/replicant need (they have full ClojureScript)
- Simple toggles that can use `<details>`/`<dialog>` or HTMX

### Adding a new JS runtime module

1. Create `src/ui/js/my_feature.cljs` — write squint-compatible ClojureScript
2. Attach the public API to `window`: `(aset js/window "__uiMyFeature" my-fn)`
3. Import it in `src/ui/js/context_menu.cljs` or create a new entry point
4. If adding a new entry point, update the esbuild command in `bb.edn` (`build-js-runtime` task)
5. Run `bb build-js-runtime` to rebuild `dist/ui-runtime.js`
6. Create the `.cljc` component that calls the runtime via reader conditionals
7. The `bb sync-dev-assets` task copies `dist/ui-runtime.js` to dev targets automatically

### Naming convention

Runtime functions on `window` use the `__ui` prefix: `__uiContextMenu`, `__uiTooltip`, etc.

## Squint Pitfalls

1. **`name` is not available** — use `ui.util/kw-name` (the shared squint-safe helper) instead of `name`. Don't re-define local stubs.
2. **Keywords are strings** — `:primary` becomes `"primary"` at runtime
3. **Maps are JS objects** — style maps must use string keys: `{"display" "flex"}`, not `{:display "flex"}`
4. **No lazy seq flattening in Eucalypt** — use `into` with `mapcat`/`map` to build hiccup vectors eagerly
5. **Eucalypt render arg order** — `(eu/render hiccup container)`, hiccup first
6. **Eucalypt import** — `(:require ["eucalypt" :as eu])`, quoted string for npm package
7. **Blank page from squint watcher race condition** — The squint watcher can produce truncated/empty `.mjs` files when it detects a file change mid-save. Vite picks up the broken module and the page goes blank with no terminal errors (the crash is browser-side only). This commonly happens during rapid edits or when multiple files change at once.

   **How to detect:** Page is blank, no compile errors in the tmux pane. Verify with:
   ```sh
   wc -l dev/squint/.compiled/ui/<module>.mjs  # Should be >1 line
   ```

   **How to recover:**
   ```sh
   # Option A: touch the source file to trigger recompile
   touch src/ui/<module>.cljc
   # Then hard-refresh the browser (Ctrl+Shift+R)

   # Option B: restart the squint tmux pane
   # Kill existing processes and recreate:
   tmux split-window -v -t ui-dev \
     "bash -c 'cd dev/squint && npx squint watch & cd dev/squint && npx vite --port 4002'"
   tmux select-layout -t ui-dev tiled
   # Then hard-refresh the browser
   ```

   **After recovering**, always verify the compiled output is complete before committing.
8. **Eucalypt shorthand class wiping** — When using hiccup shorthand classes (e.g., `[:button.foo.bar {:class (when active "active")}]`), Eucalypt **replaces ALL classes** when the `:class` value transitions reactively (e.g., from `"active"` to `nil`). The shorthand classes (`foo bar`) get wiped to an empty string, leaving the element unstyled.

   **Wrong — classes disappear when `active` becomes falsy:**
   ```clojure
   [:button.player-bar-icon-btn.player-bar-hide-sm {:class (when repeat "active")}]
   ```

   **Right — always build the full class string explicitly:**
   ```clojure
   [:button {:class (str "player-bar-icon-btn player-bar-hide-sm" (when repeat " active"))}]
   ```

   This applies to any element with shorthand classes and a dynamic `:class` attribute. The same issue occurs with `[:div.dl-bar {:class status}]` — use `[:div {:class (str "dl-bar" (when status (str " " status)))}]` instead.
9. **Never pass `false` to a boolean HTML attribute** (`disabled`, `readonly`, `required`, `hidden`, …) — use `(when cond true)` or omit the key. Eucalypt's attribute setter only *removes* an attribute when the value is `nil`; **any** other value, including `false`, calls `setAttributeNS(null, k, v)`, which *sets* the attribute. For boolean HTML attributes presence alone activates them, so `:disabled false` renders `disabled="false"` → still disabled.

   **Wrong — button is permanently disabled (the `or` yields `false`, not `nil`):**
   ```clojure
   [:button {:disabled (or (not ok?) submitting?)} "Save"]
   ```

   **Right — attribute is present only when truthy, absent (nil) otherwise:**
   ```clojure
   [:button {:disabled (when (or (not ok?) submitting?) true)} "Save"]
   ```

   The `ui.button` component already does this via `(cond-> attrs disabled (assoc :disabled true))` — the pitfall only bites raw `[:button]`/`[:input]` hiccup. **Exception:** `checked` and `selected` are special-cased by Eucalypt (set as a DOM *property*, `element[k] = v`), so `false` correctly unchecks/deselects them — no `when` needed there.

## Replicant Pitfalls

1. **`:class` must be a vector of strings** — not a space-joined string. Replicant asserts on this.
2. **`:style` must be a map with keyword keys** — `{:color "red"}`, not `"color: red;"`. Replicant asserts no string styles.
3. **Events use nested `:on` map** — `{:on {:click handler}}`, not `:on-click`
4. **`set-dispatch!` required** — call `(d/set-dispatch! (fn [_ _]))` before first render, even if no-op
5. **Lazy seqs are fine** — Replicant flattens `for`/`map` results as children

## Hiccup (Backend) Pitfalls

1. **`:style` is a plain string** — `"color: red; display: flex;"`
2. **`:class` is a plain string** — `"btn btn--primary"`
3. **No event handlers** — use inline JS via `:onclick` strings or HTMX attributes
4. **Uses hiccup2** — wrap in `(h/html ...)` and call `str` on the result

## Babashka (bb.edn) Notes

- Task names are **unquoted symbols**, not keywords: `build-theme` not `:build-theme`
- Use `:requires` in task config, not inline `(require ...)` in the task body
- `:depends` references other task symbols
