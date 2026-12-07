# Positions, Cost Basis, P&L & Split Adjustments Specification — `market_viewer` v0.1.6

Authoritative UI, data model, calculation, split-event source, and responsive layout specification for per-ticker position tracking in **`info.zhuoyin.marketviewer`**. Grounded in the comparative platform study in [positions-research.md](positions-research.md) and aligned with the iOS Stocks minimalist aesthetic ([tokens.md](tokens.md), [detail.md](detail.md), [round4-conformance.md](round4-conformance.md)).

Reference mockups (`1 CSS px = 1 dp`, `@2x` PNGs under `mockups/png/`):
- Position Entry / Edit Sheet (Dark / Light): [position-entry-dark.html](mockups/position-entry-dark.html) · [position-entry-light.html](mockups/position-entry-light.html)
- Stock Detail with Position Card (EN Dark / Light): [detail-position-dark.html](mockups/detail-position-dark.html) · [detail-position-light.html](mockups/detail-position-light.html)
- Stock Detail with Position Card (简体中文 Dark): [detail-position-zh-dark.html](mockups/detail-position-zh-dark.html)
- Split-Adjusted Position Banner & History (Dark / Light): [split-adjusted-dark.html](mockups/split-adjusted-dark.html) · [split-adjusted-light.html](mockups/split-adjusted-light.html)
- Stock List with Subtle Position Sub-Lines (Dark): [list-with-positions-dark.html](mockups/list-with-positions-dark.html)

---

## 1. Data Model & Persistence

Persist positions inside existing DataStore preferences (`MarketStore`) under a new key `positions` (`Map<String, Position>` serialized as JSON with `ignoreUnknownKeys = true`), keyed by uppercase ticker symbol (`"NVDA"`, `"VOO"`).

```kotlin
@Serializable
data class Position(
    val symbol: String,
    val shares: Double,                       // > 0, up to 6 decimal places
    val avgCost: Double,                      // >= 0, stored full precision (up to 6 dp after split)
    val entryDate: String,                    // ISO-8601 LocalDate "YYYY-MM-DD" in venue timezone
    val appliedSplitIds: Set<String> = emptySet(), // e.g. "NVDA:2024-06-10:10:1"
    val splitHistory: List<AppliedSplit> = emptyList(),
    val dismissedSplitIds: Set<String> = emptySet(),
    val updatedAt: Long = 0L,                 // epoch millis
)

@Serializable
data class AppliedSplit(
    val id: String,                           // "${symbol}:${exDate}:${num}:${den}"
    val exDate: String,                       // ISO-8601 "YYYY-MM-DD"
    val numerator: Double,                    // e.g. 10.0 for 10-for-1; 1.0 for 1-for-10 reverse
    val denominator: Double,                  // e.g. 1.0 for 10-for-1; 10.0 for 1-for-10 reverse
    val splitRatio: String,                   // e.g. "10:1" or "1:10"
    val beforeShares: Double,
    val afterShares: Double,
    val beforeAvgCost: Double,
    val afterAvgCost: Double,
)
```

> **Lifecycle on Watchlist Removal**: Removing a ticker from the watchlist does **not** silently destroy its saved position unless the user explicitly taps `Remove Position` (or if Undo is tapped, the position is immediately intact). Re-adding the ticker restores the saved position seamlessly.

---

## 2. Input Convention, Validation & Entry / Edit Sheet

### 2.1 Fields & Conventions
Following the unanimous industry convention ([positions-research.md](positions-research.md)):
1. **Shares (`持仓数量（股）`)**:
   - Required positive number. **Fractional shares allowed up to 6 decimal places** (e.g., `100`, `12.5`, `0.254812`) to support DRIP, fractional brokerage holdings, and crypto (`BTC-USD`).
   - Keyboard: `KeyboardType.Decimal`, `ImeAction.Next`.
   - Validation: must parse as finite `Double` with `0 < shares <= 1_000_000_000.0` and `<= 6` fractional digits. Error: `"Enter a quantity greater than 0"` / `"请输入大于 0 的持仓数量"`.
2. **Average Cost (`平均成本`)**:
   - Required cost **per share** in the ticker's quote currency (`$` prefix for USD, `CA$`, `HK$`, `£` per `ChartHistory.currency`).
   - Accepts up to **4 decimal places** on input (supports sub-dollar stocks and exact post-split cost basis).
   - Keyboard: `KeyboardType.Decimal`, `ImeAction.Done`.
   - Validation: must parse as finite `Double` with `0.0 <= avgCost <= 10_000_000.0` (allowing `0` for gifted/RSU shares; when `avgCost == 0`, `Unrealized P&L %` displays `"—"`). Error: `"Enter a valid cost of 0 or more"` / `"请输入大于或等于 0 的有效成本"`.
3. **Derived Total Cost Summary Bar (Read-Only, Live-Updated)**:
   - Rendered directly beneath the two inputs in a quiet `color.bg.surfaceElevated` (`10dp` radius, `40dp` height) strip:
     - Left: `Total Cost` / `持仓总成本` (`13sp` Regular, `color.text.secondary`)
     - Right: `$11,840.00` (`15sp` SemiBold `tnum`, `color.text.primary`, or `"—"` until both fields are valid).
4. **Acquired Date — Optional (`购入日期（选填）`)**:
   - Defaults to **today's resolved market trade date** (`schedule?.tradeDate ?: LocalDate.now()`) when left untouched, pre-filled visibly so the user always knows what date will be saved.
   - Tapping the field opens Material 3 `DatePickerDialog` (clamped `<= today`—future dates disabled). Includes a compact **`Today` / `今天`** quick-reset pill on the right.
   - Helper caption below field (`12sp`, `color.text.secondary`):
     - en: `"Used to auto-adjust shares and cost for stock splits after this date."`
     - zh-CN: `"用于自动按该日期之后的拆股或合股调整数量与成本。"`
   - Validation: must be `<= LocalDate.now(venue.zone)`. Error: `"Acquired date cannot be in the future"` / `"购入日期不能晚于今天"`.

### 2.2 Entry / Edit Sheet Geometry & Landscape Keyboard Accessibility (`dp` / `sp`, Updated in v0.1.8)
- **3-Part IME-Safe Structure (Shared by Both Hosts — see [round7-v018.md](round7-v018.md) §6)**:
  1. **Fixed Top Header**: Title (`Add Position · NVDA` / `Edit Position · NVDA`, `19sp` Bold; `17sp` if height above IME `< 320dp`) + close `×` button (`30dp` elevated circle inside `48dp` target) + live reference price (`Current price: $138.81`, `12sp` Medium `tnum`, `color.text.secondary`).
  2. **Scrollable Middle Form (`Modifier.weight(1f, fill = false).verticalScroll(scrollState)`)**: `Shares` (`ImeAction.Next`), `Average Cost` (`ImeAction.Done`), derived `Total Cost` summary strip, `Acquired Date` + `Today` + helper caption, and (Edit mode) `Split adjustments` history + destructive `Remove Position` text button (`48dp` height, `color.accent.destructive`).
  3. **Pinned Sticky Save Bar (Outside Scroll, Directly Above IME)**: `0.5dp` top hairline divider + `color.bg.surface` container (`paddingHorizontal = 18dp`, `paddingVertical = 10dp`, or `8dp` in short landscape `< 480dp`) holding the full-width **`Save Position` / `保存持仓`** primary button (`height = 48dp`, `44dp` allowed if height above IME `< 260dp`, `radius = 12dp`, `color.accent.interactive`, `#FFFFFF` `16sp` SemiBold, disabled at `0.38` alpha while invalid). *Ultra-short fallback*: if visible height above IME `< 180dp`, collapse Save into the scrollable body with bottom `imePadding()` so the focused field keeps at least `64dp` of scroll room while Save remains scrollable into view.
- **Host A — Compact / Phone (`< 600dp` or `H < 480dp`, including Phone Landscape)**:
  - Set `android:windowSoftInputMode="adjustResize"` on `MainActivity`.
  - `ModalBottomSheet` (`24dp` top radius, `color.bg.surface`, `36×5dp` grabber, `skipPartiallyExpanded = true`, `contentWindowInsets = { WindowInsets(0) }`) with `Modifier.fillMaxWidth().navigationBarsPadding().imePadding()` on the root sheet `Column` (wrapping Header + scrollable Body + sticky Save bar; max width `<= 560dp` in phone landscape).
- **Host B — Two-Pane / Fold Inner (`>= 600dp` & `H >= 480dp`)**:
  - `Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false))` wrapping a full-size scrim `Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 24.dp, vertical = 16.dp), contentAlignment = Alignment.Center)` around the centered modal `Surface` (`maxWidth = 440dp`, `maxHeight = 640dp`, `20dp` radius, `0.5dp` `color.twoPane.modalBorder`), ensuring the dialog shrinks cleanly above the landscape keyboard with Save reachable in 1 tap.
- **Inputs**: Rounded `10dp` containers (`color.bg.surfaceElevated`, `height = 48dp`, `paddingHorizontal = 14dp`, `16sp` Regular `tnum`, `1.5dp` `color.accent.interactive` focus border).
- **Edit Mode Only**:
  - If `splitHistory.isNotEmpty()`, show a compact read-only **`Split adjustments` / `拆股调整记录`** log above the destructive button.
  - Tapping **`Remove Position` / `清除持仓`** opens a confirmation `AlertDialog`:
    - Title: `Remove NVDA position?` / `清除 NVDA 持仓？`
    - Body: `Your saved shares and average cost for NVDA will be deleted. NVDA will stay in your watchlist.` / `将删除 NVDA 已保存的持仓数量与平均成本，NVDA 仍会保留在自选股列表中。`
    - Actions: `Cancel` / `取消` · `Remove` / `清除` (`color.accent.destructive`).

---

## 3. Where Positions Appear (and Where They Do Not)

### 3.1 Stock Detail — Position Card (Primary Home)
- **Empty State (No Saved Position)**:
  - Screen remains **100% visually unchanged** above the fold.
  - Directly **below `KEY STATISTICS`** (above the data-source footer), render a quiet hairline-bordered `44dp` action row:
    - Leading `+` circle (`20dp`, `color.accent.interactive` at `14%` bg, `color.accent.interactive` glyph) + **`Add position`** / **`添加持仓`** (`14sp` SemiBold, `color.accent.interactive`) + trailing chevron `›` (`color.text.tertiary`).
    - Sub-caption optional on wide panes; single-line on phones so it adds minimal height.
- **Populated State (`MY POSITION` Card)**:
  - Placed **directly below `KEY STATISTICS`** (above the footer)—see §6 for Round 4b above-the-fold proof!
  - Container: `marginTop = 12dp`, `color.bg.surface` (`#1C1C1E` D / `#FFFFFF` L), `14dp` radius, `0.5dp` hairline border (`#14FFFFFF` D / `#0F000000` L), `padding = 14dp`.
  - **Row 1 — Card Header (`height = 24dp`)**:
    - Left: `MY POSITION` (`en`) / `我的持仓` (`zh-CN`), `11sp` SemiBold, `color.text.secondary` + optional tiny extended-hours basis badge (`Incl. Overnight` / `含夜盘报价`, `10sp` SemiBold, tinted `session.colors(p)`) when active extended price is used.
    - Right: `Edit` (`en`) / `编辑` (`zh-CN`), `13sp` SemiBold, `color.accent.interactive` (wrapped in `48×36dp` touch target).
  - **Row 2 — Market Value & Holdings Summary (`marginTop = 6dp`)**:
    - Left: Label `Market Value` / `持仓市值` (`12sp` Regular, `color.text.secondary`) over Hero Value **`$13,881.00`** (`22sp` Bold `tnum`, `color.text.primary`).
    - Right (right-aligned): **`100 shares`** / **`100 股`** (`14sp` SemiBold `tnum`, `color.text.primary`) over **`Avg $118.40`** / **`均价 $118.40`** (`12sp` Medium `tnum`, `color.text.secondary`).
  - **Divider**: `0.5dp` `color.divider.hairline`, `marginVertical = 10dp`.
  - **Row 3 — 2-Column P&L Grid (`gap = 16dp`)**:
    - **Left Column (`weight(1f)`) — `Day P&L` / `当日盈亏`**:
      - Label: `12sp` Regular, `color.text.secondary`
      - Value: **`+$384.00`** (`15sp` Bold `tnum`, semantic gain/loss color) + **`(+2.85%)`** (`12.5sp` SemiBold `tnum`, same semantic color; wraps cleanly to second line if narrow `< 345dp` Fold Cover).
    - **Right Column (`weight(1f)`) — `Unrealized P&L` / `浮动盈亏`**:
      - Label: `12sp` Regular, `color.text.secondary`
      - Value: **`+$2,041.00`** (`15sp` Bold `tnum`, semantic gain/loss color) + **`(+17.24%)`** (`12.5sp` SemiBold `tnum`, same semantic color).
  - **Row 4 — Cost & Acquired Date Footnote (`marginTop = 8dp`)**:
    - `Cost $11,840.00 · Since Jun 3, 2024` / `成本 $11,840.00 · 2024年6月3日 购入` (`11.5sp` Regular `tnum`, `color.text.secondary`).
    - If `entryDate == currentTradeDate`, append quiet note: `Day P&L vs. cost (opened today)` / `当日购入，按成本计算当日盈亏`.
  - **Row 5 — Optional Split Adjustment Banner (`marginTop = 10dp`, shown when any applied split is not dismissed)**:
    - Tinted inner strip (`radius = 8dp`, bg `color.accent.interactive` at `10%` alpha, border `0.5dp` at `22%` alpha, `padding = 10dp`):
      - Info/split icon (`14dp`, `color.accent.interactive`) + copy: **`Adjusted for 10-for-1 split on Jun 10, 2024`** / **`已按 2024年6月10日 1拆10 调整`** (`12sp` Medium, `color.text.primary`).
      - Tapping expands inline history (`10 @ $1,184.00 → 100 @ $118.40 · Total cost $11,840.00 unchanged`) + subtle `Dismiss` / `知道了` button.

### 3.2 Watchlist Row Treatment (Subtle Position Micro-Row)
- **Decision**: For tickers **without** a saved position, rows are **100% unchanged** (`68dp` single-pane / `66dp` sidebar). For tickers **with** a saved position:
  - **During Regular / Closed hours** (no active extended-hours sub-row): expand row cleanly to **`74 dp`** (exact same height as existing extended-hours rows!) and render an `18dp` bottom micro-row (`paddingHorizontal = 16dp`):
    - Left: subtle briefcase/dot glyph (`9dp`, `color.text.tertiary`) + **`100 sh · $13,881`** (`11sp` Medium `tnum`, `color.text.secondary`; zh: `100股 · $13,881`).
    - Right (aligned flush with `%` capsule): **Unrealized P&L** **`+$2,041.00 (+17.24%)`** (`11sp` SemiBold `tnum`, semantic gain/loss color; on narrow `< 360dp` Fold Cover or `324dp` Two-Pane sidebar, compact to `+$2,041 (+17.2%)`).
  - **During Active Extended Hours** (when the `☾ Overnight` / `☀ Pre-Market` / `◐ After Hours` sub-row already occupies the `18dp` bottom slot): **never stack 3 sub-lines** or grow rows past `74dp`. Keep the extended-hours sub-row intact and place a quiet compact pill next to the Ticker on Line 1 (`100 sh` / `100股`, `10sp` Medium `tnum`, `color.bg.surfaceElevated`, `color.text.secondary`, `4dp` radius, `paddingHorizontal = 5dp`) so the user still sees which watchlist rows they hold without crowding the row.

### 3.3 Home-Screen Widgets: **Explicitly NO**
- Do **not** display personal share counts, dollar market value, or P&L on `2×2`, `2×4`, or `4×4` home-screen widgets in v0.1.6:
  1. **Density Budget**: v0.1.5 dense widget rows (`32–37dp` tall) have zero vertical room for a third line without dropping visible rows below the Galaxy Z Fold Cover `5×6` floor (`3 / 3 / 6` rows).
  2. **Privacy**: Home-screen widgets are visible over-the-shoulder on unlocked devices; personal dollar equity values belong inside the app unless a future opt-in privacy toggle is added.

---

## 4. Exact Calculation & Rounding Specification

### 4.1 Current Mark Price Selection by Session (`P_cur`)

| Resolved Session | `P_cur` Source | Extended-Basis Badge Shown? |
|---|---|---|
| **`REGULAR`** | `regular.close` (`regularMarketPrice`) | No |
| **`PRE_MARKET`** | `activePrint.price` (if accepted for current trade date `D`), else fallback `regular.close` | Yes (`Incl. Pre-Market` / `含盘前报价`) when `activePrint` used |
| **`AFTER_HOURS`** | `activePrint.price` (if accepted for current trade date `D`), else fallback `regular.close` | Yes (`Incl. After Hours` / `含盘后报价`) when `activePrint` used |
| **`OVERNIGHT`** | `activePrint.price` (Blue Ocean / Nasdaq / Google if accepted for `D`), else fallback `regular.close` | Yes (`Incl. Overnight` / `含夜盘报价`) when `activePrint` used |
| **`PAUSED` / `CLOSED_WEEKEND` / `CLOSED_HOLIDAY`** | `regular.close` (most recent official regular close—matches Detail hero price) | No |
| **Unavailable (`SPCX` / missing price)** | `null` | No (`MV`, `Day P&L`, `Unrealized P&L` render `"—"`) |

### 4.2 Formulas & US 23/5 Trade-Date Day P&L Basis

Let `Q = position.shares`, `C = position.avgCost`, `Cost = Q × C`, and `D = schedule.tradeDate` (using the app's official US 23/5 trade-date rollover at **`9:00 PM ET`**, where `9:00 PM Sun → 8:00 PM Mon` is `D = Mon`).

1. **Market Value**:
   $$\text{MV} = Q \times P_{\text{cur}}$$
2. **Unrealized P&L**:
   $$\text{Unrealized \$} = (P_{\text{cur}} - C) \times Q = \text{MV} - \text{Cost}$$
   $$\text{Unrealized \%} = \begin{cases} \dfrac{\text{Unrealized \$}}{\text{Cost}} \times 100 & \text{if } \text{Cost} > 0 \\ \text{"—"} & \text{if } \text{Cost} = 0 \end{cases}$$
3. **Day P&L Reference Baseline (`P_dayBase`) — Aligned with US 23/5 Rollover**:
   - Determine the previous regular close for trade date `D` (identical to `DayChart.kt` line 41):
     - If `regular.time < schedule.window.regular` *(i.e. `OVERNIGHT` 9:00 PM D-1..3:55/4:00 AM D, or `PRE_MARKET` 4:00..9:30 AM D, before `D`'s regular session opens)*:
       $$P_{\text{prevClose}} = \text{regular.close} \quad (\text{the 4:00 PM official close of } D-1)$$
     - Else *(i.e. `REGULAR`, `AFTER_HOURS`, `PAUSED`, `CLOSED_WEEKEND`, `CLOSED_HOLIDAY`, where `regular.time` is already from trade date `D`)*:
       $$P_{\text{prevClose}} = \text{regular.previous} \quad (\text{the 4:00 PM official close of } D-1)$$
   - **Rule for Position Entered Today (`position.entryDate == D`)**:
     - Use `P_dayBase = C` (`avgCost`) instead of `P_prevClose`, so a position opened today starts at `$0.00` Day P&L at its fill price (matches IBKR, TradingView, Robinhood, moomoo).
   - **Rule for Carried Position (`position.entryDate < D`)**:
     - Use `P_dayBase = P_prevClose`.
   - **Day P&L**:
     $$\text{Day \$} = (P_{\text{cur}} - P_{\text{dayBase}}) \times Q$$
     $$\text{Day \%} = \begin{cases} \dfrac{P_{\text{cur}} - P_{\text{dayBase}}}{P_{\text{dayBase}}} \times 100 & \text{if } P_{\text{dayBase}} > 0 \\ \text{"—"} & \text{otherwise} \end{cases}$$
   - **Behavior at `9:00 PM ET` Rollover**: At `8:59 PM ET` Mon (`PAUSED`), `D = Mon` and Day P&L reflects Monday's regular session vs. Friday close. At `9:00 PM ET` Mon (`OVERNIGHT`), `D` rolls to `Tue`, `regular.time < Tue 9:30 AM`, so `P_prevClose` automatically becomes Monday's `4:00 PM` close and Day P&L cleanly tracks Tuesday's overnight + pre + regular + after-hours move!

### 4.3 Formatting, Rounding & Color Rules
- **Currency symbol**: Map `currency`: `"USD"` or blank → `"$"`, `"CAD"` → `"CA$"`, `"HKD"` → `"HK$"`, `"GBP"` → `"£"`, `"EUR"` → `"€"`, fallback `"$currency "`.
- **Market Value & Total Cost**: `#,##0.00` (`$13,881.00`); `0` cents preserved. Watchlist sub-row compacts `>= $1,000,000` to `$1.24M` (`en`) / `$124万` (`zh-CN`) to prevent clipping.
- **Average Cost**: `#,##0.00` normally; `#,##0.00##` (up to 4 decimals) when `0 < avgCost < 1.0` or when split-adjusted cost has non-zero 3rd/4th decimal digits.
- **Shares**: Strip trailing decimal zeros (`100.0` → `"100"`, `12.50` → `"12.5"`, `0.254800` → `"0.2548"`), thousands commas for `>= 1,000` (`1,250`).
- **Signed P&L**: Always prefix `+` for `> 0`, `−` (ASCII `-`) for `< 0`, no sign for `0.00` (`+$2,041.00`, `-$74.00`, `$0.00`). Negative sign precedes currency symbol (`-$74.00`, never `$-74.00`).
- **Color**: Resolve strictly via `p.market(delta, state.settings.invert).stroke` (`0.00` uses neutral `color.text.secondary`).

---

## 5. Automatic Stock Split Adjustment Specification

### 5.1 Keyless Split-Event Source Research & Selection

| Candidate Source | Endpoint | Historical Splits by Symbol? | Keyless? | Verdict |
|---|---|---|---|---|
| **Yahoo Finance v8 Chart (`events=split`)** | `https://query1.finance.yahoo.com/v8/finance/chart/{symbol}?period1={entrySec}&period2={nowSec}&interval=1d&events=split&crumb={crumb}` | **Yes** — returns every forward and reverse split in the date range with Unix epoch `date`, `numerator`, `denominator`, `splitRatio`. | Yes *(uses existing `YahooSession` + `query2` + public fallback)* | **SELECTED (Primary)** |
| **Nasdaq Calendar Splits** | `https://api.nasdaq.com/api/calendar/splits` | **No** — only returns a rolling ~2-week window of *upcoming* splits across the market; cannot query historical splits for a backdated position. | Yes (undocumented, aggressive WAF) | Rejected (cannot adjust backdated entries) |
| **SEC EDGAR / Polygon / AlphaVantage** | Official REST | EDGAR has no clean split JSON; Polygon/AlphaVantage require API keys. | No / Unstructured | Rejected |

#### Example Yahoo v8 `?events=split` JSON Response (Forward 10:1 & Reverse 1:10)
```json
{
  "chart": {
    "result": [
      {
        "meta": {
          "symbol": "NVDA",
          "currency": "USD",
          "exchangeTimezoneName": "America/New_York"
        },
        "events": {
          "splits": {
            "1718026200": {
              "date": 1718026200,
              "numerator": 10.0,
              "denominator": 1.0,
              "splitRatio": "10:1"
            }
          }
        }
      }
    ],
    "error": null
  }
}
```
*(For a **1-for-10 reverse split**, Yahoo returns `"numerator": 1.0, "denominator": 10.0, "splitRatio": "1:10"`, giving multiplier `1.0 / 10.0 = 0.1`.)*

### 5.2 Exact Adjustment Algorithm (Idempotent & Safe)
1. **When to Check**:
   - Immediately after saving a new or edited position whose `entryDate < currentTradeDate` (in background coroutine on `Dispatchers.IO`).
   - Once per trade date on app launch / foreground return for each symbol in `positions` (throttled via `lastSplitCheckDate[symbol]`; zero impact on the 10-second quote loop!).
2. **Eligibility Filter**:
   - Parse `chart.result[0].events.splits` values. Reject any entry where `numerator <= 0`, `denominator <= 0`, `numerator == denominator`, or `!isFinite()`.
   - Convert `exDate = Instant.ofEpochSecond(split.date).atZone(venue.zone).toLocalDate()`.
   - Build canonical deterministic ID:
     ```kotlin
     val id = "${symbol}:${exDate}:${formatRatioNum(numerator)}:${formatRatioNum(denominator)}"
     // e.g. "NVDA:2024-06-10:10:1" or "AMC:2023-08-24:1:10"
     ```
   - Eligible **ONLY IF**: `exDate > LocalDate.parse(position.entryDate)` (strictly after—a position entered ON ex-date is already at post-split price!) **AND** `exDate <= currentTradeDate` (never pre-apply unexecuted future splits) **AND** `id !in position.appliedSplitIds`.
3. **Chronological Application**:
   - Sort eligible splits by `exDate` ascending. For each split:
     - `ratio = numerator / denominator`
     - `afterShares = roundHalfUp(beforeShares * ratio, scale = 6)`
     - `afterAvgCost = roundHalfUp(beforeAvgCost / ratio, scale = 6)`
     - Total cost invariant: `afterShares × afterAvgCost ≈ beforeShares × beforeAvgCost` (preserved to the cent!).
     - Record `AppliedSplit(...)` in `splitHistory` and add `id` to `appliedSplitIds`.
4. **Fractional Leftover Policy (Reverse Splits)**:
   - On reverse splits (e.g., `15 shares` undergoing `1:10` → `1.5 shares`), retain exact fractional shares up to `6` decimal places (matching modern fractional-share brokerages like Robinhood/Fidelity/IBKR). Because some legacy brokers pay cash-in-lieu for fractional remainders, the user can tap `Edit` on the Position Card at any time to round shares manually.
5. **Manual Edit Idempotency Guard**:
   - When a user opens `Edit Position` and manually changes `shares` or `avgCost` (without moving `entryDate` backward), preserve `appliedSplitIds` so previously applied splits are **never** re-applied. If the user enters a backdated `entryDate` on a *new* position, run the split check once and display the resulting adjustment banner so the user can verify immediately whether their entered numbers were pre-split or already post-split!
6. **Failure / Unavailable Rule**:
   - If Yahoo v8 fails, returns HTTP 404, or `events.splits` is absent/empty: **do nothing**, never invent or estimate splits, and keep the user's saved position completely untouched.

### 5.3 Visible Split Banner Copy
- **Forward split (`numerator > denominator`, e.g. `10:1`)**:
  - en: **`Adjusted for 10-for-1 split on Jun 10, 2024`**
  - zh-CN: **`已按 2024年6月10日 1拆10 调整`** *(note Chinese equity convention: `denominator拆numerator` → `1拆10` for 10-for-1, `1拆4` for 4-for-1!)*
- **Reverse split (`numerator < denominator`, e.g. `1:10`)**:
  - en: **`Adjusted for 1-for-10 reverse split on Aug 24, 2023`**
  - zh-CN: **`已按 2023年8月24日 10合1 调整`** *(Chinese convention: `denominator合numerator` → `10合1` for 1-for-10!)*

---

## 6. Two-Pane & Landscape Behavior (Preserving Round 4b Above-the-Fold Rule)

In Round 4b ([detail.md](detail.md) §2.4, [round4-conformance.md](round4-conformance.md) §4), physical Galaxy Z Fold 8 unfolded landscape (`2448 × 1848 px @ 420–460 dpi`, `paneHeightDp = 587–648dp`, `chartTotalHeight = 176–194dp`) has **`<= 32dp`** of vertical spare margin after displaying Header + Range Chips + Chart + `KEY STATISTICS` (4 rows). Placing a `~140dp` Position Card *above* `KEY STATISTICS` would push `KEY STATISTICS` below the fold and break Round 4b!

### 6.1 Exact Placement Rules Across All Postures

| Posture / Window | Position Card Placement | Round 4b `KEY STATISTICS` Above-the-Fold Check |
|---|---|---|
| **Single-Pane Portrait (`393 × 852 dp` / Cover `345 × 844 dp`)** | Directly **below `KEY STATISTICS`** (above data-source footer) inside the main vertical scroll column. | **Preserved (0 dp added above stats)**: Header + `238dp` Chart + all 4 `KEY STATISTICS` rows stay 100% above the fold; `MY POSITION` peeks/sits immediately beneath. |
| **Two-Pane Inner Portrait (`840 × 1100 dp`, `paneH = 1048dp`)** | Directly **below `KEY STATISTICS`** in the right Detail pane. | **Preserved + Both Visible Simultaneously**: Tall `1048dp` pane fits Header + `296dp` Chart + `KEY STATISTICS` + the entire `MY POSITION` card with **zero scrolling**! |
| **Two-Pane Inner Landscape (`1100 × 840 dp` & Z Fold 8 `2448×1848 @ 420–460dpi`)** | Directly **below `KEY STATISTICS`** in the right Detail pane. | **Preserved (0 dp added above stats)**: `KEY STATISTICS` header + 3–4 full rows stay strictly above the fold on physical Z Fold 8; `MY POSITION` is one short thumb scroll below. |
| **Single-Pane Landscape (`paneH < 440dp && paneW >= 600dp`, e.g. `852 × 393 dp`)** | Inside the **right `36%` scrollable column** directly below the single-column `KEY STATISTICS` rows. | **Preserved**: Left `64%` chart (`160dp`) + Right `36%` all 8 `KEY STATISTICS` rows remain visible on first paint; scrolling the right column reveals `MY POSITION`. |

### 6.2 Zero-Height Above-the-Fold Quick Jump Cue (Optional Polish)
When a saved position exists for the viewed ticker, render a subtle clickable pill inline on the **Schedule metadata line** (or right-aligned opposite `Schedule: US 23/5 · Nasdaq`, costing **`0 dp`** extra vertical height):
- en: `100 sh · +17.2% ↓`
- zh-CN: `100股 · +17.2% ↓`
Tapping smoothly scrolls the Detail column directly to the `MY POSITION` card. When no position exists, nothing is rendered there.
