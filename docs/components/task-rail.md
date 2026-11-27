# Task rail

> Background work as markers on one rail, a running task breathing, its sub-tasks on one flat branch, so a deep tree of agents or jobs stays one line per task in a narrow sidebar.

- Type: Component (data, Status)
- Namespace: `ui.task-rail`
- Source: `src/ui/task_rail.cljc`
- Public fns: `status-label`, `flat-branch`, `task-row-class-list`, `task-row-classes`, `task-rail`, `task-head`, `task-row`, `task-action`, `task-branch`
- Keywords: task, tasks, agent, agents, sub-agent, subagent, jobs, background, tree, nested, rail, status, running, sidebar

## When to use

- The agents or jobs a session started, listed under it in a sidebar, some of which started their own.
- Background work whose state matters more than its details: running, waiting for an answer, failed, finished and not seen yet.
- A tree of tasks in a narrow column, where indenting every level would eat the titles.

## When not to use

- Use list-row for records that do not run, have no state and open a detail view.
- Use processing-bar for a few uploads or exports in progress with thumbnails and a spinner.
- Use comment for a discussion: bodies of text with authors and replies.
- Use file-browser for a tree whose exact shape is the point (folders inside folders).

## Usage

```clojure
(require '[ui.task-rail :as task-rail])

(task-rail/task-rail {}
  (task-rail/task-head {:icon :map-pin :title "Interpreter PR #8"})
  (task-rail/task-row {:status :done :prefix "Review" :title "finding the work" :meta "18m" :href "#w1"})
  (task-rail/task-row {:status :running :prefix "Ask" :title "do it" :meta "6m" :href "#ask"})
  (task-rail/task-branch {}
    (task-rail/task-row {:status :running :title "rename-flow video" :caption "fable" :meta "4m" :active true})
    (task-rail/task-row {:status :done :title "voice-over script" :caption "from rename-flow video · sonnet" :meta "2m"}))
  (task-rail/task-row {:status :ask :prefix "Ask" :title "its not running"}))
```

## Examples

### From a tree: flat-branch puts every descendant on one branch

```clojure
(let [ask {:title "do it" :status :running
           :children [{:title "rename-flow video" :model "fable" :status :running
                       :children [{:title "render the frames" :model "haiku" :status :running}]}]}]
  (task-rail/task-rail {}
    (task-rail/task-row {:status (:status ask) :prefix "Ask" :title (:title ask)})
    (apply task-rail/task-branch {}
           (for [{:keys [title model status from]} (task-rail/flat-branch ask)]
             (task-rail/task-row {:status status :title title
                                  :caption (if from (str "from " from " · " model) model)})))))
```

### A stop button that takes the meta's place on hover

```clojure
(task-rail/task-row {:status :running :title "render the frames" :meta "1m" :on-click open!}
  (task-rail/task-action {:icon :circle-x :label "Stop task" :on-click stop!}))
```

### Hang the rail under the icons above it

```clojure
;; the session card's icon is centered 21px from the sidebar's padding edge
(task-rail/task-rail {:attrs {:style {:--task-rail-inset "21px"}}} ...)
```

## API reference

### `task-rail`

The rail: one line with a marker per row. Set --task-rail-inset (default --size-5) to move the line under icons above it, --task-surface when it sits on another surface than --bg-0.

Children: task-head, task-row and task-branch elements.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `:class` | `string` | – |  |
| `:attrs` | `map` | – |  |

### `task-head`

A quiet heading on the rail with an icon in place of a marker: what the tasks below work for.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `:icon` | `keyword` | `:map-pin` | Icon on the rail. |
| `:title` | `string \| hiccup` | – | One line, truncated. |
| `:href` | `string` | – | The heading opens this link. |
| `:on-click` | `fn` | – | The heading is a button (:cljs and :squint). |
| `:class` | `string` | – |  |
| `:attrs` | `map` | – |  |

### `task-row`

One task on one line: marker, muted prefix and title, a grey caption, the meta. With :href or :on-click the whole row opens it (a stretched link or button).

Children: Trailing controls (a stop or dismiss icon button). With a pointer they replace the meta while the row is hovered or focused; on touch both show.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `:status` | `keyword` | `:done` | :running (a breathing dot), :ask (needs an answer), :error, :unread (finished, not seen yet), :done (a hollow ring), :stopped (a dashed ring). |
| `:prefix` | `string` | – | The kind of task, muted before the title: "Ask", "Review". |
| `:title` | `string \| hiccup` | – | What the task does. Truncated at the end. |
| `:caption` | `string \| hiccup` | – | Grey text after the title: the model, who started it ("from rename-flow video · haiku"). |
| `:meta` | `string \| hiccup` | – | Trailing text, usually the age. :ask, :error and :stopped show "needs you", "failed", "stopped" without it. |
| `:active` | `boolean` | – | The task in view: an accent tint and aria-current. |
| `:href` | `string` | – | The row opens this link. |
| `:on-click` | `fn` | – | The row is a button (:cljs and :squint). |
| `:class` | `string` | – |  |
| `:attrs` | `map` | – |  |

### `task-action`

A small icon button sized for a row's trailing slot (18px): stop, dismiss. Its label is the aria-label and the tooltip.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `:icon` | `keyword` | `:x` |  |
| `:label` | `string` | – | What it does: "Stop task", "Dismiss". |
| `:on-click` | `fn` | – | Click handler (:cljs and :squint). |
| `:class` | `string` | – |  |
| `:attrs` | `map` | – |  |

### `task-branch`

The sub-tasks of the row above, one step in on a line of their own. Put every descendant here (see flat-branch); a deeper one names who started it in its :caption.

Children: task-row elements.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `:class` | `string` | – |  |
| `:attrs` | `map` | – |  |

### `flat-branch`

A task's subtree as the flat branch task-branch shows: every descendant in reading order without its children, :from (the title of the task that started it) on all but the direct children. Opts {:children-key :title-key} name other keys than :children and :title.

### `status-label`

Words for a status: "running", "needs you", "failed", "done, not seen yet", "stopped", "done".

### `task-row-classes`

Class string for {:status :active :interactive}.

### `task-row-class-list`

Vector form of task-row-classes.

## Keyboard interactions

| Keys | Action |
| --- | --- |
| Tab | Moves to the next row that opens a task, then into its trailing controls. |
| Enter | Opens the focused task (a link or a button). |

## Accessibility

- The rail and each branch are lists; every row is a list item, the active one has aria-current.
- State is never color alone: running breathes, an ask has a ring and the words "needs you", a failed task says "failed", a stopped one has a dashed ring. Each row also carries its status as screen-reader text.
- The marker and the heading's icon are decorative (aria-hidden).

## Motion

- A running task's dot breathes: a halo grows out of it and fades over 2.4s, on repeat. No spinners.
- Rows fill on hover over duration-fast.
- With reduced motion the halo is a still ring and nothing transitions.

## Responsive behavior

- One line per task whatever the depth: a branch costs its 36px step once, deeper tasks stay on it.
- Titles and captions are cut at the end; the title keeps its width before the caption gives way.
- Rows are 22px, 36px on touch (.clj-ui-touch).

## Targets

- **Hiccup (`:clj`)**: Static markup; rows with :href are links, :on-click is ignored.
- **Replicant (`:cljs`)**: Replicant: :on-click makes the row a button. :class may be a vector.
- **Squint (`:squint`)**: Same as :cljs, with flat :on-click.

## Notes for AI

- Build it as task-rail > task-head / task-row / task-branch. Put a branch right after the row whose sub-tasks it holds. Do not nest task-branch inside task-branch: call flat-branch on the parent and pass :from into the caption.
- Keep rows to one line: put the model and who started it in :caption, the age in :meta.
- Pass trailing stop or dismiss buttons (task-action) as children of task-row, not inside :meta.
- Set --task-rail-inset so the line runs under the icon of whatever sits above the rail.

## Related

- [List row](list-row.md): Records as rows on one surface: a leading icon or thumbnail, title and description, metadata and controls at the end, with hover for rows that lead somewhere.
- [Comment](comment.md): Comments as markers on one rail, each with its replies folded into a line that opens in place as a flat branch, so a deep discussion stays readable in a narrow pane.
- [Processing bar](processing-bar.md): A compact accent-bordered panel listing background jobs in progress with thumbnails, labels and spinners.
- [Sidebar](sidebar.md): An app shell: a sticky sidebar with brand, search, grouped menus, collapsible sections, user footer and a mobile drawer, next to the main area.
- [File browser](file-browser.md): Grid tiles and a sortable list or table of files and folders with type icons, selection and per-item context menus.
- [Spinner](spinner.md): An indeterminate loading indicator in four sizes: a stretching accent arc on a muted track.

## Guidance for AI tools

Task rail: Background work as markers on one rail, a running task breathing, its sub-tasks on one flat branch, so a deep tree of agents or jobs stays one line per task in a narrow sidebar. Use only the documented props; `:class` and `:attrs` are for layout and extra attributes, never for restyling internals. The same call renders on all three targets; see Targets for the per-target event and class conventions. Keep keyboard access and both themes intact.

Full library index: docs/llms.txt
