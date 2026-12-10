# Round 8 (v0.1.9) Specification — `market_viewer`

Specification hub for **v0.1.9** of `info.zhuoyin.marketviewer`, audited against `f2eecf9` (v0.1.8). It covers the Dec 7 nits (**N1–N3**), the Dec 9 items (**1–9**), and the **Portfolio P&L** page (section **P**, full spec in [pnl.md](pnl.md)).

Companion updates: [widgets.md](widgets.md) §3.6 (side-by-side rows), [language.md](language.md) §4.10 (v0.1.9 strings), [two-pane.md](two-pane.md) §5.4 (News hidden), [../refresh.md](../refresh.md) (launch refresh, stale banner, screen-on widget refresh, Doze), [pnl.md](pnl.md) §2.1 (menu label).

Source line references are to `src/android/app/src/main/java/info/zhuoyin/marketviewer/` at `f2eecf9`.

## 0. Decision Summary

| # | Item | Decision |
|---|---|---|
| N1 | Narrow sidebar header timezone | The compact header status splits into two lines. Line 2 is always the wall clock with its zone: `Sun 10:48 PM EST` (`EDT` in summer) / `周日 22:48 美东时间`. It never ellipsizes at `264dp`, even at `1.3×` font scale. |
| N2 | Landscape edit: `Remove Position` | `Remove` moves out of the scrolling form into the **sticky footer**, left of `Save Position`. Both stay above the IME. |
| N3 | Landscape add/edit: Save clear of IME | Save and Remove bounds satisfy `bottom ≤ imeTop − 8dp` and `top ≥ safeDrawingTop`. Instrumented bounds tests cover both hosts (sheet and dialog), add and edit, and three landscape devices. |
| 1 | Widget rows | One line per row: `symbol` · `session quote` · `sparkline` · `regular price block`. Fonts get 1–1.5sp larger. Whole-row math and corner insets are unchanged. A width-fit ladder (L0–L4) applies to the whole widget. 2×2 and 2×4 have no company name. **4×4 keeps the company name, always on line 2.** **Amended by [round8b-widget-columns.md](round8b-widget-columns.md):** the sparkline is never hidden, and the session quote is a fixed-width, right-aligned column (§1.7). |
| 2 | Screen-on widget refresh | `ACTION_SCREEN_ON` + `ACTION_USER_PRESENT` are **context-registered** in `MarketApplication.onCreate`. They redraw from cache right away, then enqueue a debounced, network-constrained expedited `OneTimeWorkRequest`. Delivery is **best-effort**: on Android 14+ these broadcasts are deferred while the process is cached, and lost after the process dies. Periodic WorkManager and alarms remain the guaranteed backstop. |
| 3 | Business News | The bottom peek dock, its swipe and tap triggers, and every route to `NewsScreen` are removed. A restored `page == "News"` is coerced to `"Stocks"`. News is no longer fetched. |
| 4 | Launch refresh + stale banner | Every activity `ON_START` runs one full `refresh()` right away and resets the poller. The yellow banner shows **only** when the newest successful quote data is **≥ 2 h** old (`STALE_AFTER_MS = 7_200_000`) and a refresh attempt this foreground has already finished. |
| 5 | Prior-day chart paging | `1D` becomes a pager: page 0 is today, swiping right goes back up to **5 prior trading days**. Each prior page spans `21:00 ET D−1 → 20:00 ET D`. The page shows `% = (currentPrice − close_D) / close_D`. Dots plus `‹ Fri Dec 4 trading day ›` indicate the page. |
| 6 | `Refresh Now` | Removed from `•••`. Refresh paths are: launch/foreground (item 4), pull-to-refresh, banner `Retry`, and widget `↻`. |
| 7 | Edit all positions | New `•••` item **`Edit Positions` / `编辑持仓`** opens a `Positions` page listing every saved position plus watchlist tickers without one. Removing a ticker from the watchlist **never** deletes its position. Re-adding it restores P&L right away. |
| 8 | Menu order | `P&L` · `Edit Watchlist` · `Edit Positions` · `Settings`. Matches pnl.md P1; the label for item 3 is fixed here. |
| 9 | News crash | `Context.openNews(url)`: `http`/`https` only, plain `ACTION_VIEW` + `CATEGORY_BROWSABLE`, launched from the unwrapped `Activity`. Catches `ActivityNotFoundException`, `SecurityException` and `AndroidRuntimeException`. No Custom Tabs. The panel stays hidden; if `NewsScreen` is ever reached, tapping an article cannot crash. |

## 0.1 Mockups (`docs/design/mockups/`, `@2x` PNG in `png/`, each `< 300 KB`)

| Mockup | Covers |
|---|---|
| [widget-2x2-sidebyside-overnight-dark](mockups/widget-2x2-sidebyside-overnight-dark.html) · [light](mockups/widget-2x2-sidebyside-overnight-light.html) | Item 1: 2×2 at `168×162` (L2), Fold cover `132×140` (L4), inner landscape `196×156` (L2) |
| [widget-2x4-sidebyside-overnight-dark](mockups/widget-2x4-sidebyside-overnight-dark.html) · [light](mockups/widget-2x4-sidebyside-overnight-light.html) | Item 1: 2×4 at `336×162` (L0), Fold cover `268×140` (L1) |
| [widget-4x4-sidebyside-overnight-dark](mockups/widget-4x4-sidebyside-overnight-dark.html) · [light](mockups/widget-4x4-sidebyside-overnight-light.html) | Item 1: 4×4 at `336×346` (L0 + company line), Fold cover `268×292` (L1) |
| [widget-2x2-sparkline-sessioncol-overnight-dark](mockups/widget-2x2-sparkline-sessioncol-overnight-dark.html) · [light](mockups/widget-2x2-sparkline-sessioncol-overnight-light.html) | §1.7 (round 8b): 2×2 with the sparkline always shown and a right-aligned session column (`168×162` L4, `168×200` L4, `196×156` L2) |
| [widget-2x2-cover-sparkline-overnight-dark](mockups/widget-2x2-cover-sparkline-overnight-dark.html) | §1.7: Fold cover 2×2 on one line with the sparkline (`132×140` L6, `152×180` L5) |
| [widget-2x4-sessioncol-overnight-dark](mockups/widget-2x4-sessioncol-overnight-dark.html) · [light](mockups/widget-2x4-sessioncol-overnight-light.html) | §1.7: 2×4 session column (`336×162` L0, `268×140` L1) |
| [widget-4x4-sessioncol-overnight-dark](mockups/widget-4x4-sessioncol-overnight-dark.html) | §1.7: 4×4 session column with the company on line 2 (`336×346` L0, `268×292` L1) |
| [two-pane-header-en-dark](mockups/two-pane-header-en-dark.html) · [two-pane-header-zh-dark](mockups/two-pane-header-zh-dark.html) | N1: 264 dp sidebar header with a wrapped zone line |
| [position-edit-landscape-ime-dark](mockups/position-edit-landscape-ime-dark.html) · [position-add-landscape-ime-dark](mockups/position-add-landscape-ime-dark.html) | N2 / N3: sticky footer above the IME with an 8 dp margin |
| [list-no-news-dark](mockups/list-no-news-dark.html) | Item 3: list without the news dock |
| [list-offline-banner-stale-dark](mockups/list-offline-banner-stale-dark.html) | Item 4: stale ≥ 2 h banner |
| [detail-prior-day-dark](mockups/detail-prior-day-dark.html) | Item 5: prior-day page, `vs close` readout, page indicator |
| [menu-overflow-dark](mockups/menu-overflow-dark.html) | Items 6 / 8: v0.1.9 overflow menu |
| [edit-all-positions-dark](mockups/edit-all-positions-dark.html) | Item 7: Positions page |

---

## N1. Two-Pane Narrow Sidebar Header — Show the Timezone

### N1.1 Root cause
`StockList.kt:68–74` sets `tight = narrow || fontScale >= 1.2`, where `narrow = maxWidth < 360.dp`. Every two-pane sidebar tier (`264 / 304 / 324dp`) is `< 360dp`, so it calls `schedule.listStatus(compact = true)`. `MarketSchedule.listStatus` (`MarketSchedule.kt:129–145`) then formats the wall clock with `compactTime = "EEE h:mm a"`, which has **no zone**. The non-compact phone header shows `Sun 10:48 PM EST`; the sidebar shows `Sun 10:48 PM`.

### N1.2 Rule
- When `tight`, the status text is **two `Label`s stacked in one `Column(Modifier.weight(1f))`** to the right of `SessionChip`:
  - **Line 1 — context** (`11sp`, `lineHeight 14sp`, `color.text.secondary`, `maxLines = 2`, ellipsis only past 2 lines): the trade-day phrase or reopen phrase, with no wall clock.
  - **Line 2 — wall clock + zone** (`11sp`, `lineHeight 14sp`, `color.text.secondary`, `tnum`, `maxLines = 1`, `softWrap = false`, **no ellipsis**). Use `timeLabel(now, "EEE h:mm a z")`, which already maps the zone: `EST`/`EDT` in `en` and `美东时间` in `zh-CN` (round7 §3).
  - `1dp` gap between lines. Line 2 starts at the same x as line 1 (`SessionChip` width + `6dp`).
- When not `tight` (phone `>= 360dp` at `< 1.2×`), keep v0.1.8 unchanged: one line, full form with zone.
- Fallback guard: if line 2 measures wider than its column (`TextMeasurer`), use the compact zone (`ET` / `美东`). It never ellipsizes. The fallback is not expected at any tier (proof below).
- Add `MarketSchedule.listStatusLines(compact): Pair<String, String>` and derive the existing `listStatus(compact)` from it (`"$first · $second"`), so the phone path and its tests do not change.

### N1.3 Exact strings (Mon Dec 7 2026 trade day, Sun Dec 6 10:48 PM EST)

| State | `en` line 1 | `en` line 2 | `zh-CN` line 1 | `zh-CN` line 2 |
|---|---|---|---|---|
| Active overnight / pre / post | `Mon Dec 7 trading day` | `Sun 10:48 PM EST` | `12/7 周一交易日` | `周日 22:48 美东时间` |
| Early close (regular / pre) | `Closes 1:00 PM` | `Fri 11:02 AM EST` | `13:00 收盘` | `周五 11:02 美东时间` |
| Paused (8–9 PM) | `Tue Dec 8 starts 9 PM tonight` | `Mon 8:30 PM EST` | `休市暂停 · 12/8 周二交易日 今晚 21:00 开盘` | `周一 20:30 美东时间` |
| Weekend | `Mon Dec 7 starts Sun 9 PM` | `Sat 2:00 PM EST` | `12/7 周一交易日 周日 21:00 开盘` | `周六 14:00 美东时间` |
| Holiday weekend | `Holiday · Starts Sun 9 PM` | `Sat 2:00 PM EST` | `节假日周末 · …开盘` | `周六 14:00 美东时间` |
| Summer (EDT) example | `Mon Jul 13 trading day` | `Sun 10:48 PM EDT` | `7/13 周一交易日` | `周日 22:48 美东时间` |

### N1.4 Width proof (`264dp` sidebar, the narrowest)
- Column width: `264 − 16 (start) − 16 (end) − chip (≈ 64dp "☾ Overnight" / 50dp "☾ 夜盘") − 6 = 162–176dp`.
- Line 2 measured at `11sp` Roboto with `tnum` / Noto CJK: `Sun 10:48 PM EST` ≈ `88dp`; `Wed 10:48 PM EDT` ≈ `92dp`; `周日 22:48 美东时间` ≈ `100dp`.
- At `1.3×` font scale: `120dp` / `130dp`. Both are `<= 162dp`, so line 2 never clips.
- Header height grows by `15dp` (one extra line). The collapse threshold (`44dp` sidebar) and the `56dp` compact bar are unchanged.

### N1.5 Tests
- `listStatusLines(compact = true)` returns the table above for `en` and `zh-CN`, EST and EDT. The second element always ends in `EST|EDT|美东时间`.
- Compose test at `264dp` and `fontScale` 1.0 / 1.3: the line-2 node has `!hasVisualOverflow` and its text contains the zone.

Mockups: [two-pane-header-en-dark](mockups/two-pane-header-en-dark.html) · [two-pane-header-zh-dark](mockups/two-pane-header-zh-dark.html).

---

## N2 / N3. Landscape Add / Edit Position — Remove and Save Above the IME

### N2.1 Root cause
`PositionCard.kt:169–172` puts `Remove Position` at the **bottom of `fields()`**. In landscape with the IME open, `fields()` scrolls inside `weight(1f, fill = false)`, or the whole form scrolls when `maxHeight < 180dp`. Remove therefore sits below the fold, behind the keyboard, and the user can't find it. Save is in the sticky `footer`, but its vertical padding is only `8dp` when `short` and nothing asserts it clears the IME.

### N2.2 Layout contract
- **Footer row** (sticky, outside the scroll, inside the IME-padded host):
  - **Add**: `[ Save Position ]` (full width).
  - **Edit**: `[ Remove ]  [ Save Position ]` — `TextButton` `Remove` / `移除` (`error` color, `minWidth 88dp`, `height = buttonHeight`), `12dp` gap, `Button` Save `weight(1f)`.
  - The confirm `AlertDialog` (`pos_remove_dialog_*`) is unchanged.
- The `Remove Position` button inside `fields()` is **deleted**, so there is one Remove per form.
- Footer padding: `horizontal 18dp`, `top 8dp`, **`bottom 8dp` minimum** above whatever is below it (IME top, or the navigation bar when the IME is hidden).
- `buttonHeight`: `48dp`, or `44dp` when the body `maxHeight < 260dp` (unchanged).
- When the body `maxHeight < 180dp` (very short landscape with IME), the **header + fields** scroll together and the **footer stays pinned**. v0.1.8 scrolled the footer too; that is now forbidden.
- Focus: if the focused field would end up under the footer, `BringIntoViewRequester` scrolls it into view. The keyboard `Done` action on Avg Cost clears focus (unchanged).

### N3.1 Bounds rule (both hosts)
Let `imeTop = rootHeight − WindowInsets.ime.getBottom()`. With the IME hidden, use `rootHeight − WindowInsets.navigationBars.getBottom()`. Then for **Save** and, when editing, **Remove**:

```
button.boundsInRoot.bottom <= imeTop − 8dp
button.boundsInRoot.top    >= WindowInsets.safeDrawing.getTop() + headerHeight
button.boundsInRoot.height >= 44dp   // ≥ 48dp touch target via minimumInteractiveComponentSize
```

- **Sheet host** (`ModalBottomSheet`, phones and `short`): keep `contentWindowInsets = { WindowInsets(0) }` + `navigationBarsPadding().imePadding()` on the content `Box`. The footer's `8dp` bottom padding provides the margin.
- **Dialog host** (`>= 600dp` and not `short`): keep `union(activityIme)`. Add `padding(bottom = 8dp)` beneath the `Surface` when `ime > 0`, so the card's bottom edge (and Save) clears the IME. Today the `16dp` vertical padding is applied before the inset union is resolved on some OEMs.

### N3.2 Instrumented tests (`PositionFormImeTest`)
Matrix: {Add, Edit} × {Pixel 8 landscape `915×412`, Fold cover landscape `≈ 904×374`, Fold inner landscape `≈ 882×690` (dialog host)} × {Shares focused, Avg Cost focused}.

1. Open the form and focus the field. Show the IME with `WindowInsetsControllerCompat.show(ime())`, then wait until `WindowInsets.ime.bottom > 0` and is stable for 2 frames.
2. Assert the N3.1 inequalities for `onNodeWithTag("positionSave")` and, in Edit, `onNodeWithTag("positionRemove")`. Both must also `assertIsDisplayed()` without scrolling.
3. `performClick()` on Remove opens the confirm dialog. Save with valid input dismisses the form.
4. Hide the IME and repeat the bounds check against the navigation-bar top.

New test tags: `positionSave`, `positionRemove`.

Mockups: [position-edit-landscape-ime-dark](mockups/position-edit-landscape-ime-dark.html) · [position-add-landscape-ime-dark](mockups/position-add-landscape-ime-dark.html).

---

## 1. Widgets — Side-by-Side Rows (2×2, 2×4, 4×4)

Full layout tables are in [widgets.md](widgets.md) §3.6. Summary:

### 1.1 Row anatomy (one horizontal line, left → right)
`[symbol] [gap] [session quote] … [gap] [sparkline] [gap] [regular price block]`

- **Symbol**: Bold, `maxLines 1`. Ellipsizes only past `56dp` (2×2) or `64dp` (2×4/4×4), for example `BTC-USD`.
- **Session quote** (only when `activePrint != null`): `glyph` in `session.tint`, price in `color.text.secondary`, and `%` in `p.market(percent, invert).text`, all SemiBold `tnum`. It sits on the **same baseline** as the symbol. The `Overnight` / `Pre` / `Post` words are gone from rows; the caption bar already names the session.
- **Sparkline**: unchanged drawing and sizes, except that 2×4/4×4 use `48dp` below `330dp`.
- **Regular price block**: price above the `%` capsule, right-aligned. Locked to the official regular session (unchanged rule).
- **4×4 only**: line 2 = **company name** (`10.5sp`, secondary, 1 line), shown in **every** session. Before, it swapped with the session line. Now the session quote lives on line 1, so nothing competes for line 2.

### 1.2 Fonts (dp-equivalent, `COMPLEX_UNIT_DIP`)

| Element | 2×2 (v0.1.8 → v0.1.9) | 2×4 | 4×4 |
|---|---|---|---|
| Symbol | `12.5 → 14` Bold | `13.5 → 15` Bold | `13.5 → 15` Bold |
| Session quote | `9.5 → 10.5` SemiBold | `9.5 → 11.5` SemiBold | `9.5 → 11.5` SemiBold |
| Price | `11.5 → 13` SemiBold, `LH 15` | `12.5 → 13.5` SemiBold, `LH 15` | `12.5 → 14` SemiBold, `LH 16` |
| `%` capsule | `9.5 → 10` in `48×15.5` | `10 → 10.5` in `62×15.5` (`58` at W3) | `10 → 11` in `64×17` (`60` at W3) |
| Company | — (never) | — (never) | `10.5` Regular, line 2 |

Right-column height: 2×2 `15 + 1 + 15.5 = 31.5dp`; 2×4 `15 + 1 + 15.5 = 31.5dp`; 4×4 `16 + 1.5 + 17 = 34.5dp`. 4×4 left column: `18 + 1 + 12.5 = 31.5dp`.

All fit inside the **unchanged** whole-row minimums (`32dp` for 2×2/2×4, `37dp` for 4×4). The §3.5.4 formula, visible-row counts, peek rule, scroll pill, and corner-derived insets are therefore **identical** to v0.1.8. The font increase removes no rows on any device in widgets.md §3.5.5.

### 1.3 Width-fit ladder (decided once per widget, applied to every row)
Measure with `TextPaint` (the same typeface/size as the row) over **every ticker in the watchlist** and a 4-digit-price worst case per row. Pick the **lowest** level at which all rows fit with **zero ellipsis** on the price or session text. All rows then use that level, so columns stay aligned.

| Level | Session quote | Sparkline | Used when |
|---|---|---|---|
| **L0** | `☾ 668.42 −0.14%` | shown | fits |
| **L1** | `☾ 668.42` | shown | L0 doesn't fit |
| **L2** | `☾ 668.42` | **hidden** (widget-wide; regular price column widens by the freed space) | L1 doesn't fit |
| **L3** | `668.42` (price in `session.tint`, no glyph) | hidden | L2 doesn't fit |
| **L4** | stacked under the symbol (v0.1.7 layout, new fonts) | hidden | width tier `W1 < 155dp` only |

The order is deliberate: the session `%` drops before the sparkline (the regular `%` capsule is still visible), and the sparkline drops before the glyph.

During `REGULAR`, closed, or paused sessions, and for rows without an extended print, there is no session quote; the row is `symbol | sparkline | price block` and the sparkline is shown at every tier except W1. Pre-market waiting (`H3`): L0 shows `☀ Awaiting` / `☀ 等待报价` in secondary; L1–L3 show `☀ —`; 2×2 shows nothing (unchanged).

### 1.4 Expected levels (default watchlist: 4-char symbols, 3-digit prices; `R = 28dp` One UI)

| Device / grid | 2×2 | 2×4 | 4×4 |
|---|---|---|---|
| Pixel / One UI ref (`168×162`, `336×162`, `336×346`) | **L2** (left `88dp` ≥ `38 + 4 + 45`) | **L0** (left `174dp` ≥ `41 + 6 + 89`) | **L0** |
| Fold cover `4×5` (`152×180`, `312×180`, `312×368`) | **L4** (W1) | **L0** (sparkline `48`) | **L0** |
| Fold cover `5×6` (`132×140`, `268×140`, `268×292`) | **L4** | **L1** (left `120dp` ≥ `41 + 6 + 49`) | **L1** |
| Fold inner portrait (`168×200`, `344×200`, `344×408`) | **L2** | **L0** | **L0** |
| Fold inner landscape (`196×156`, `396×156`, `396×320`) | **L2** (L1 short by `≈ 3dp`) | **L0** | **L0** |

Widths are estimates from Roboto metrics (digits `0.562em`, bold caps `≈ 0.68em`, `☾` `≈ 0.95em`). The ladder is decided by runtime measurement; the tests in §1.6 pin the outcome.

### 1.5 Corner safety
Insets come from `system_app_widget_background_radius` (`hInset 12–15dp`, `vInset 7–10dp`) and are unchanged, so the v0.1.6 proof still holds: `(13, 8)` → `25.0dp` from the `R = 28` arc center, `3dp` clearance. The larger symbol (`14–15sp`) sits vertically centered in a `≥ 32dp` row, so its cap top is `≥ 8 + 7 = 15dp` from the card edge; first-row ink clearance improves to `≈ 6dp`. The bottom-right capsule of the last whole row still ends at `vInset` above the caption rule.

### 1.6 Tests
- `WidgetFitLadderTest` (JVM, Robolectric `TextPaint`): for each row of §1.4, assert the level, that `measure(symbol) + gap + measure(session) <= leftBudget`, and no ellipsis.
- Every integer height `130..220dp` × {overnight, regular}: row counts equal v0.1.8 (`WholeRowTest` unchanged).
- 4×4: company `R.id.company` is `VISIBLE` in all sessions. 2×2/2×4: `R.id.company` (now only the L4 stacked slot) is never bound to `ticker.name`.
- Screenshot tests: the six `widget-*-sidebyside-overnight-*` states.

### 1.7 Round 8b amendment — sparkline always, right-aligned session column
Full spec: [round8b-widget-columns.md](round8b-widget-columns.md). It supersedes §1.1 (session position), §1.3 (ladder), §1.4 (expected levels) and §1.6 (test expectations).

- **The sparkline is never hidden**, on any size or level. The ladder drops the session `%` (L1), then the glyph (L2; the price takes `session.tint`), then steps fonts and gaps down (2×2 L3–L6, 2×4/4×4 L3–L5). **Cents are never dropped.** The sparkline gets narrower only at the last levels, with an inline floor of 2×2 `16×14` (expanding back toward `28×14` with any spare horizontal width), 2×4/4×4 `40dp`. **Old L2/L3 (hidden) and L4 (stacked under symbol) are deleted.**
- **The session quote is a fixed-width, end-aligned column** directly before the sparkline. Its width (`sessionCol`) is decided once per widget from the widest formatted session quote at the chosen level. Rows without a print keep the column, empty. The sparkline and price block (fixed `priceCol`) are at the same `x` on every row. When no row has a print, the column is removed widget-wide.
- **Expected levels:** 2×2 ref `168` **L4** (symbol `12`, session `9.5`, spark `28×16`); inner landscape `196` **L2**; Fold cover `152` **L5** (spark `24×15` + spare); Fold cover `132` **L6** (full-precision session price `668.42` at `9 / 8 / 9.5 / 7.5`, spark `16×14` floor expanding to `~18–20×14`; only if even L6 inline cannot fit a readable symbol—e.g., 4-digit prices on `132dp` or `< 126dp`—does **L6-stacked** place the full-precision session price under a `28×12` sparkline). 2×4/4×4: **L0** everywhere except the `268dp` cover, which is **L1**.
- 4×4 keeps the company name on line 2. It spans the symbol slot and the session column, with no conflict.

---

## 2. Widgets Refresh When the Screen Turns On

### 2.1 Platform facts (verified 2026-12-09)
- `ACTION_SCREEN_ON` / `ACTION_SCREEN_OFF` are **only delivered to context-registered receivers**; manifest declarations are ignored. `ACTION_USER_PRESENT` is not on the implicit-broadcast exemption list either, so it is dynamic-only for practical purposes.
- **Android 14+**: context-registered broadcasts to a **cached** process are queued and may be merged. `ACTION_SCREEN_ON` is explicitly named as deferred while the app is cached. They are delivered when the process leaves the cached state. ([Android 14 behavior changes](https://developer.android.com/about/versions/14/behavior-changes-all) · [Broadcasts overview](https://developer.android.com/guide/components/broadcasts))
- When the process is dead, no receiver exists.

Conclusion: screen-on can **only** be a best-effort freshness boost. The guarantee remains the scheduled widget work. A foreground service just to listen for screen-on is rejected: battery cost, a persistent notification, and Android 14 FGS-type rules.

### 2.2 Design
1. **`ScreenOnRefresher`**, registered once in `MarketApplication.onCreate()` with `ContextCompat.registerReceiver(app, receiver, IntentFilter(ACTION_SCREEN_ON).apply { addAction(ACTION_USER_PRESENT) }, RECEIVER_NOT_EXPORTED)`. It is never unregistered; it lives as long as the process.
2. On receive (`goAsync()`):
   1. If `StockWidget.ids()` is empty, return.
   2. **Redraw from cache immediately**: `StockWidget.updateAll(app, state)`. This fixes session captions, date, `trading day` and closed/paused labels that change with time, at no network cost.
   3. **Debounce**: skip the fetch if `now − lastScreenOnFetch < 60 s`, or if the newest widget quote `fetched` is `< 60 s` old.
   4. **Need check**: fetch only if any watchlist ticker's session is active (overnight, pre, regular, post, crypto), **or** the snapshot predates the most recent session close plus 2 min settlement.
   5. Enqueue `OneTimeWorkRequest<QuoteWorker>` with `setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)`, `NetworkType.CONNECTED`, input `minutes = -2` (new trigger `RefreshTrigger.ScreenOn`), as unique work `"widget-screen-on"` with `ExistingWorkPolicy.KEEP`.
3. `QuoteWorker.getForegroundInfo()` must be implemented for expedited work on API < 31 (minimal silent notification channel `widget_refresh`, `IMPORTANCE_MIN`). On API 31+ expedited jobs need no notification.
4. `refresh(trigger = ScreenOn)` behaves like `ManualWidget`: it ignores `refreshDue` and the interval match, but still returns early when no widgets exist. It is quote-only during overnight when charts are cached (same `quoteOnly` rule as periodic).
5. **Backstop unchanged**: periodic WorkManager (15/30/60 min) or inexact alarms (1/5 min) keep running. They also restart the process, which re-registers the receiver.
6. `Manual only` interval: screen-on still refreshes. It is user-perceived freshness, not a timer, and the debounce caps it at one fetch per minute.

### 2.3 Battery / Doze (documented in [../refresh.md](../refresh.md))
- Screen-on ends Doze, so the network becomes available within seconds. The `CONNECTED` constraint waits for it.
- Cost per unlock is one batched `v7/quote` call plus a widget redraw; no chart refetch in overnight. With the 60 s debounce, frequent unlocks cost about one request per minute at most.
- Samsung "Put unused apps to sleep" / "Deep sleeping apps" can kill the process. Screen-on then does nothing until the next periodic run. Expected and documented.

### 2.4 Tests
- Robolectric: sending `ACTION_SCREEN_ON` with 1 widget and active overnight → `updateAll` called once and one unique work enqueued. A second broadcast within 60 s → no new work. No widgets → nothing. Weekend with a snapshot after Friday's settlement → redraw only.

---

## 3. Hide Business News Completely

### 3.1 Changes
- `StockList.kt:172–180`: **delete** the bottom dock (`NewsHeader` peek, blur layer, `detectVerticalDragGestures`, `clickable { open("News") }`). Also delete the `rememberGraphicsLayer` / `drawWithContent` recording used only for the dock blur (saves one offscreen layer per frame).
- `dockHeight` is removed. LazyColumn `contentPadding.bottom = 16dp + navigationBars`. Snackbar `padding(bottom = 16dp)` (was `100dp`).
- `MainActivity.kt`: remove `"News" -> NewsScreen(...)` and `LaunchedEffect(page) { if (page == "News") … }`. Add `LaunchedEffect(Unit) { if (page == "News") page = "Stocks" }`, because `rememberSaveable` can restore `"News"` from a v0.1.8 saved state (likely source of the "auto-opens on launch" report).
- `MarketApplication`: `poll()` no longer launches `refreshNewsIfDue()`. `refresh()` no longer requests `yahoo.news()` (`headlines = null`), which removes one request per refresh. `Snapshot.news` stays readable (`ignoreUnknownKeys`) but is no longer written.
- `NewsScreen` / `NewsHeader` code may stay compiled for a future re-enable, but nothing reaches it. Item 9 still hardens its click path.
- Two-pane ([two-pane.md](two-pane.md) §5.4): no news sheet.

### 3.2 Tests
- Compose: no node with text `Business News` / `财经新闻` on the list at launch, after a swipe-up, or after restoring a saved state with `page = "News"`.
- `FakeMarketData.newsCalls == 0` after launch + 3 poll cycles.

Mockup: [list-no-news-dark](mockups/list-no-news-dark.html).

---

## 4. Refresh on Open, and a Stale-Only Offline Banner

### 4.1 Refresh on open
- `MarketScreen`: `LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(STARTED) { if (clock.millis() − lastFullRefresh >= 10_000) refresh() } }`. This covers cold launch, return from background, and fold/unfold activity recreation (debounced).
- `refresh()` = `app.refresh()` (all watchlist ∪ position symbols) followed by `poller.reset()`, so the first foreground poll tick also runs immediately.
- Rows keep showing cached values while refreshing. The skeleton appears only when a row has no cached quote. No banner while the first attempt is in flight.

### 4.2 Definitions
- **Successful quote data**: a `Quote` written from a **successful network response** (`refresh()` result or live poll merge). Its `Quote.fetched` is the response receive time.
- **`lastGoodQuoteAt`** = `max(Quote.fetched)` over watchlist symbols in the merged `screenState` (persisted + live), so live polls count.
- **Fresh** ⇔ `now − lastGoodQuoteAt < STALE_AFTER_MS`, with **`STALE_AFTER_MS = 2 h` (`7_200_000`)**. Two hours is longer than any planned no-fetch gap while the app is open and active (the max poll backoff is `300 s`), yet short enough to flag a phone that was offline over a session. While closed, a successful fetch still bumps `fetched`, so a weekend open with network is fresh.
- **Attempt finished** ⇔ at least one `refresh()` or poll batch has completed (success or failure) since this `ON_START`.

### 4.3 Banner states (list header, below the title)

| Condition | Banner |
|---|---|
| No cached quote for any watchlist symbol **and** attempt finished with failure | **Red** `Couldn’t load market data` + `Retry` (unchanged) |
| Not fresh **and** attempt finished (failed or still failing) | **Yellow** `Quotes may be out of date · Updated 3h ago` + `Retry` |
| Fresh, even if some symbols are in `snapshot.failed` | **None.** A per-row failure shows `—` on that row and the existing `list_quote_unavailable_snack` on tap |
| Any state while the first attempt is in flight | None (rows show cached values) |

- The age uses the existing `Context.age()` (`3h ago`, `2d ago`).
- `Retry` calls the same `refresh()`.
- The banner disappears on the first fresh merge.
- `LiveStatus` `Delayed · Retrying` stays as the short-term (`< 2 h`) indicator.

### 4.4 Tests
- Fake clock: cached `fetched = now − 1h59m` and the network fails → no banner. `now − 2h` → yellow after the attempt completes. Network OK → no banner and `fetched` is updated.
- Launch with fresh cache → exactly one full `refresh()` call within the first frame + 1 s.

Mockup: [list-offline-banner-stale-dark](mockups/list-offline-banner-stale-dark.html).

---

## 5. Detail `1D` Chart — Swipe to Earlier Trading Days

### 5.1 Interaction
- Only on the `1D` range. The chart module becomes a `HorizontalPager` with `reverseLayout = true`: page 0 (rightmost) is the current trade day D₀, and **swiping right** reveals D₋₁ … D₋₅. That is at most **6 pages**: today plus 5 prior trading days, per the venue's `businessDay()` calendar.
- **Gesture split**: a horizontal fling or drag with `|dx| > touchSlop` within 200 ms of touch-down pages. A press held `≥ 200 ms` (`awaitLongPressOrCancellation` with a shortened timeout) starts the existing scrub. A tap does nothing. When the pager has only one page (no prior data or a non-1D range), scrub starts on touch-down exactly as in v0.1.8.
- **Page indicator** (row `28dp`, directly under the chart, above the range chips):
  - `‹` (`IconButton` `40dp`, disabled on the oldest page), centered label `Fri Dec 4 trading day` / `12月4日 周五交易日` (`12sp` SemiBold secondary), `›` (disabled on page 0).
  - Below the label: 6 dots (`5dp`, `6dp` gap; active = `color.text.primary`, others `color.text.tertiary`). The active dot is the **rightmost** on today.
  - On page 0 the label reads `Today` / `今日` when the market is active, else the current v0.1.8 date label.
- Tapping `‹`/`›` animates the pager (respects reduced motion: `snap` when animator scale = 0).
- Leaving `1D` or changing symbol resets to page 0. The page index is `rememberSaveable(symbol)`.

### 5.2 Window and data per prior day D
- **Window**: `21:00 ET (D−1)` → `20:00 ET (D)` = `venue.window(D).start … .end`. It uses the existing `TradeWindow`, so early closes (`17:00` end) and non-US venues follow their own windows.
- **Bars**: Yahoo v8 chart `period1 = window.start`, `period2 = window.end`, `interval = 5m`, `includePrePost = true`, through the existing `YahooSession` / `query2` fallback. Yahoo serves 04:00–20:00 bars; it has no 21:00–04:00 overnight (Blue Ocean / Nasdaq) bars for past days.
- **Overnight band on prior days**: the `21:00–04:00` band is drawn with the overnight tint at `0.06` alpha plus a centered caption `No overnight data` / `无夜盘数据` (`10sp` tertiary). It is never interpolated. Today's page keeps the live Nasdaq trace (unchanged).
- **close_D** (that day's regular close): the regular-session `close` of the `1d` bar for D from the cached `1M` history (`ChartRange.Month`, split-adjusted `close`, not `adjclose`). If it is missing, use the close of the last 5m bar with `time < window.close`. If both are missing, `close_D = null`.
- **Cache**: in-memory `LruCache<Pair<symbol, D>, ChartHistory>(12)` on `StockDetail`. Prior days are immutable, so there is no revalidation. They are fetched lazily when a page is first within 1 of the visible page.

### 5.3 The `%` shown on a prior-day page
**`% = (currentPrice − close_D) / close_D × 100`**, and `Δ$ = currentPrice − close_D`.

- **`currentPrice`** = the same live **mark** the Detail header hero shows right now: `quote.activePrint(market)?.price` (an accepted overnight, pre, or post print for the current trade date) when present, else `quote.price` (official regular / last). This is identical to the positions.md §4.1 mark, so the P&L page, Detail card, and this readout agree. It updates live on every poll; prior bars do not.
- **Readout row** on prior pages (replaces the OHLC strip until scrubbing): `vs Fri Dec 4 close 138.81 · +1.23 (+0.89%)` / `较 12月4日 周五 收盘 138.81 · +1.23 (+0.89%)`. The `Δ`/`%` color is `p.market(Δ, invert)`; zero is neutral. If `close_D == null`, show `—` and never estimate.
- The chart's dotted reference line on a prior page = `close_D`. The y-scale includes `currentPrice`, drawn as a `1dp` dashed accent line labelled `Now` / `现价` at the right gutter, so the comparison is visible.
- Scrubbing a prior page shows that bar's OHLC (existing `ChartReadout`), with the date-qualified time `Dec 4 2:35 PM`.
- The header hero, Line 3/4, Key Statistics, and the position card **do not change** when paging.

### 5.4 Accessibility
- Pager semantics: `contentDescription = "1D chart, Fri Dec 4 trading day, page 2 of 6"` / `"1日图，12月4日 周五交易日，第 2 页，共 6 页"`.
- Custom actions `Earlier trading day` / `Later trading day`. The `‹ ›` buttons have the same labels.

### 5.5 Tests
- Window math: D = Mon Dec 7 2026 → `period1 = Sun Dec 6 21:00 EST`, `period2 = Mon Dec 7 20:00 EST`. Early-close Nov 27 2026 → end `17:00`.
- `%`: `currentPrice 140.04`, `close_D 138.81` → `+1.23 (+0.89%)`. `activePrint` present → it is used instead of `quote.price`.
- Holidays are skipped: from Mon Jan 4 2027, D₋₁ = Thu Dec 31 2026.
- Gesture: a fling pages; a 250 ms hold then drag scrubs without paging.

Mockup: [detail-prior-day-dark](mockups/detail-prior-day-dark.html).

---

## 6. Remove `Refresh Now` from the Overflow Menu
- `StockList.kt:158–169`: drop the `"Refresh Now"` option, its icon, and its age sub-label.
- `menu_refresh_now` is retired from `strings.xml` (both locales).
- Pull-to-refresh, banner `Retry`, launch refresh (§4), and widget `↻` remain.
- Accessibility: pull-to-refresh is not reachable by TalkBack. Add a custom accessibility action `Refresh` / `刷新` on the list header node so screen-reader users keep a refresh path.

---

## 7. Edit All Positions; Watchlist Removal Keeps Positions

### 7.1 Entry and presentation
- `•••` item 3: **`Edit Positions` / `编辑持仓`**, `Icons.Outlined.AccountBalanceWallet`. Always visible.
- Opens `page = "Positions"`: a full-screen overlay on phone and Fold cover, a centered modal card (`560dp`, like Settings) on two-pane. Back or `×` closes it.
- Top bar: `‹ Stocks` back, title `Positions` / `持仓`.

### 7.2 Content
1. **`HELD · 4`** / **`持仓 · 4`** section (`11sp` SemiBold eyebrow). It lists every key of `positions.v1`: watchlist order first, then held symbols not in the watchlist, A→Z. Row (`64dp`):
   - Line 1: `NVDA` (`17sp` Bold) + optional pill `Not in watchlist` / `未在自选股` (`10sp`, elevated fill).
   - Line 2: `120 sh · Avg $98.40` / `120 股 · 均价 $98.40` (`13sp` secondary).
   - Trailing: `Cost $11,808.00` / `成本 $11,808.00` (`13sp` primary) + `›`.
   - Tap → the **existing `PositionEditor`** (sheet or dialog per N2/N3), which edits or removes.
   - The `Not in watchlist` rows add a trailing `+ Watch` / `+ 自选` text button (`48dp` target) that calls `addOrRestore`.
2. **`WATCHLIST · NO POSITION`** / **`自选股 · 无持仓`**: watchlist tickers without a position. Row (`52dp`): symbol + company, trailing `+ Add` / `+ 添加` → `PositionEditor` in add mode.
3. Empty state (no watchlist, no positions): `No positions yet` / `暂无持仓` + `Search` CTA.

Prices are not shown on this page (it edits inputs, not returns); P&L lives on the P&L page. No polling is needed while it is open (`LocalQuotesVisible = false`).

### 7.3 Watchlist removal never deletes a position
- Current code already stores positions separately (`positions.v1`), and `editList` does not touch them. This becomes a **tested invariant**.
- `MarketStore.forList()` (`MarketStore.kt:80–83`) currently drops cached quotes for symbols that leave the watchlist. Change it to keep quotes for **`watchlist ∪ positions.keys`**, so the P&L page and a re-add show values immediately without waiting for the network.
- The swipe-delete / Edit Watchlist remove snackbar, when the symbol has a position: `Removed NVDA · position kept` / `已移除 NVDA · 持仓已保留` (Undo unchanged).
- Re-adding via Search, `+ Watch`, or Undo restores the list sub-line and the Detail `MY POSITION` card immediately, from the persisted position plus the retained quote. `yearEndCloses.v1` is only removed by `Remove Position` (pnl.md P.2).
- `Remove Position` is the only path that deletes a position: from the Detail card, the Positions page, or the P&L page via the editor.

### 7.4 Tests
- Store: add a position, remove the ticker from the watchlist → the position and its quote persist. Re-add → `MarketState.positions[symbol]` is equal and the list row shows the sub-line on the first frame.
- Positions page lists the held-not-watched symbol with the pill; `+ Watch` adds it at the end.

Mockup: [edit-all-positions-dark](mockups/edit-all-positions-dark.html).

---

## 8. Overflow Menu (final v0.1.9 order)

| # | EN | zh-CN | Icon | Action |
|---|---|---|---|---|
| 1 | `P&L` | `盈亏` | rising line chart | P&L page (pnl.md) |
| 2 | `Edit Watchlist` | `编辑自选股` | `Edit` | In-place edit (unchanged) |
| 3 | `Edit Positions` | `编辑持仓` | wallet | Positions page (§7) |
| 4 | `Settings` | `设置` | `Settings` | Settings |

- `216dp` wide, `14dp` radius, `p.surface`, `minHeight 46dp` per item; `0.5dp` divider between 3 and 4 (pages vs. settings).
- This matches pnl.md P1 and §2.1; pnl.md row 3 is updated to the label above.

Mockup: [menu-overflow-dark](mockups/menu-overflow-dark.html).

---

## 9. News Article Tap Crash — Safe `openNews(url)`

### 9.1 Findings
`BusinessNews.kt:114–124` calls `articleTab(p).launchUrl(context, uri)` and only catches `ActivityNotFoundException`. The fallback `startActivity` runs on `LocalActivity.current ?: ctx`, where `ctx` is the `createConfigurationContext` wrapper from `localized()` (`MainActivity.kt:71`), which is **not** an `Activity`. Plausible crash paths that this handler does not catch:
- `AndroidRuntimeException` ("Calling startActivity() from outside of an Activity context requires FLAG_ACTIVITY_NEW_TASK") when the non-Activity fallback is used.
- `SecurityException` from an OEM browser or Custom Tabs service.
- `IllegalArgumentException` / `NullPointerException` from Custom Tabs on a malformed or non-http URI. `article.link` is not validated here even though `webLink()` exists (`Yahoo.kt:25`).

The exact stack trace was not available to this design pass. The fix removes all three paths regardless of which one fired.

### 9.2 Spec
```kotlin
internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Returns true if a browser accepted the link. Never throws. */
internal fun Context.openNews(url: String): Boolean {
    val link = webLink(url) ?: return false                 // http/https with host only
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
        .addCategory(Intent.CATEGORY_BROWSABLE)
    val host = findActivity()
    if (host == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try { (host ?: this).startActivity(intent); true }
    catch (_: ActivityNotFoundException) { false }
    catch (_: SecurityException) { false }
    catch (_: android.util.AndroidRuntimeException) { false }
}
```
- Call it from the article row with the **Activity** (`LocalActivity.current`), not the localized `LocalContext`.
- On `false`: snackbar `No browser app found` + `Copy Link` (existing strings). Copying uses `webLink(url) ?: url`.
- Remove `articleTab()` and the `androidx.browser` dependency.
- `news_footer_hint` becomes `Tap any headline to open it in your browser` / `点击任意标题在浏览器中打开`.
- Panel remains hidden (§3). If a future build re-enables `NewsScreen`, the click path cannot crash.

### 9.3 Tests
- JVM: `openNews("javascript:alert(1)")`, `openNews("intent://…")`, `openNews("")` → `false`, no `startActivity`. `https://finance.yahoo.com/…` → one `ACTION_VIEW` with `CATEGORY_BROWSABLE`.
- Robolectric: with no browser resolvable → `false`. From a non-Activity `ContextWrapper` → the intent carries `FLAG_ACTIVITY_NEW_TASK`. A `ShadowApplication` that throws `SecurityException` → `false`.

---

## 10. Strings (new / changed / retired) — merged into [language.md](language.md) §4.10

| Key | `en` | `zh-CN` | Status |
|---|---|---|---|
| `menu_edit_positions` | `Edit Positions` | `编辑持仓` | new |
| `menu_refresh_now` | — | — | **retired** |
| `positions_title` | `Positions` | `持仓` | new |
| `positions_section_held` | `HELD · %1$d` | `持仓 · %1$d` | new |
| `positions_section_unheld` | `WATCHLIST · NO POSITION` | `自选股 · 无持仓` | new |
| `positions_row_summary` | `%1$s sh · Avg %2$s` | `%1$s 股 · 均价 %2$s` | new |
| `positions_row_cost` | `Cost %1$s` | `成本 %1$s` | new |
| `positions_not_in_watchlist` | `Not in watchlist` | `未在自选股` | new |
| `positions_watch` | `+ Watch` | `+ 自选` | new |
| `positions_add` | `+ Add` | `+ 添加` | new |
| `positions_empty` | `No positions yet` | `暂无持仓` | new |
| `list_removed_kept_snack` | `Removed %1$s · position kept` | `已移除 %1$s · 持仓已保留` | new |
| `list_stale_age` | `Quotes may be out of date · Updated %1$s` | `行情可能已过时 · 更新于%1$s` | new (replaces `list_offline_age`) |
| `list_offline_age` | — | — | **retired** |
| `a11y_refresh` | `Refresh` | `刷新` | new (list header custom action) |
| `pos_remove_short` | `Remove` | `移除` | new (sticky footer) |
| `chart_day_today` | `Today` | `今日` | new |
| `chart_vs_close` | `vs %1$s close %2$s` | `较 %1$s 收盘 %2$s` | new |
| `chart_no_overnight` | `No overnight data` | `无夜盘数据` | new |
| `chart_now` | `Now` | `现价` | new |
| `chart_page_earlier` | `Earlier trading day` | `更早交易日` | new |
| `chart_page_later` | `Later trading day` | `较晚交易日` | new |
| `chart_page_a11y` | `%1$s, page %2$d of %3$d` | `%1$s，第 %2$d 页，共 %3$d 页` | new |
| `widget_session_awaiting_inline` | `Awaiting` | `等待报价` | new (widget L0 waiting) |
| `news_footer_hint` | `Tap any headline to open it in your browser` | `点击任意标题在浏览器中打开` | changed |

---

## 11. Conformance Checklist (v0.1.9, non-P&L)

| # | Check | How |
|---|---|---|
| C1 | Narrow sidebar line 2 shows `EST`/`EDT`/`美东时间`, unclipped at 264 dp, 1.0× and 1.3× | N1.5 |
| C2 | Landscape edit: Remove + Save visible, `bottom ≤ imeTop − 8dp`, both hosts | N3.2 |
| C3 | Widget rows single-line, ladder levels per §1.4, row counts unchanged | §1.6 |
| C4 | 4×4 company name visible in all sessions; never on 2×2/2×4 | §1.6 |
| C5 | Screen-on → cache redraw + ≤ 1 fetch/min; no-op without widgets | §2.4 |
| C6 | No News UI reachable; no news network calls | §3.2 |
| C7 | One full refresh per `ON_START` (10 s debounce) | §4.4 |
| C8 | Yellow banner iff age ≥ 2 h after an attempt; never for fresh-with-row-failures | §4.4 |
| C9 | 1D pager: 6 pages max, window `21:00 D−1 → 20:00 D`, `%` vs `close_D` with live mark | §5.5 |
| C10 | `Refresh Now` absent; header a11y `Refresh` action present | §6 |
| C11 | Menu order `P&L, Edit Watchlist, Edit Positions, Settings` | §8 |
| C12 | Removing a watchlist ticker keeps position + quote; re-add restores P&L instantly | §7.4 |
| C13 | `openNews` rejects non-http(s), never throws, uses Activity | §9.3 |

## 12. Open Questions for Zhuo
1. **Fold cover `5×6` 2×2 (`132dp`)**: same-line symbol + session quote can't fit at the larger fonts (`≥ 87dp` needed, `54dp` available), so it falls back to stacked (L4). Is that acceptable, or should this tier drop the font increase to keep one line (L3 needs about `74dp`, which still doesn't fit)?
2. Should **4×4** keep the company name (decided: yes, always on line 2) or drop it to gain about 1 row on Fold cover `5×6`?
3. Is **5 prior trading days** enough for chart paging? Yahoo serves 5 m bars for about 60 days.
4. Should screen-on refresh be skipped when the widget interval is `Manual only`? It is currently enabled for all intervals, with a 60 s debounce.

---

## P&L — Portfolio Profit & Loss Page

Full spec: [pnl.md](pnl.md) · Research: [pnl-research.md](pnl-research.md) · Mockups: [pnl-overview-dark](mockups/pnl-overview-dark.html) · [pnl-overview-light](mockups/pnl-overview-light.html) · [pnl-overview-zh-dark](mockups/pnl-overview-zh-dark.html) · [pnl-empty-dark](mockups/pnl-empty-dark.html) · [pnl-two-pane-dark](mockups/pnl-two-pane-dark.html)

### P.1 Summary of Decisions
| # | Decision |
|---|---|
| P1 | `•••` menu gains **`P&L` / `盈亏`** as the first item (always visible). v0.1.9 order: `P&L`, `Edit Watchlist`, `Edit Positions` (item 7), `Settings` (`Refresh Now` removed per item 6). Confirmed in §8. |
| P2 | Phone / Fold cover: full-screen overlay (`page = "PnL"`). Two-pane: replaces the right Detail pane in place; sidebar stays live. Pane `>= 600dp` uses a sortable table. |
| P3 | Three periods per ticker and for the portfolio, each `$` + `%`: **Today** (`当日`), **YTD** (`年初至今`), **Since Open** (`开仓以来`). Fixed order short → long. |
| P4 | Today = the shipped v0.1.6 `returns()` Day P&L (prev regular close per US 23/5 trade date; avg cost if opened on trade date `D`). Since Open = Detail card `Unrealized P&L` (`MV − totalCost`). Both reuse `returns()` — no second implementation. |
| P5 | YTD baseline = last **regular** daily `close` of calendar year `tradeDate.year − 1` (split-adjusted, **not** `adjclose`), or avg cost if `entryDate >= Jan 1` of the trade-date year. Missing → `—` + disclosure; never cost, prev close, or estimate. |
| P6 | Year-end close source: keyless Yahoo v8 chart (`period1 = Dec 15 Y−1`, `period2 = Jan 1 Y`, `interval=1d`, existing `YahooSession` + crumb + `query2` fallback), cached in `yearEndCloses.v1`, revalidated once per trade date, invalidated by any split with `exDate > fetchedOn`. |
| P7 | Portfolio `%` is **dollar-weighted**: `Total% = Σ $ / Σ baseline $` (`baseline = P_dayBase·Q`, `P_ytdBase·Q`, `totalCost`). No TWR/XIRR (no transaction ledger). |
| P8 | Totals are USD-only and exclude unpriced rows, each with an explicit on-page disclosure. No FX in v0.1.9. |
| P9 | Mark price per positions.md §4.1 (extended/overnight print when accepted for `D`, with `Incl. …` badge). Polling covers `watchlist ∪ positions.keys`; `LocalQuotesVisible` true while P&L is shown. Quotes for held-not-watched symbols persist per §7.3. |
| P10 | Colors: every P&L `$`/`%` via `p.market(delta, invertGainLoss)`; zero neutral; `—` tertiary. Language never flips colors. |
| P11 | Empty state lists up to 6 watchlist tickers with `+ Add` opening the existing Add Position sheet/dialog. |
| P12 | Widgets unchanged (no P&L on home screen — privacy rule from positions.md §3.3). |

### P.2 Data / Schema Deltas
- New DataStore key `yearEndCloses.v1`: `Map<String, YearEndClose(year, date, close, fetchedOn)>` (`ignoreUnknownKeys = true`). Entry removed with `Remove Position`.
- No change to `positions.v1`.

### P.3 Strings
New keys `menu_pnl`, `pnl_*` listed in [pnl.md](pnl.md) §10 (EN + zh-CN). To be merged into [language.md](language.md) §4 when implemented.

### P.4 Conformance
See [pnl.md](pnl.md) §11 (12 checks), including the §4.4 worked example as a unit test: totals `$57,080.65` value, `+$131.20 / +0.23%` Today, `+$2,015.85 / +3.66%` YTD, `+$7,423.15 / +14.95%` Since Open.
