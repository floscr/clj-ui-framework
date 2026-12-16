# Calendar

A month-grid date picker and event calendar inspired by [shadcn/radix Calendar](https://ui.shadcn.com/docs/components/radix/calendar) and the org-mode-agenda-cli.

Two namespaces: `ui.calendar` for the core date picker, `ui.calendar-events` for event grid, ticker strip, and agenda list.

## Date Picker

A compact month grid with navigation, today highlighting, and date selection.

```clojure
;; Minimal static calendar
(calendar/calendar {:year 2026 :month 3 :today-str "2026-03-29"})

;; Interactive with selection
(calendar/calendar {:year 2026 :month 3
                    :today-str "2026-03-29"
                    :selected-date "2026-03-15"
                    :on-select (fn [date-str] (println date-str))
                    :on-prev-month (fn [_] ...)
                    :on-next-month (fn [_] ...)})
```

### Props

| Prop             | Type   | Description                               |
|------------------|--------|-------------------------------------------|
| `:year`          | int    | Displayed year (e.g. 2026)                |
| `:month`         | int    | Displayed month (1–12)                    |
| `:today-str`     | string | Today's date as `"YYYY-MM-DD"`            |
| `:selected-date` | string | Selected date as `"YYYY-MM-DD"` or nil    |
| `:on-select`     | fn     | `(fn [date-str] ...)` — on day click      |
| `:on-prev-month` | fn     | Called on prev-month button click          |
| `:on-next-month` | fn     | Called on next-month button click          |
| `:class`         | string | Additional CSS classes                    |
| `:attrs`         | map    | Additional HTML attributes                |

## Event Grid

A full month grid with colored event pills inside day cells.

```clojure
(cal-events/calendar-event-grid
  {:year 2026 :month 3
   :today-str "2026-03-29"
   :events [{:title "Meeting" :date "2026-03-29" :time-start "10:00" :color :accent}]
   :on-select (fn [date-str] ...)
   :on-prev-month (fn [_] ...)
   :on-next-month (fn [_] ...)
   :on-event-click (fn [event-map] ...)
   :max-visible 3
   :pill-layout :stacked})   ;; optional, see Event Pills
```

## Month Grid

`month-grid` is a frameless month view (no `.cal` frame, no nav header — the
host brings its own toolbar and layout): weekday heads over a 7-column grid of
`event-day-cell`s. Its two variants share every cell class and diverge only
through the root's variant class:

- `:full` (default, `.cal-month-full`) — roomy desktop month: long weekday
  heads with today lit (`.cal-weekday.is-today` + `.cal-weekday-dot`),
  right-aligned day number pills, the short month name on each 1st, optional
  ISO week numbers on Mondays, stacked pills with a `+N more` button, and rows
  stretching to fill the root (give the root a height, e.g. via `:class`).
- `:compact` (`.cal-month-compact`) — phone month: short heads, centred day
  number circles over coloured event dots. `:highlight-week` draws the row of
  that date as a rounded band (Fantastical-style "current week").

```clojure
(cal-events/month-grid
  {:year 2026 :month 10
   :events events
   :today-str "2026-10-08"
   :selected-date "2026-10-08"
   :variant :full                    ;; or :compact
   :week-numbers? true               ;; :full only
   :max-visible 4                    ;; :full only, pills before "+N more"; or
                                     ;; (fn [date-str day-events] n) to fit each cell
                                     ;; (done events come last, so they overflow first)
   :highlight-week "2026-10-13"     ;; that date's row gets .cal-week-active
   :class "my-month"                 ;; host class on the root
   :on-select (fn [date-str] ...)
   :on-double-click (fn [date-str] ...)
   :on-more-click (fn [date-str] ...)
   :on-event-click (fn [event-map] ...)
   :on-event-context-menu (fn [event-map e] ...)})
```

Every `event-day-cell` renders the same markup:

```
.cal-day.cal-event-day[.cal-event-day-dots]
  .cal-day-head                   ;; display:contents unless the variant lays it out
    .cal-day-week                 ;; optional, :week-number
    .cal-day-label
      .cal-day-month              ;; optional, :month-label
      .cal-day-number
  .cal-day-events | .cal-day-dots
```

## Event Pills

`event-pill` renders one event inside a day cell. `:layout` picks the shape:

- `:inline` (default) — one row: time range, title.
- `:stacked` — the small time range above the title, each on its own line
  (`.cal-event-pill-stacked`). Suits roomy desktop month grids.

A pill is a small card in its event's colour (see Event Colors). Task pills
(`:task? true`) stay a flat checkbox row in both layouts, as tall as a
one-line pill, so a cell fits the same number of either.
`event-day-cell` and `calendar-event-grid` pass `:pill-layout` through to
their pills.

```clojure
(cal-events/event-pill {:event evt :layout :stacked
                        :on-click (fn [event-map] ...)})
```

## Day Ticker

Horizontal scrollable strip showing days with event dot indicators.

```clojure
(cal-events/ticker-strip
  {:days [{:date "2026-03-29" :day-num 29 :day-label "Su"} ...]
   :today-str "2026-03-29"
   :selected "2026-03-29"
   :events events
   :on-select (fn [date-str] ...)})
```

## Agenda List

Vertical list of events grouped by day. Days without events are dropped —
except today when `:today-str` is passed: today's group is always shown,
highlighted (`.cal-agenda-day-today`, accent edge + label), and renders an
`agenda-day-empty` card ("Nothing scheduled / A clear day") when it has no
events. Pass `:on-add-event` to give that card an **Add** button. A day's
header shows its date as `18.11.2026`; the group carries the ISO date as
`data-date` for hosts that read it back.

```clojure
(cal-events/agenda-list
  {:days [{:date "2026-03-29" :label "Today"} ...]
   :events events
   :today-str "2026-03-29"                       ;; highlight + always show today
   :today-empty-title "Nothing scheduled"        ;; optional, this is the default
   :today-empty-hint "A clear day"               ;; optional, this is the default
   :on-add-event (fn [date-str] ...)             ;; optional Add button on the empty card
   :on-event-click (fn [event-map] ...)})
```

## Event Data Format

Events are plain maps:

```clojure
{:title      "Team standup"
 :date       "2026-03-29"     ;; YYYY-MM-DD
 :time-start "09:00"          ;; HH:MM or nil
 :time-end   "09:30"          ;; HH:MM or nil
 :color      :accent          ;; see Event Colors below, or nil
 :corner     nil              ;; a second colour as a corner wedge, see Corner Wedge
 :done?      false
 :task?      false            ;; render as a checkbox row, not a pill
 :state      nil}             ;; optional open to-do state, see Task States
```

## Task States

A task's checkbox is unchecked, or checked when `:done?`. An optional
`:state` (keyword or string, any case) draws the open states in between:

| `:state`     | Box                           |
|--------------|-------------------------------|
| `:active`    | amber, filled tint, bolt      |
| `:next`      | accent, play triangle         |
| `:waiting`   | muted, pause bars             |
| `:hold`      | muted, dashed, pause bars     |
| `:cancelled` | muted, cross                  |

`:done?` wins over `:state`, and any other state ("todo") is the plain box,
so a host can pass its raw keyword (`(some-> todo str/lower-case)` for org).
The pills, agenda rows and week all-day rows read it from the event map;
hosts drawing their own rows call `(task-check done? on-toggle state)` or
`(event-task-check event on-toggle)`.

The state also orders a day: within one time slot `events-for-date` lists
active, next, the rest, waiting, hold, cancelled, then done, and
`cell-events` moves cancelled and done to the end of the cell.

## Event Colors

Eight named colors. Pass `nil` for the default gray.

A colour class (`.cal-event-<name>`) only names its hue, as `--ev`. Every
surface an event is drawn on (month pill, all-day bar, week and day card)
mixes the rest from it: in light a pale fill with a bar of the hue down its
left edge, in dark a tinted fill with a border of the hue. The title stays
in the text colour; the quiet text (time, length) leans to the hue
(`--ev-ink`). Both modes are one rule (`light-dark()`), and a new colour is
one line: `.cal-event-brand { --ev: var(--brand-500); }`. Dots take the
colour from their own rules.

- Semantic tokens: `:accent`, `:danger`, `:success`, `:warning`
- Categorical palettes (for coloring sources/series that need to stay distinguishable): `:blue`, `:teal`, `:pink`, `:orange`

The full set is `ui.calendar-events/event-colors`. Hues are spaced so all eight read as distinct: danger 25 · orange 55 · warning 76 · success 152 · teal 195 · blue 245 · accent 306 · pink 345.

## Timelines: surface, half hours, now

`week-timeline` and `day-timeline` draw each hour as a line and the half
hour after it dashed, and "now" as an accent rule with a dot and the time on
a badge in the hour column. The components set two custom properties on
their root for that (`timeline-vars`): `--cal-hour-h`, the hour's height,
and, while the now line shows, `--cal-now-label`, the time as a CSS string.

A timeline lies on the page by default. A host that puts one on another
surface (a well, a card) sets `--cal-surface` there: the week's sticky top
bar and the rings around a stacked card and the now dot take it.

```css
.my-well { --cal-surface: var(--well); background: var(--well); }
```

## Corner Wedge

An event's `:corner` (one of the event colors, nil for none) draws a small
wedge in the top-right corner of its month pill, week block, all-day chip and
day-timeline block, for a second colour: the calendar a shared event was
copied to, say. The wedge is the colour at 55% over the event's own, 11px on
pills and chips, 13px on timeline blocks. It is the element's `::after`
(classes `cal-event-corner cal-corner-<color>`, from
`event-corner-class-list`). Agenda rows and dots don't draw it.

## Date Utilities

All date math is pure (no JS Date dependency) and works on all targets:

- `(days-in-month year month)` — days in a month (handles leap years)
- `(day-of-week year month day)` — 0=Mon..6=Sun
- `(first-day-of-week year month)` — weekday of the 1st
- `(day-of-year year month day)` — 1-based ordinal day
- `(iso-week year month day)` — ISO 8601 week number (1–53)
- `(calendar-days year month)` — full grid including prev/next month padding
- `(prev-month year month)` / `(next-month year month)` — returns `[year month]`
- `(date-str year month day)` — formats as `"YYYY-MM-DD"`
- `(display-date "2026-11-18")` — `"18.11.2026"`, how a date is shown to
  people (the agenda's day headers use it)

## CSS Classes

The calendar uses `cal-` prefixed classes. Key states on day cells:

- `.cal-day-today` — today's date
- `.cal-day-selected` — currently selected date
- `.cal-day-outside` — days from adjacent months
- `.cal-day-disabled` — unselectable days

Event pills use color classes: `.cal-event-accent`, `.cal-event-danger`, `.cal-event-success`, `.cal-event-warning`, `.cal-event-blue`, `.cal-event-teal`, `.cal-event-pink`, `.cal-event-orange`, `.cal-event-default`.
