# Round 8g — P&L Holdings Table: Single-Line Rows, `开仓日期` / `Opened` Column, `pnlTable` v1 → v2 Migration

Delta spec on top of [round8f-pnl-columns.md](round8f-pnl-columns.md) for the **持仓明细 / HOLDINGS** table on the P&L page (`PortfolioScreen(..., edit = false)`), app `info.zhuoyin.marketviewer` **v0.1.9 (versionCode 10, unchanged)**, base commit `f497711`.

Everything in round 8f still applies unless this document overrides it. Request: Zhuo via 幕僚长, Dec 10 2026, 3:56 AM ET.

**Later round 8g docs that interact with this one:**
- [round8g-lots-edit-table.md](round8g-lots-edit-table.md): positions become lots. `Holding.position` becomes the merged per-symbol view, so `position.entryDate` (and therefore `Holding.openDate` and this doc's `开仓日期` cell) is the **earliest lot date**. `SHARES` is Σ shares and `AVG_COST` is the weighted average. No code in this doc changes. See that doc §5.3.
- [round8g-edit-table-entry-reorder-delete.md](round8g-edit-table-entry-reorder-delete.md): edit-table row order. It never affects this table's sort.
- [round8g-chart-sort-fixes.md](round8g-chart-sort-fixes.md) §2: header taps now cycle **▴ → ▾ → default (`持仓市值 ▾`)**. `持仓市值` itself toggles ▾/▴. This amends §3.4 below.
- [round8g-2x2-fonts-spacing.md](round8g-2x2-fonts-spacing.md): widget only. No interaction.

**Scope:** This round changes the P&L view only. It does not change `edit = true` (编辑持仓), `PositionCard.kt`, `Positions.kt`, any P&L math in `Portfolio.kt` (one derived property is added), or the summary block.

Files the implementer touches:

| File | Change |
|---|---|
| `PnlTablePrefs.kt` | New `OPEN_DATE` enum entry, sort key, schema `VERSION = 2`, migration in `normalized()`, `decode()`/`encode()` |
| `PnlTableCells.kt` | Single-line symbol cell, date cell branch, `openDateTexts()` |
| `PnlHoldingsTable.kt` | Row height 56 → 48 dp, vertical cell padding |
| `Portfolio.kt` | `Holding.openDate: LocalDate?` derived property, `parseIsoDate()` |
| `MarketStore.kt` | Use `PnlTablePrefs.decode/encode` for the `pnlTable.v1` key |
| `res/values/strings.xml`, `res/values-zh-rCN/strings.xml` | +2 strings, −2 strings |
| `tests/android/unit/PnlTableTest.kt` | Update 2 tests, add the tests in §8.1 |
| `tests/android/instrumented/PnlTableDeviceTest.kt` | Update 2 tests, add the tests in §8.2, shot names `pnl-r8g-*` |

`PnlColumnSheet.kt` needs **no code change**. It iterates `prefs.order` and uses `col.label`, so the new column appears automatically.

Mockups (`1 CSS px = 1 dp`, `@2x` PNG in `mockups/png/`, fixture data from `PnlTableDeviceTest`, replay date 2026‑12‑09). The dashed blue outline marks the new column. The outline and the corner note are annotations, not UI.
- Default, cover 345 dp: [zh](mockups/round8g-pnl-default-cover-zh-dark.html) · [en](mockups/round8g-pnl-default-cover-en-dark.html)
- Default, inner 1100 dp (two-pane, 739 dp pane): [zh](mockups/round8g-pnl-default-inner-zh-dark.html) · [en](mockups/round8g-pnl-default-inner-en-dark.html)
- 编辑列 / Edit Columns sheet, cover: [zh](mockups/round8g-pnl-edit-sheet-cover-zh-dark.html) · [en](mockups/round8g-pnl-edit-sheet-cover-en-dark.html)
- Sorted by 开仓日期 ▴ and scrolled with 代码 frozen, cover zh: [html](mockups/round8g-pnl-sorted-open-date-cover-zh-dark.html)
- Sorted by Opened ▾, inner en: [html](mockups/round8g-pnl-sorted-open-date-inner-en-dark.html)

---

## 0. Decision Summary

| # | Requirement | Decision |
|---|---|---|
| 1 | Remove open-date line under ticker | The `symbol` cell shows the ticker only (`16sp` Bold, 1 line). Delete the `pnl_tag_opened_today` / `pnl_tag_opened_on` second line and both string resources. |
| 2 | More compact rows | Data rows go from `heightIn(min = 56.dp)` to **`heightIn(min = 48.dp)`** with **`4.dp`** vertical cell padding. The sticky header stays at **`44.dp`**. Horizontal padding does not change. Rows are 14 % denser and still meet the 48 dp touch target. |
| 3 | New open-date column | id **`open_date`**, enum `OPEN_DATE` placed between `AVG_COST` and `PRICE`. Label `开仓日期` / `Opened` (one resource: `pnl_col_open_date`). Width **96 / 64 / 140 dp** (default / min / max). Right-aligned, `13sp` Medium `tnum`, `color.text.secondary`. zh format **`2026/02/10`**, en format **`Feb 10, 2026`**. Today shows **`今日` / `Today`**. A missing or invalid date shows **`—`** and sorts last. Sorting is chronological: tapping an inactive header sorts ascending (oldest first); ties break by symbol A→Z. |
| 4 | Migrate saved layouts | Schema `version` goes from 1 to **2**. A stored payload with `version < 2` (or no `version` key, which describes every payload written by 8f) whose `order` lacks `open_date` gets `open_date` **inserted immediately after `avg_cost`, wherever `avg_cost` is**. It is visible and has no width override. Everything else in the layout is kept. Payloads with `version ≥ 2` are never re-inserted into. Writes always include `"version":2` (`encodeDefaults = true`). |

---

## 1. Requirement 1 — Single-Line Symbol Cell

Replace the `col.locked` branch of `HoldingCell` (`PnlTableCells.kt:70-79`) with:

```kotlin
if (col.locked) {
    Label(h.ticker.symbol, 16, p.text, weight = FontWeight.Bold)   // maxLines = 1, Ellipsis (Label default)
    return
}
```

- Delete the `Column { … }` wrapper and the `h.openedThisYear` / `h.mark.sameDay` second line.
- Delete the string resources **`pnl_tag_opened_today`** and **`pnl_tag_opened_on`** from `values/strings.xml` and `values-zh-rCN/strings.xml`. `PnlTableCells.kt:73-74` is their only reference; confirm with `grep -rn pnl_tag_opened src tests` before you delete them.
- Keep `Holding.openedThisYear`. `PortfolioScreen.kt:43` uses it for year-end requests, and `holding()` uses it for YTD.
- The ticker keeps its alignment: `padding(start = inset, end = 8.dp)`, `Alignment.CenterStart`.
- Long tickers (for example `BRK-B`, `SHOP.TO`, `0700.HK`) ellipsize in 1 line at `16sp`. The `76dp` default width gives a `54–56dp` text box, which fits 5–6 bold capitals. Users can widen the column up to `132dp` (8f §1.1).

---

## 2. Requirement 2 — Compact Rows: Exact Numbers

### 2.1 Values

| Element | 8f (current) | **8g** | Notes |
|---|---|---|---|
| Data row min height | `56.dp` | **`48.dp`** | `Box(Modifier.width(..).heightIn(min = 48.dp)…)` in `PnlHoldingRow` (`PnlHoldingsTable.kt:83`) |
| Data cell vertical padding | none (centered) | **`4.dp` top + `4.dp` bottom**, inside the 48 dp minimum | Add `vertical = 4.dp` to the existing `.padding(start = …, end = 8.dp)`. Modifier order: `width → heightIn(min = 48.dp) → testTag → padding(start, end, top = 4.dp, bottom = 4.dp)`. Large font scales then keep a 4 dp gap from the hairlines. |
| Data cell horizontal padding | `8dp` (`inset` start on `symbol`) | **unchanged** | 16 dp gutter between cells |
| Content alignment | Center vertical | **unchanged** | `CenterStart` for `symbol`, `CenterEnd` for all others |
| Row separator | `0.5dp` `Rule()` | **unchanged** | |
| Sticky header min height | `44.dp` | **`44.dp` (unchanged)** | See §2.2 |
| Header label | `11sp` SemiBold, `maxLines = 2` | **unchanged** | `Since open %` still wraps to 2 lines in en |
| Section header (`持仓明细` + `编辑`) | `40dp` row, `48dp` button | **unchanged** | |
| Fonts | ticker `16sp` Bold; numbers `13/13.5sp` | **unchanged** | Readability is kept. Only the row height shrinks. |

### 2.2 Rationale and Touch Targets

- **Why 48 dp and not 44 or 40 dp:** Every data row is one full-width click target that opens the detail screen. 48 dp is the Android and Material minimum touch target, and Accessibility Scanner flags clickable nodes shorter than 48 dp. With one line of content, a 16 sp ticker needs about 19 dp of line height. That leaves about 14.5 dp of air above and below, which still reads as a comfortable list row. 44 dp was considered and rejected: it is only 4 dp denser per row and fails the 48 dp guideline.
- **Why the header stays 44 dp:** The header is the densest gesture surface on the screen (tap to sort, long-press drag, divider resize). It also needs a 2-line label in en (`Since open %`, about 27 dp of text). Making it shorter would cost gesture reliability and save only 4 dp once per screen.
- **Font scale:** `heightIn(min = …)` lets rows grow. At 1.3×, the ticker is about 25 dp + 8 dp padding = 33 dp, so the row stays at 48 dp. At 2.0×, the ticker is about 38 dp + 8 dp = 46 dp, so the row is still 48 dp. Numbers still auto-shrink horizontally as described in 8f §6.

### 2.3 Density Gain (Same Data, Same Screens)

| Viewport | Holdings | 8f table body | **8g table body** | Saved |
|---|---:|---:|---:|---:|
| Fold cover `345 × 840` | 6 (fixture) | `6 × 56 = 336dp` | **`6 × 48 = 288dp`** | `48dp` (≈1 more row in view) |
| Fold inner `1100 × 840`, pane `739` | 6 | `336dp` | **`288dp`** | `48dp` |
| Either viewport | 20 | `1120dp` | **`960dp`** | `160dp` (≈3.3 more rows per screen of scroll) |

The `< 600dp` stacked-card layout was removed in 8f. Both widths use the same table, so these numbers apply to both.

---

## 3. Requirement 3 — `open_date` Column

### 3.1 Registry Entry

`PnlTablePrefs.kt`. Insert the new entry **between `AVG_COST` and `PRICE`**. `PnlColumn.defaults = entries.map { it.id }` then produces the required default order automatically.

```kotlin
enum class PnlColumn(val label: Int, val defaultWidth: Int, val minWidth: Int, val maxWidth: Int) {
    SYMBOL(R.string.pnl_col_symbol, 76, 64, 132),
    SHARES(R.string.pnl_col_shares, 72, 52, 140),
    AVG_COST(R.string.pnl_col_avg_cost, 80, 60, 148),
    OPEN_DATE(R.string.pnl_col_open_date, 96, 64, 140),   // NEW — id "open_date"
    PRICE(R.string.pnl_col_price, 78, 60, 148),
    …unchanged…
```

- `id` = `name.lowercase(Locale.ROOT)` = **`"open_date"`**. This id is persisted and appears in test tags (`pnlHeader_open_date`, `pnlCell_<SYM>_open_date`, `pnlColCheck_open_date`, `pnlColUp_open_date`, `pnlColDown_open_date`, `pnlDivider_open_date`). Never rename it.
- Not locked. It can be shown, hidden, reordered (sheet ↑/↓, header long-press drag, TalkBack custom actions), resized, and sorted, the same as every other movable column. 8f §3–§5 apply unchanged.
- **New default order (12 columns):** `代码 | 持股数量 | 均价 | 开仓日期 | 价格 | 持仓市值 | 当日盈亏 | 当日% | YTD盈亏 | YTD% | 开仓盈亏 | 开仓%`
  en: `Symbol | Shares | Avg Cost | Opened | Price | Mkt Value | Today P&L | Today % | YTD P&L | YTD % | Since open | Since open %`
  ids: `symbol, shares, avg_cost, open_date, price, market_value, today_pnl, today_pct, ytd_pnl, ytd_pct, open_pnl, open_pct`
- Default sort is still `market_value` descending. The hidden-sort fallback (8f §5.4) is unchanged.
- `代码` stays locked, gray, frozen, and at index 0. Nothing about it changes except the single line from §1.

**Width justification** (measured with Roboto at `13sp` Medium, `tnum`):

| Text | Width |
|---|---:|
| `May 30, 2026` (widest en month/day) | 78.3dp |
| `Feb 10, 2026` | 75.0dp |
| `2026/02/10` (every zh value is the same width) | 69.4dp |
| `今日` / `Today` | 26.0 / 34.6dp |
| Header `开仓日期 ▾` / `Opened ▾` at `11sp` | about 56 / 50dp |

Default **96 dp** = 80 dp text box + 2 × 8 dp padding. All en and zh dates fit at full `13sp` at font scale 1.0. **Min 64 dp** (48 dp text box) still fits the compact forms `2/10/26` (34.5 dp) and `26/02/10` (40.0 dp) at `9.5sp`. **Max 140 dp** matches `shares`.

**Default width budget:** the sum is 910 + 96 = **1006 dp**, plus a 16 dp trailing inset.

| Viewport | Scroll region (viewport − 76) | First screen shows |
|---|---:|---|
| Fold cover `345` | 269dp | 代码 + 持股数量 + 均价 + 开仓日期 (248 dp) + **21 dp peek of 价格** |
| Phone `393` | 317dp | …+ 开仓日期 + 69 of 78 dp of 价格 |
| Two-pane portrait pane `515` | 439dp | …through 持仓市值 + 17 dp peek of 当日盈亏 |
| Inner `1100` two-pane landscape, pane `739` | 663dp | 代码 through **当日%** (8 full columns) + **77 dp peek of YTD盈亏** |

On the cover, 价格 moves off the first screen. That is a direct result of the requested order, and it leaves a clear scroll cue (the peek). Users who prefer price can move 开仓日期 right or hide it.

### 3.2 How `Holding` Exposes the Date

`Portfolio.kt`. Add a **body property**, so the constructor, `holding()`, and the tests' `.copy()` calls do not change:

```kotlin
internal data class Holding(/* unchanged constructor */) {
    /** Position open date; null when entryDate is blank or not a real yyyy-MM-dd date. */
    val openDate: LocalDate? = parseIsoDate(position.entryDate)
}

internal fun parseIsoDate(raw: String?): LocalDate? =
    raw?.trim()?.takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
```

- The source is `position.entryDate`, which `PositionEditor` writes in ISO `yyyy-MM-dd` (`LocalDate.toString()`). With lots ([round8g-lots-edit-table.md §2.2](round8g-lots-edit-table.md)), `position` is the merged view and `entryDate = min(lot.date)`, so this is the **earliest lot date**. Lot dates are mandatory and always valid ISO, so after migration `openDate` is null only for hand-corrupted data.
- `LocalDate.parse` uses `ISO_LOCAL_DATE` with the STRICT resolver. So `""`, `"garbage"`, `"2026-02-30"`, `"2026-2-10"`, and `"+12026-01-01"` (length ≠ 10) all become **`null`**.
- A body property is not part of `equals`/`hashCode`. That is correct, because it is fully derived from `position`.
- The sort key adds one branch to `PnlColumn.number()`:
  ```kotlin
  OPEN_DATE -> h.openDate?.toEpochDay()?.toDouble()
  ```
  The trailing `.takeIf(Double::isFinite)` still applies, and epoch days are always finite.

### 3.3 Cell Format, "Today", Invalid Dates

New pure helper in `PnlTableCells.kt`. It is unit-testable because it has no `Context` and no `Locale.getDefault()`:

```kotlin
private val zhDate = DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.SIMPLIFIED_CHINESE)
private val zhDateCompact = DateTimeFormatter.ofPattern("yy/MM/dd", Locale.SIMPLIFIED_CHINESE)
private val enDate = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val enDateCompact = DateTimeFormatter.ofPattern("M/d/yy", Locale.US)

/** Display candidates, widest first, for the auto-shrink ladder. */
internal fun openDateTexts(date: LocalDate?, today: LocalDate, chinese: Boolean, todayLabel: String): List<String> = when {
    date == null -> listOf("—")
    date == today -> listOf(todayLabel)
    chinese -> listOf(date.format(zhDate), date.format(zhDateCompact))
    else -> listOf(date.format(enDate), date.format(enDateCompact))
}

/** Full spoken date for TalkBack. */
internal fun openDateSpoken(date: LocalDate, chinese: Boolean): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
        .withLocale(if (chinese) Locale.SIMPLIFIED_CHINESE else Locale.US))
```

| Case | zh-CN | en |
|---|---|---|
| Normal (primary) | **`2026/02/10`** | **`Feb 10, 2026`** |
| Compact (Tier 2, only if the primary does not fit at `9.5sp`) | `26/02/10` | `2/10/26` |
| `openDate == h.date` (position opened on the current trade date) | **`今日`** | **`Today`** |
| `openDate == null` (blank or invalid `entryDate`) | `—` | `—` |
| Future date (`openDate > h.date`, for example a timezone edge) | shown as a normal date | shown as a normal date |

**Format choices:**
- **zh `yyyy/MM/dd`:** Positions span several years, so the year must always be shown. A plain `2/10` would be ambiguous for a position opened in 2025 and one opened in 2026. Zero padding plus `tnum` makes every zh value exactly the same width, so the right-aligned column lines up character for character and is easy to scan or compare down the column. `2026/02/10` is a standard numeric form on the mainland. The app's long form `2026年2月10日` (from `dateFormat("MMM d, yyyy")`) is about 90 dp, too wide for a compact column. Do **not** route through `Locale.dateFormat()`: its `"MMM d, yyyy"` mapping turns into `yyyy年M月d日`.
- **en `MMM d, yyyy`:** This is the format the app already uses for position dates (`PositionCard.kt:59,116,165`). The month name avoids the M/D versus D/M ambiguity of all-numeric dates, and the 4-digit year is unambiguous. `2/10/26` is used only as the Tier 2 fallback for narrow widths.
- **"Today":** The 8f second line told users when a position was opened today, because Today P&L then uses the average cost as its basis. A word keeps that signal. `今日` / `Today` still sorts as the newest date because sorting uses `openDate`, not the text. "Today" means `openDate == h.date`, where `h.date` is the venue trade date that `holding()` already receives. It does not use `h.mark.sameDay`, which is `false` whenever `market == null`.

**Rendering** (a new branch in `HoldingCell`, placed **before** the `raw == null && loading` LoadingBar check, because the date is local data and never shows a loading bar):

```kotlin
if (col == PnlColumn.OPEN_DATE) {
    val chinese = locale.language == "zh"
    val todayLabel = ctx.getString(R.string.pnl_open_date_today)
    val texts = remember(h.openDate, h.date, chinese, todayLabel) { openDateTexts(h.openDate, h.date, chinese, todayLabel) }
    val spoken = ctx.getString(col.label) + ", " + when (val d = h.openDate) {
        null -> ctx.getString(R.string.pnl_unavailable_a11y)
        h.date -> todayLabel + ", " + openDateSpoken(d, chinese)
        else -> openDateSpoken(d, chinese)
    }
    FitText(texts, base = 13f, FontWeight.Medium,
        color = if (h.openDate == null) p.market(null, false).stroke /* tertiary */ else p.secondary, spoken)
    return
}
```

Factor the existing `BoxWithConstraints` + `TextMeasurer` ladder (`PnlTableCells.kt:101-125`) into a private `FitText(texts, base, weight, color, spoken)` composable. Then numeric cells and the date cell share one implementation. Numeric behaviour must stay byte-identical.

| Property | Value |
|---|---|
| Alignment | **End** (right), the same as every movable column. The header label is also right-aligned (already the code path for `!col.locked`). In en, right alignment lines up the years. In zh, every value is the same width, so alignment does not matter. |
| Font | `13sp` Medium, `fontFeatureSettings = "tnum"`, 1 line |
| Color | `color.text.secondary` (`p.secondary`: `#8E8E93` dark / `#6C6C70` light) for dates and for `今日`/`Today`. `—` uses `color.text.tertiary` (`p.market(null, …).stroke`). The cell is never gain-colored and never affected by `invertGainLoss`. |
| Auto-shrink | Tier 1: the primary text from `13sp` down to `9.5sp` in `0.5sp` steps. Tier 2: the compact text from `13sp` down to `9.5sp`. Tier 3: the last candidate at `9.5sp` with `TextOverflow.Ellipsis` and `clipToBounds()`. This is the same algorithm as 8f §6.1. `今日`/`Today`/`—` have one candidate only. |
| TalkBack `contentDescription` | en `"Opened, February 10, 2026"`, `"Opened, Today, December 9, 2026"`, `"Opened, unavailable"`. zh `"开仓日期, 2026年2月10日"`, `"开仓日期, 今日, 2026年12月9日"`, `"开仓日期, 暂无数据"`. The `", "` separator matches the existing numeric cells. The full date is always spoken, even when the compact text is displayed. |
| Header TalkBack | Unchanged 8f pattern with the new label, for example `"Opened, not sorted"` / `"开仓日期，升序排列"`. Custom actions (move left/right, hide, widen/narrow) apply automatically. |
| Loading state | None. The date is always available immediately. |

Worked auto-shrink examples (font scale 1.0):

| Width (text box) | Value | Renders | Size | Tier |
|---|---|---|---:|---|
| 96 (80) | `May 30, 2026` | `May 30, 2026` | 13sp | 1 |
| 80 (64) | `Feb 10, 2026` | `Feb 10, 2026` | 11sp | 1 (shrunk) |
| 64 (48) | `Feb 10, 2026` | `2/10/26` | 13sp (47.2dp at 13sp ≤ 48) | 2 |
| 64 (48) | `2026/02/10` | `26/02/10` | 11.0sp | 2 |

### 3.4 Sort Comparator

No new comparator code is needed. `PnlTablePrefs.sorted()` already does:

```kotlin
compareBy<Holding> { col.number(it) == null }          // nulls (invalid/missing date) LAST in both directions
    .then(if (sortAscending) numbers else numbers.reversed())
    .then(symbols)                                       // tie-breaker: symbol uppercase(Locale.ROOT) ASCENDING, both directions
```

With `OPEN_DATE.number(h) = openDate.toEpochDay().toDouble()`:
- **First tap on `开仓日期` / `Opened`** → `sortAscending = true` → **oldest first (▴)**. This is the universal 8f rule: an inactive header sorts ascending.
- **Second tap** → descending → newest first (▾). `今日` rows come first.
- **Third tap** → default sort `持仓市值 ▾` restored and saved ([round8g-chart-sort-fixes.md §2](round8g-chart-sort-fixes.md)).
- **Null or invalid dates** are always at the bottom, in both directions.
- **Same date** → symbol A→Z in both directions. This matches every other column, and the rows stay stable across quote refreshes.
- The choice persists to DataStore immediately (`sortColumn = "open_date"`), as in 8f.

Fixture order (replay date 2026‑12‑09): ascending **NVDA (2024/06/03), QQQ (2024/11/20), VOO (2025/03/14), TSLA (2025/12/01), AAPL (2026/02/10), AMD (今日)**. Descending is the exact reverse.

### 3.5 Strings

Use **one resource** for the label. Header, Edit Columns sheet row, sort `contentDescription`, sheet ↑/↓ descriptions, TalkBack cell prefix, drag ghost, and locked announcements all reuse it through `col.label`.

| Key | `values/strings.xml` (en) | `values-zh-rCN/strings.xml` | Use |
|---|---|---|---|
| `pnl_col_open_date` | `Opened` | `开仓日期` | Column label (all surfaces) |
| `pnl_open_date_today` | `Today` | `今日` | Date cell when `openDate == h.date` |
| ~~`pnl_tag_opened_today`~~ | **delete** | **delete** | Was the second line under the ticker |
| ~~`pnl_tag_opened_on`~~ | **delete** | **delete** | Was the second line under the ticker |

Place the two new keys right after `pnl_col_avg_cost` in both files. No other strings change. `pnl_edit_columns_subtitle` and the other sheet strings are reused as they are.

---

## 4. Requirement 4 — DataStore Migration (`pnlTable.v1`, schema 1 → 2)

The DataStore **key name stays `pnlTable.v1`**. Only the JSON `version` field changes. The key suffix is a namespace, not the schema version, and keeping the key avoids an orphaned value.

### 4.1 Why the Raw `version` Must Be Read Explicitly

`MarketStore` uses `Json { ignoreUnknownKeys = true }`, which has **`encodeDefaults = false`**. So every payload written by 8f **omits `"version"`** (it was equal to the default, 1). It also omits `"order"` if the order was default, and so on. If the Kotlin default became `version = 2` and decoding were naive, a stored custom 8f order would decode as v2. Migration would be skipped and `open_date` would be appended at the end. That is wrong. Therefore:

1. When decoding, **a missing `"version"` key means version 1.**
2. When encoding, **always write every field**, including `"version":2`. Use a dedicated codec with `encodeDefaults = true`. From then on, "missing" can only mean "written by 8f or earlier".

### 4.2 Code (`PnlTablePrefs.kt`)

```kotlin
@Serializable
data class PnlTablePrefs(
    val version: Int = VERSION,                 // was 1
    val order: List<String> = PnlColumn.defaults,
    val hidden: Set<String> = emptySet(),
    val widthsDp: Map<String, Int> = emptyMap(),
    val sortColumn: String = PnlColumn.MARKET_VALUE.id,
    val sortAscending: Boolean = false,
) {
    fun normalized(): PnlTablePrefs {
        val known = PnlColumn.byId
        val symbol = PnlColumn.SYMBOL.id
        val openDate = PnlColumn.OPEN_DATE.id
        // Migration 1 -> 2: decided on the RAW stored order, before any normalization.
        val insertOpenDate = version < 2 && openDate !in order
        val base = (listOf(symbol) + order.filter(known::containsKey) +
            PnlColumn.defaults.filterNot { insertOpenDate && it == openDate }).distinct()
        val ordered = if (!insertOpenDate) base
            else base.toMutableList().apply { add(indexOf(PnlColumn.AVG_COST.id) + 1, openDate) }
        val hiddenIds = hidden.intersect(known.keys) - symbol - (if (insertOpenDate) setOf(openDate) else emptySet())
        val widths = widthsDp.mapNotNull { (id, width) ->
            val col = known[id] ?: return@mapNotNull null
            if (insertOpenDate && id == openDate) return@mapNotNull null
            val clamped = width.coerceIn(col.minWidth, col.maxWidth)
            if (clamped == col.defaultWidth) null else id to clamped
        }.toMap()
        val fallback = if (PnlColumn.MARKET_VALUE.id in hiddenIds) symbol else PnlColumn.MARKET_VALUE.id
        val sort = sortColumn.takeIf { it in known && it !in hiddenIds } ?: fallback
        return copy(version = VERSION, order = ordered, hidden = hiddenIds, widthsDp = widths,
            sortColumn = sort, sortAscending = if (sort == sortColumn) sortAscending else sort == symbol)
    }
    // width/resize/sort/toggle/move/sorted: unchanged

    companion object {
        const val VERSION = 2
        private val codec = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        /** Never throws. null -> defaults; corrupt -> defaults; missing "version" -> treated as 1. */
        fun decode(raw: String?): PnlTablePrefs {
            if (raw == null) return PnlTablePrefs()
            return try {
                val obj = codec.parseToJsonElement(raw).jsonObject
                val versioned = if ("version" in obj) obj else JsonObject(obj + ("version" to JsonPrimitive(1)))
                codec.decodeFromJsonElement(serializer(), versioned).normalized()
            } catch (_: IllegalArgumentException) {   // includes SerializationException and non-object JSON
                PnlTablePrefs()
            }
        }
        fun encode(prefs: PnlTablePrefs): String = codec.encodeToString(serializer(), prefs)
    }
}
```

`MarketStore.kt`:

```kotlin
private fun Preferences.pnlTable() = PnlTablePrefs.decode(this[pnlTableKey])

suspend fun updatePnlTable(transform: (PnlTablePrefs) -> PnlTablePrefs) {
    data.edit { prefs ->
        val current = prefs.pnlTable()
        val next = transform(current).normalized()
        if (next != current) prefs[pnlTableKey] = PnlTablePrefs.encode(next)
    }
}
```

**Remove the `try { read(...) } catch (SerializationException)` block. `decode` now owns error handling.**

### 4.3 Algorithm (Normative)

On every read (`decode`) and every write (`updatePnlTable` → `normalized`):

1. **Decode.** If `raw == null`, return `PnlTablePrefs()` (v2 default, 12 columns). If `raw` is not a JSON object, or any field has the wrong type, return `PnlTablePrefs()`. If the `"version"` key is absent, set it to 1.
2. **Legacy test.** `insertOpenDate = version < 2 && "open_date" ∉ rawOrder`. `rawOrder` is the stored list as decoded, before unknown ids are removed or missing ids appended. Versions ≤ 0 count as legacy.
3. **Base order** (8f rules): `symbol` first, then known ids from `rawOrder` in order with the first occurrence kept, then any missing ids in default relative order. **When `insertOpenDate` is true, `open_date` is left out of the append.**
4. **Insert** (only if `insertOpenDate`): put `open_date` **immediately after `avg_cost`'s index in the base order.**
   - If the user moved `avg_cost`, `open_date` follows it there.
   - If `avg_cost` is hidden, it keeps its position and stays hidden. `open_date` is placed right after it and is **visible**.
   - If `avg_cost` was absent from `rawOrder` (only possible for hand-edited or truncated data, because 8f always wrote all 11 ids), step 3 re-appends `avg_cost` at its default relative position among the missing ids. `open_date` goes right after it. `avg_cost` is always present after step 3, so the insert can never fail.
5. **Hidden**: keep known ids except `symbol`. If `insertOpenDate`, also remove `open_date`, so the new column is visible by default.
6. **Widths**: clamp and keep sparse (8f). If `insertOpenDate`, drop any `open_date` width, so there is no override.
7. **Sort**: 8f validity and fallback rules, unchanged. A legacy sort (for example `today_pct` desc) is kept.
8. **Version**: always set `version = 2` in the output.

Properties that follow from the algorithm:
- **Idempotent:** `x.normalized().normalized() == x.normalized()`, because the output is v2 and is never migrated again. Also `decode(encode(decode(r))) == decode(r)`.
- **v2 layouts are never re-inserted into.** If a v2 user hid `open_date`, it stays hidden at its position. If they moved it, it stays where they put it. If a v2 payload is missing `open_date` from `order` (corrupt or hand-edited), the generic 8f rule appends it at the **end**. It is not placed after `avg_cost`, because the user-facing migration happens only once, at the 1 → 2 boundary.
- **A legacy payload that already contains `open_date` in `rawOrder`** (hand-crafted) is respected exactly where it is.
- **Read-time migration, lazy write.** The stored string stays v1 until the user's first table mutation (sort tap, toggle, move, resize, reset). Every read migrates it the same way in the meantime, so the user always sees the migrated layout. A mutation writes a full v2 payload. After that, hiding or moving `open_date` persists, and nothing re-inserts it.
- **Forward compatibility:** a payload with `version > 2` from a future build (for example after a downgrade) is treated as current. Unknown keys are ignored, unknown column ids are removed, any missing known id is appended at the end, and the next write records `version = 2`. If an even newer build later reads that v2 payload, that build's own `< 3` migration runs again. That is safe, because it only inserts ids that are missing.
- **Corrupt data** (`{broken`, `[]`, `42`, `"x"`, `{"version":"two"}`, `{"order":5}`) → `PnlTablePrefs()` (default v2). No crash. This matches 8f behaviour.

### 4.4 Migration Test Cases (Unit; `PnlTableTest.kt`)

Notation: `D11` = the 8f default list `[symbol, shares, avg_cost, price, market_value, today_pnl, today_pct, ytd_pnl, ytd_pct, open_pnl, open_pct]`. `D12` = the new default (D11 with `open_date` after `avg_cost`). Every expected result has `version == 2`.

| # | Stored raw JSON (`pnlTable.v1`) | Expected `order` | Expected other fields |
|---|---|---|---|
| M1 | *absent* (fresh install or upgrade from ≤0.1.8) | `D12` | `== PnlTablePrefs()` |
| M2 | `{"sortColumn":"symbol","sortAscending":true}` (8f: default order omitted) | `D12` | sort `symbol ▴` kept |
| M3 | `{"order":D11}` (no version) | `D12` | hidden ∅, widths ∅ |
| M4 | `{"version":1,"order":D11}` | `D12` | same as M3 |
| M5 | `{"order":[symbol,avg_cost,today_pct,shares,price,market_value,today_pnl,ytd_pnl,ytd_pct,open_pnl,open_pct]}` | `[symbol,avg_cost,open_date,today_pct,shares,price,market_value,today_pnl,ytd_pnl,ytd_pct,open_pnl,open_pct]` | — |
| M6 | `{"order":[symbol,shares,price,market_value,today_pnl,today_pct,ytd_pnl,ytd_pct,open_pnl,open_pct,avg_cost]}` (avg_cost last) | `[…,open_pct,avg_cost,open_date]` | — |
| M7 | 8f sample: `{"order":[symbol,today_pct,shares,avg_cost,price,…],"hidden":["avg_cost"],"widthsDp":{"market_value":116},"sortColumn":"today_pct","sortAscending":false}` | `[symbol,today_pct,shares,avg_cost,open_date,price,market_value,today_pnl,ytd_pnl,ytd_pct,open_pnl,open_pct]` | hidden `{avg_cost}` (open_date **visible**), widths `{market_value:116}`, sort `today_pct ▾` |
| M8 | `{"order":[symbol,price,shares]}` (avg_cost absent, truncated) | `[symbol,price,shares,avg_cost,open_date,market_value,today_pnl,today_pct,ytd_pnl,ytd_pct,open_pnl,open_pct]` | — |
| M9 | `{"order":[symbol,shares,open_date,avg_cost,…D11 rest]}` (no version, open_date already present) | unchanged (open_date stays at index 2) | — |
| M10 | `{"order":D11,"hidden":["open_date"],"widthsDp":{"open_date":120}}` (no version) | `D12` | hidden ∅, widths ∅ (migration forces visible and default width) |
| M11 | `{"version":2,"order":[…D12 without open_date…, open_date]}` (user moved it to the end) | unchanged (open_date last) | — |
| M12 | `{"version":2,"order":D12,"hidden":["open_date"]}` | `D12` | hidden `{open_date}` kept |
| M13 | `{"version":2,"order":D12,"hidden":["open_date"],"sortColumn":"open_date","sortAscending":true}` | `D12` | sort falls back to `market_value ▾` (8f §5.4) |
| M14 | `{"version":2,"order":D11}` (v2 but open_date missing) | `D11 + [open_date]` (appended at **end**) | — |
| M15 | `{"version":99,"order":["dividend",…D12],"hidden":["dividend"],"futureKey":1}` | `D12` | `dividend` removed, version → 2 |
| M16 | `{"version":0,"order":D11}` | `D12` | treated as legacy |
| M17 | `{broken`, `[]`, `42`, `"x"`, `{"version":"two"}`, `{"order":5}` | `D12` | `== PnlTablePrefs()` |
| M18 | `{"version":2,"order":D12,"sortColumn":"open_date","sortAscending":false}` | `D12` | sort `open_date ▾` kept |

Plus these property assertions for **every** row above:
- `decode(raw).normalized() == decode(raw)` (idempotent).
- `decode(encode(decode(raw))) == decode(raw)` (round-trip).
- `encode(decode(raw))` contains `"version":2` and an `"order"` array of 12 ids.

---

## 5. Edit Columns Sheet (编辑列)

There is no code change. The required behaviour follows from the 8f sheet with 12 entries:
- Row order follows `prefs.order`. With defaults, `开仓日期` / `Opened` is **row 3**, below `均价` / `Avg Cost` (see the [zh mockup](mockups/png/round8g-pnl-edit-sheet-cover-zh-dark.png)).
- The checkbox (`pnlColCheck_open_date`) toggles visibility. ↑ `pnlColUp_open_date` and ↓ `pnlColDown_open_date` move it. The label row also toggles it.
- ↓ is disabled at `index == order.lastIndex` (now 11).
- `恢复默认` / `Reset to Default` → `PnlTablePrefs()` → D12, everything visible, sort `market_value ▾`.
- The sheet now holds 13 rows (12 columns + reset). On the 840 dp cover it scrolls inside its `LazyColumn`. `开仓日期` is near the top, so it is visible without scrolling.

---

## 6. Accessibility & Performance (Delta)

- Each row is one line, 48 dp tall, and clickable across its full width. It passes the Accessibility Scanner touch-target check.
- The date cell always speaks the full long-form date (§3.3). The header uses the standard sorted/not-sorted descriptions.
- **0 idle frames:** the date cell has no animation, no `LaunchedEffect`, and no ticker. `remember` is keyed on `(openDate, date, chinese, todayLabel)`, so quote ticks do not re-measure it. `IdleRedrawTest.measure("pnl")` must still record `0` frames.
- `IdleRedrawTest` swipes 3 times to reach `Since open %`. The table is 96 dp wider, which is still within 3 swipes on the default emulator. If it is not, change `repeat(3)` to `repeat(4)`. Do not change any threshold.

---

## 7. Implementation Checklist (Ordered)

1. `strings.xml` (en and zh): add `pnl_col_open_date` and `pnl_open_date_today`; delete `pnl_tag_opened_today` and `pnl_tag_opened_on`.
2. `Portfolio.kt`: add `parseIsoDate()` and the `Holding.openDate` body property.
3. `PnlTablePrefs.kt`: add the `OPEN_DATE` entry after `AVG_COST`, the `number()` branch, `VERSION = 2`, the migration in `normalized()`, and `decode`/`encode` (§4.2). Add imports: `kotlinx.serialization.json.*`.
4. `MarketStore.kt`: switch `pnlTable()` and `updatePnlTable` to `decode`/`encode`.
5. `PnlTableCells.kt`: single-line symbol cell; `openDateTexts`/`openDateSpoken`; factor out `FitText`; add the `OPEN_DATE` branch before the LoadingBar check.
6. `PnlHoldingsTable.kt:83`: change `heightIn(min = 56.dp)` to `heightIn(min = 48.dp)` and add `top = 4.dp, bottom = 4.dp` to the padding.
7. Tests (§8). Build, then run unit tests, instrumented tests, and `IdleRedrawTest`.
8. Do **not** bump `versionName`/`versionCode`. They stay 0.1.9 / 10.

---

## 8. Tests

### 8.1 Unit — `tests/android/unit/PnlTableTest.kt`

**Update existing tests:**
- `orderWidthsAndVisibilityNormalize`: the input has `version = 99`, so it is not legacy. Expected order: `["symbol","price","shares","avg_cost","open_date","market_value","today_pnl","today_pct","ytd_pnl","ytd_pct","open_pnl","open_pct"]`. Expected `prefs.version` is **`2`**. The other assertions do not change.
- `rawMetricsSortIndependentlyWithMissingLastAndAlphabeticalTies`: the arrays are indexed by `PnlColumn.entries`. Insert **`"ABCZ"` at index 3 in both** `ascending` and `descending`: all four rows share `entryDate "2025-01-03"`, so the symbol tie-breaker gives A, B, C, Z in both directions.
- `storeSurvivesReopenAndCorruptValues`: no logic change. It must pass with `PnlTablePrefs()` now being v2 with 12 columns.

**Add:**
1. `defaultsIncludeOpenDateAfterAvgCost`: `PnlColumn.defaults == D12`; `PnlColumn.OPEN_DATE.id == "open_date"`; widths are `96/64/140`; `PnlTablePrefs().version == 2`; `PnlTablePrefs().normalized() == PnlTablePrefs()`; `PnlColumn.OPEN_DATE.label == R.string.pnl_col_open_date`.
2. `migratesV1LayoutsInsertingOpenDateAfterAvgCost`: table-driven over **M1–M18** (§4.4) through `PnlTablePrefs.decode(raw)`, plus the three property assertions.
3. `storeMigratesLegacyPayloadOnceAndRespectsLaterHide`: uses a temporary `PreferenceDataStoreFactory` file.
   1. Write the raw M7 string directly with `data.edit { it[stringPreferencesKey("pnlTable.v1")] = … }`.
   2. `store.state.first().pnlTable.order[4] == "open_date"`.
   3. `store.updatePnlTable { it.toggle(PnlColumn.OPEN_DATE) }`. The raw string now contains `"version":2` and `"open_date"` in `hidden`.
   4. Reopen a new `MarketStore`. `open_date` is still hidden and still at index 4 (not re-inserted and not moved).
   5. `updatePnlTable { it.move(PnlColumn.OPEN_DATE, "open_pct") }`, then reopen. The position is kept.
4. `openDateSortsChronologicallyWithInvalidLastAndSymbolTies`: build rows with `holding(...)` (as in the existing sort test) with `entryDate`s B=`2025-03-14`, D=`2024-06-03`, A=`2025-03-14`, E=`""`, F=`2026-02-30`, G=`garbage`. `sortColumn = "open_date"`:
   - ascending → `"DABEFG"`
   - descending → `"ABDEFG"`

   Also assert `PnlTablePrefs().sort(PnlColumn.OPEN_DATE).sortAscending == true` (first tap = oldest first).
5. `parseIsoDateIsStrict`: `"2026-02-10"` → `LocalDate(2026,2,10)`. `""`, `" "`, `"garbage"`, `"2026-02-30"`, `"2026-2-10"`, `"+12026-01-01"`, `null` → `null`.
6. `openDateTextsPerLocale` (today = `2026-12-09`):
   - zh `2026-02-10` → `["2026/02/10","26/02/10"]`
   - en → `["Feb 10, 2026","2/10/26"]`
   - date == today → `["今日"]` / `["Today"]` (with the label passed in)
   - `null` → `["—"]`
   - `openDateSpoken(2026-02-10, true) == "2026年2月10日"`
   - `openDateSpoken(2026-02-10, false) == "February 10, 2026"`

### 8.2 Instrumented — `tests/android/instrumented/PnlTableDeviceTest.kt`

Change the shot directory to `File(app.filesDir, "round8g")` and the prefix to `"pnl-r8g-$name"`. The fixture stays as it is: AMD `2026-12-09` = 今日/Today, and the replay date is 2026‑12‑09.

**Update existing tests** (open_date now sits between avg_cost and price, 96 dp wide):
- `editorHidesMovesRestoresAndResets`: `repeat(2) { pnlColUp_price }` → **`repeat(3)`**. Price is now at index 4.
- `headerDragReordersAndDividerDragResizes` (1100 dp): drag deltas **`-270f` → `-366f`** for `market_value` and **`-440f` → `-536f`** for `today_pct`. Both columns moved right by 96 dp. The other assertions do not change.
- `defaultsLabelsAndEditorAtFoldWidths`: no change. It iterates `PnlColumn.entries`, so it now also checks `pnlHeader_open_date`.

**Add** (each runs at **345 and 1100 dp**, **zh and en**, unless noted):

1. `rowsAreSingleLineAndCompact`:
   - `ui.onAllNodes(hasAnyAncestor(hasTestTag("pnlCell_AAPL_symbol")) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).assertCountEquals(1)`. Its text is `"AAPL"`.
   - `onNodeWithText("2/10 开仓")`, `"今日开仓"`, `"Opened Feb 10"`, and `"Opened today"` → `assertDoesNotExist()`.
   - `bounds("pnlCell_VOO_symbol").height == 48 * density` (±1 px). `bounds("pnlHeader_symbol").height == 44 * density` (±1 px).
   - `bounds("pnlScrollRow_NVDA").top - bounds("pnlScrollRow_VOO").top == 48.5 * density` (±1.5 px; row + 0.5 dp rule; default sort VOO then NVDA).
2. `openDateColumnDefaultPositionAndFormat`:
   - Left-to-right: `bounds(pnlHeader_avg_cost).right ≤ bounds(pnlHeader_open_date).left + 1` and `bounds(pnlHeader_open_date).right ≤ bounds(pnlHeader_price).left + 1`.
   - `pnlHeader_open_date` width is `96 * density` (±1.1).
   - The header `contentDescription` contains `开仓日期` / `Opened`.
   - Cell text: `pnlCell_AAPL_open_date` is `2026/02/10` / `Feb 10, 2026`. `pnlCell_AMD_open_date` is `今日` / `Today`. `pnlCell_NVDA_open_date` is `2024/06/03` / `Jun 3, 2024`.
   - Cell `contentDescription` for AAPL: `"开仓日期, 2026年2月10日"` / `"Opened, February 10, 2026"`.
   - No text layout overflows: use the `GetTextLayoutResult` pattern from the existing narrow-money test.
   - At 345 dp, `pnlHeader_open_date` is fully displayed without scrolling.
   - Shot: `default-{cover|inner}-{zh|en}`.
3. `editSheetShowsTogglesAndReordersOpenDate` (345 and 1100, zh and en for the shots; the toggle logic can run in zh only):
   - Open `pnlEditColumns`. `pnlColCheck_open_date` is on and enabled. Its label text `开仓日期` / `Opened` is displayed. Shot: `edit-sheet-{cover|inner}-{zh|en}`.
   - Tap `pnlColCheck_open_date` → `until { "open_date" in it.hidden }`. Close the sheet. `pnlHeader_open_date` does not exist.
   - Reopen and re-check it → `pnlHeader_open_date` is displayed again at the same position.
   - Tap `pnlColUp_open_date` → `until { it.order[2] == "open_date" }`. Close the sheet. `pnlHeader_open_date.left < pnlHeader_avg_cost.left`.
   - Tap `pnlColDown_open_date` twice → `order[4] == "open_date"`.
   - `scenario.recreate()` → the order persists, and `open_date` is **not** moved back after `avg_cost`.
   - Reset → `until { it == PnlTablePrefs() }`.
4. `openDateHeaderSortsChronologically`:
   - Tap `pnlHeader_open_date` → `until { it.sortColumn == "open_date" && it.sortAscending }`. The row `top` order is **NVDA < QQQ < VOO < TSLA < AAPL < AMD**. `contentDescription` contains `升序排列` / `sorted ascending`. Shot: `sorted-open-date-{cover|inner}-{zh|en}`.
   - Tap again → descending: **AMD < AAPL < TSLA < VOO < QQQ < NVDA**.
   - `scenario.recreate()` → `open_date ▾` persists.
5. `scrolledTableKeepsSymbolFrozenWithOpenDate`:
   - Record `frozen = bounds("pnlHeader_symbol").left`.
   - Swipe `pnlScrollRow_VOO` left until `pnlHeader_open_pct` is displayed (at most 4 swipes).
   - Assert `pnlHeader_symbol.left == frozen` and `pnlCell_VOO_symbol.left == frozen` (±0.5).
   - Assert `pnlCell_VOO_open_pct.left == pnlHeader_open_pct.left` (±0.5), pixel-locked.
   - At 345 dp, assert `pnlHeader_open_date` is no longer displayed (scrolled under the frozen column).
   - Shot: `scrolled-frozen-{cover|inner}-{zh|en}`.
   - Then swipe right until `pnlHeader_open_date` is displayed and assert `pnlCell_VOO_open_date.left == pnlHeader_open_date.left` (±0.5).
6. `IdleRedrawTest` (existing): it must still report **0 frames** on the P&L page after the sort tap and the horizontal swipes (§6).

### 8.3 Shot List (16 device captures, `releaseShots=yes`, Dark, output `filesDir/round8g/`)

| # | File | Width | Locale | State |
|---:|---|---|---|---|
| 1 | `pnl-r8g-default-cover-zh.png` | 345 × 840 | zh-CN | Default 12-col table, 48 dp single-line rows, `持仓市值 ▾`, `开仓日期` right after `均价`, AMD shows `今日` |
| 2 | `pnl-r8g-default-cover-en.png` | 345 × 840 | en | Same; `Opened`, `Feb 10, 2026`, `Today` |
| 3 | `pnl-r8g-default-inner-zh.png` | 1100 × 840 | zh-CN | Two-pane; 代码…当日% fully visible + peek of YTD盈亏 |
| 4 | `pnl-r8g-default-inner-en.png` | 1100 × 840 | en | Same, en |
| 5 | `pnl-r8g-edit-sheet-cover-zh.png` | 345 × 840 | zh-CN | 编辑列 sheet; `开仓日期` row 3 checked, ↑↓ enabled |
| 6 | `pnl-r8g-edit-sheet-cover-en.png` | 345 × 840 | en | Edit Columns; `Opened` row 3 |
| 7 | `pnl-r8g-edit-sheet-inner-zh.png` | 1100 × 840 | zh-CN | Sheet (540 dp max width) over the two-pane layout |
| 8 | `pnl-r8g-edit-sheet-inner-en.png` | 1100 × 840 | en | Same, en |
| 9 | `pnl-r8g-sorted-open-date-cover-zh.png` | 345 × 840 | zh-CN | `开仓日期 ▴`; NVDA first … AMD last |
| 10 | `pnl-r8g-sorted-open-date-cover-en.png` | 345 × 840 | en | `Opened ▴` |
| 11 | `pnl-r8g-sorted-open-date-inner-zh.png` | 1100 × 840 | zh-CN | `开仓日期 ▴` |
| 12 | `pnl-r8g-sorted-open-date-inner-en.png` | 1100 × 840 | en | `Opened ▴` |
| 13 | `pnl-r8g-scrolled-frozen-cover-zh.png` | 345 × 840 | zh-CN | Scrolled to the end; 代码 frozen with shadow; `开仓盈亏 \| 开仓%` visible |
| 14 | `pnl-r8g-scrolled-frozen-cover-en.png` | 345 × 840 | en | Same, en |
| 15 | `pnl-r8g-scrolled-frozen-inner-zh.png` | 1100 × 840 | zh-CN | Scrolled to the end (max ≈ 283 dp); 代码 frozen |
| 16 | `pnl-r8g-scrolled-frozen-inner-en.png` | 1100 × 840 | en | Same, en |

### 8.4 Conformance Checklist

1. No row shows a second line under the ticker in any locale. `pnl_tag_opened_*` are gone from both `strings.xml` files.
2. Data rows are 48 dp (minimum) and the header is 44 dp. Large font scales grow rows without clipping.
3. `开仓日期` / `Opened` appears by default right after `均价` / `Avg Cost`. It is right-aligned, secondary gray, `2026/02/10` / `Feb 10, 2026`, with `今日` / `Today` for today and `—` for invalid dates.
4. The column appears in 编辑列 and can be shown, hidden, and reordered there. It can be dragged, resized, and sorted from the header.
5. The first header tap sorts oldest first (▴), and the second tap sorts newest first. Invalid dates are always last. Equal dates sort by symbol A→Z.
6. `代码` stays locked, gray, at index 0, and frozen while scrolling.
7. An existing 8f layout (custom order, hidden columns, widths, sort) upgrades with `开仓日期` inserted right after `均价` and everything else unchanged. After the user hides or moves the column, it is never re-inserted.
8. Writes contain `"version":2`. Corrupt data falls back to defaults without a crash.
9. P&L idles at 0 frames. `edit = true` is untouched. The version stays 0.1.9 (10).
