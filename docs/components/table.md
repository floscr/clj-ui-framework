# Table

> Records in columns from a headers vector and row vectors, with striped and bordered variants.

- Type: Component (data, Collections)
- Namespace: `ui.table`
- Source: `src/ui/table.cljc`
- Public fns: `table-class-list`, `table-classes`, `content-width?`, `col-style-props`, `col-style`, `col-resize`, `col-move-attrs`, `table`
- Keywords: table, data table, rows, columns, records

## When to use

- Structured records with the same fields per row that people compare across columns.
- Admin and settings lists with a handful of columns.

## When not to use

- Use card-list for one-column lists of options or settings rows.
- Use file-browser for files and folders with grid and list views.
- For sortable or filterable data, add controls above the table; sorting is not built in yet.

## Usage

```clojure
(require '[ui.table :as table])

(table/table {:variant :striped
              :headers ["Name" "Email" "Role"]
              :rows [["Alice Johnson" "alice@example.com" (badge/badge {:variant :success} "Active")]
                     ["Bob Smith" "bob@example.com" "Editor"]]})
```

## Examples

### Bordered, inside a card

```clojure
(card/card {:class "card-flush"}
  (table/table {:variant :bordered :headers ["Key" "Value"] :rows rows}))
```

### Resizable columns

```clojure
(table/table {:headers ["Name" "Email" "Role"] :rows rows
              :widths @widths
              :on-resize (fn [i w] (swap! widths assoc i w))})
```

### A table you render yourself

```clojure
;; every cell of the column gets the style, its header the grip
[:th {:style (table/col-style w)} "Links"
 (table/col-resize {:on-resize (fn [w] (save-width! :links w))})]
[:td {:style (table/col-style w)} cell]
```

## API reference

### `table`

Renders <table> inside a .table-wrapper that scrolls horizontally when the columns overflow.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `:headers` | `vector` | – | Column header cells (strings or hiccup). |
| `:rows` | `vector of vectors` | – | Each row is a vector of cell values (strings or hiccup). |
| `:variant` | `nil \| :striped \| :bordered` | – | Zebra rows, or a bordered rounded frame. |
| `:widths` | `vector or {index width}` | – | Column widths: a number of px, :content-width, or nil (laid out by the table). |
| `:on-resize` | `fn [index width]` | – | Makes the columns resizable; the host keeps the widths and passes them back as :widths. |
| `:on-move` | `fn [from to]` | – | Makes the columns movable by dragging a header (mouse); the host reorders headers and rows. |
| `:class` | `string` | – |  |
| `:attrs` | `map` | – |  |

### `col-resize`

The grip on a header cell's right edge, last in the <th>: drag to resize the column, double-click (double-tap on touch) to fit it to its content. Live while dragging (a style rule over the column's cells, no re-render). It straddles the edge; hovering a header shows the grips on both its edges.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `:on-resize` | `fn [width]` | – | A number of px after a drag, :content-width after a double-click. |
| `:title` | `string` | – | Tooltip. |
| `:class` | `string` | – |  |

### `col-move-attrs`

Attributes for a <th> that can be dragged (mouse) among the row's other movable headers: the header lifts out as a floating chip with its label (the header's height and font, at most 240px wide) that follows the pointer, the other headers slide aside around an empty slot where it will land (the body stays still), and on release it settles there and the host reorders. Escape cancels; the table scrolls near its edges. Headers without them stay put. Touch has no drag (a long press is the menu); offer Move left / right there.

| Prop | Type | Default | Description |
| --- | --- | --- | --- |
| `:on-move` | `fn [from to]` | – | Positions among the movable headers. |

### `col-style`

The inline style of every cell (th and td) of a sized column: a px width clips with an ellipsis, :content-width keeps the widest cell whole; nil for nil.

### `col-style-props`

The same as [[property value] …].

### `content-width?`

True for :content-width or its string form (squint, JSON).

### `table-classes`

Class string for {:variant}.

### `table-class-list`

Vector form.

## Accessibility

- Real <table>, <thead> and <th> markup, so screen readers get column headers.
- Put status in a badge with a word, never color alone.

## Motion

- Row hover tint over --duration-fast.
- A resized column follows the pointer without transition.
- Moving a column: only the header row animates (the other headers slide, the lifted header settles into its slot, both over --duration-fast); the body stays still, so the drag doesn't pull the eye across every row.

## Responsive behavior

- Wide tables scroll inside the wrapper, not the page. On phones consider a card-list per record instead.
- On touch screens (pointer: coarse) the resize grips always show, faint, with a 24px target; dragging one resizes, a swipe elsewhere still scrolls the table, two quick taps fit the column (phones don't fire dblclick reliably).

## Targets

- **Hiccup (`:clj`)**: Static markup.
- **Replicant (`:cljs`)**: :class may be a vector.
- **Squint (`:squint`)**: Static markup.

## Notes for AI

- Numbers that align in a column get class tabular-nums and right alignment.
- Headers are sentence case.
- Resizing needs one line per cell (white-space: nowrap) to mean anything; a px column ellipsizes plain text, wrap other content in an element with overflow hidden.
- Keep :content-width as a value, not the measured px: the column follows its content as rows change.
- The grip needs the browser targets; :clj renders none.
- A drag never makes a column narrower than its padding and one letter.
- Resizable and movable headers have user-select: none.

## Related

- [Card](card.md): A bordered surface that groups related content and actions, plus a divided list variant.
- [File browser](file-browser.md): Grid tiles and a sortable list or table of files and folders with type icons, selection and per-item context menus.
- [Pagination](pagination.md): Move through a long collection with numbered pages and previous and next links.
- [Badge](badge.md): A small pill for status, category or a count, with an optional leading icon.

## Guidance for AI tools

Table: Records in columns from a headers vector and row vectors, with striped and bordered variants. Use only the documented props; `:class` and `:attrs` are for layout and extra attributes, never for restyling internals. The same call renders on all three targets; see Targets for the per-target event and class conventions. Keep keyboard access and both themes intact.

Full library index: docs/llms.txt
