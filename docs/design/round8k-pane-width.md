# Round 8k — narrower left watchlist pane on the unfolded inner screen (design)

Base: local `main` 1467bcd (v0.1.9 / versionCode 10, unchanged). Investigation was read-only. I did not build, run gradle or start an emulator. Text widths below come from real Roboto advance widths (fontTools on Roboto-Regular/Medium/Bold TTFs). Compose's `SemiBold` was approximated with Bold, which is the worst case. CJK glyphs were counted as 1 em. Scratch script: `/tmp/r8k/m.py`.

Zhuo: 「折叠屏展开后，侧边栏的宽度还要缩一些」「不管是横的还是竖」 → narrow the left pane in **both** inner portrait and inner landscape.

---

## 1. Where the width is set today

### 1.1 Width expression (root)
`src/android/app/src/main/java/info/zhuoyin/marketviewer/WatchlistLayout.kt:9-18`
```kotlin
internal fun sidebarWidth(width: Int, height: Int, posture: FoldingFeature.State?): Int {
    if (height < 480 || width < 600) return 0
    if (width < 840 && posture != null && posture != FoldingFeature.State.FLAT && posture != FoldingFeature.State.HALF_OPENED) return 0
    return when {
        width >= 1024 -> 360
        width >= 840 -> 324
        width >= 700 -> 304
        else -> 264
    }
}
```
This uses fixed dp tiers chosen by window width. It is not a fraction, not a weight, and does not use `ListDetailPaneScaffold`. The app has no `WindowSizeClass`. The same function makes the two-pane decision: `0` means single pane.

### 1.2 Where it is consumed
`MainActivity.kt` (inside `MarketScreen`):
- `:151` `BoxWithConstraints(Modifier.fillMaxSize()…)` measures the **whole window**, before `safeDrawingPadding`.
- `:152` `val tier = sidebarWidth(maxWidth.value.toInt(), maxHeight.value.toInt(), fold?.state)`
- `:153` `val wide = tier > 0` is the two-pane vs single-pane decision.
- `:155-157` hinge snap: `hingeStart = hinge.bounds.left` (dp) when the FoldingFeature is VERTICAL **and `isSeparating`** and the left edge is in 280..440 dp. Then `val sidebar = hingeStart ?: tier.dp`.
- `:158` gutter = hinge width, or 1 dp.
- `:229` left pane `Box(Modifier.width(sidebar).fillMaxHeight())` → `StockList(…, tier, …)` (`:240`; `tier` is passed as `sidebar: Int`).
- `:242` 1 dp divider; `:244` detail pane `padding(start = sidebar + gutter)`; `:257` detail `widthIn(max = 760.dp)`.
- `:279` P&L / Positions pane: `Modifier.padding(start = sidebar + gutter)` (fills the rest).
- `StockList.kt:52` `val narrow = maxWidth < 360.dp`. This is the pane width, so **every** sidebar tier below 360 is "narrow" (8 dp gaps, 72 dp price column).
- `StockList.kt:251` sparkline width keyed on the tier value: `when (sidebar) { 264 -> 0.dp; 304 -> 54.dp; 324 -> 60.dp; 360 -> 72.dp; else -> if (narrow) 60.dp else 76.dp }`.

### 1.3 Which screens get two panes
| Screen | Rule | Result |
|---|---|---|
| Cover portrait (~345–412 × 844–915) | width < 600 | single pane |
| Cover landscape / phone landscape | height < 480 | single pane |
| Inner portrait (W ≥ 600, H ≥ 480, FLAT, HALF_OPENED or no feature) | tier | **two pane** |
| Inner landscape | tier | **two pane** |
| Inner split-screen half (~410 wide) | width < 600 | single pane |

Both inner orientations use two panes (as specified in `docs/design/two-pane.md` §1 and §2.2), so both orientations get the new width. On a Samsung Fold lying flat, `isSeparating` is false, so the tier width applies. The hinge snap only applies in book or half-opened posture, and this round does not change it (§2.5).

### 1.4 Viewports used by our captures and tests
The emulator is `pixel_6`, android-35 (`docker/entrypoint_android.sh:21`), 420 dpi → density 2.625. Inner and cover viewports are set inside the instrumented tests with `wm size (w·density)x(h·density)`. `docker/capture_release.sh` only selects the suites and pulls PNGs (`:8-16` and so on). It does not set sizes.
- `AdaptiveWatchlistTest.kt:30,38`: inner **840×1100** (portrait) and **1100×840** (landscape). The same numbers are in `docs/design/two-pane.md` mockups.
- `PnlTableDeviceTest.kt:94,107`, `RefreshNavigationDeviceTest.kt:132,248`, `LotTableDeviceTest.kt:187`, `ChartCrosshairAndSwipeTest.kt:103`: cover **345×840**, inner **1100×840** (`viewport = if (width == 345) "cover" else "inner"`).
- `ReleaseCapture.kt:122,129`: 1100×740 and 840×890. `Round8DeviceTest.kt:184,324`: 1100×760 and 680×890.
- Physical Z Fold 8 per `docs/design/design-spec.md:297` and `WatchlistLayoutTest.kt:14`: 2448×1848 px at 420–460 dpi → **landscape 932×704 dp, portrait 704×932 dp** at 420 dpi, and 851×642 / 642×851 at 460 dpi (zoomed).

### 1.5 Current left-pane widths
| Config | Window dp | Sidebar now | Fraction |
|---|---|---|---|
| Emulator inner portrait | 840×1100 | 324 | 38.6 % |
| Emulator inner landscape | 1100×840 | 360 | 32.7 % |
| Fold 8 portrait (420 dpi) | 704×932 | 304 | 43.2 % |
| Fold 8 landscape (420 dpi) | 932×704 | 324 | 34.8 % |
| Fold 8 portrait (460 dpi zoom) | 642×851 | 264 | 41.1 % |
| Fold 8 landscape (460 dpi zoom) | 851×642 | 324 | 38.1 % |

Cross-check: the Mac screenshot shows 335/773 = 0.433, which matches **Fold 8 inner portrait at 420 dpi (304/704 = 0.432)**. Zhuo's complaint is mainly about portrait, where the sidebar is about 43 % of the screen.

---

## 2. New width design

### 2.1 What a row needs (fontScale 1.0; Roboto metrics; code styles from `StockList.kt:241-282`)
| Element (style) | zh | en |
|---|---|---|
| symbol `GOOGL` 17sp Bold −0.2 | 54.8 | 54.8 (`BRK.B` 47.3) |
| share badge 10sp + 5+5 pad (`18360股` / `18360 sh`) | 48.1 | 51.2 |
| symbol line = symbol + 5 gap + badge | **107.9** | **111.1** |
| price 16sp SemiBold `12345.67` / `5234.56` | 68.1 / ~60 | same |
| change badge text 13sp `-12.34%` (+12 pad), points `+1234.56` | 47.5 / 54.8 | same |
| right column (price / badge), existing narrow value | 72 (badge 68) | 72 |
| session line: icon 10 + 4 + title + 4 + price + 4 + pct (`盘后 312.45 +12.34%` / `After Hours …`) | ~121 + 32 pad | ~157 + 32 pad |
| position line `18360 sh · $5,736,582` + `+$1,234,710 (+27.43%)` (11sp) | 224 + 32 | 228 + 32 |
| list header date `September 30` 22sp SemiBold, starts x=16 | (zh `12月30日` ≈ 94) | 134.4 |

Main row without a sparkline = 16 + symbol line + 8 + 72 + 16 → **220 (zh) / 224 (en)**.
The binding constraint is the **position line** when the holding is large: 18360 shares × ~$312 gives **256 (zh) / 260 (en)**. The session line needs at most ~195.
At fontScale 1.3 (the app already adapts at ≥1.2, see `Round8DeviceTest.narrowHeaderKeepsZone`): main row 264/268, position line 321/325. The fixed 72 dp price column already **clips** a 4-digit price at 1.3 with today's code (60 × 1.3 = 78 > 72).

So no fixed width below about 264 dp can satisfy "nothing truncates" for every portfolio and font scale. Also, a fixed width tuned for the worst case would make the pane wider than needed for most portfolios. **Design: base width from a window fraction, raised to the measured row requirement, with a cap.**

### 2.2 Formula
```
base(W)      = round4(0.30 × W).coerceIn(248, 300)                    // 0 when single pane (rules unchanged)
right        = max(72, ceil(widest price), ceil(widest change text) + 16)   // the badge is right − 4 wide
mainNeed     = 32 + ceil(widest symbol line incl. share badge if a position exists) + 8 + right
lineNeed     = max(position-line need, session-line need)              // both include 32 padding
required     = roundUp8(max(mainNeed, lineNeed))
width        = clamp(max(base, required), ≤ max(base, floor(0.45 × W)))
sparkline    = width − mainNeed − 8 ; if < 28 → 0 (not emitted, so no gap) ; else min(that, 60)
```
- Widths are measured with `TextMeasurer` on **width templates**: every digit becomes `0` and `-` becomes `+`. Roboto `tnum` digits all have the same width, so the result only changes when a digit count changes, never on each price tick. `roundUp8` absorbs the rest, so the pane does not jitter on refresh.
- The share badge is counted for **every ticker with a position**, whether or not a session is active. The sparkline width therefore does not change when after-hours starts.
- Points mode (change in $ instead of %) is counted too (max of both), so tapping the badge never overflows.
- Hinge snap (book or half-opened posture) still overrides `width`. The sparkline is recomputed for that forced width.
- The cap (0.45·W) is above the old portrait fraction (0.432), so a huge font scale never produces a pane wider than about 45 %. Beyond the cap, only the **name** and the position line's ` · $value` part may ellipsize. The share count, gain, price, badge and session line keep their width (§3.4).

### 2.3 Before → after
**Base (typical watchlist, small positions, fontScale 1.0)**, and **with the test fixture** (GOOGL with 18360 shares, ~$5.7 M, a long name):

| Orientation / config | W×H | Before | After base | After, fixture zh/en (fs 1.0) | Sparkline (fixture) |
|---|---|---|---|---|---|
| **Inner portrait**, emulator | 840×1100 | 324 (38.6 %) | **252 (30.0 %)** | 264 (31.4 %) | 36 zh / 32 en (was 60) |
| **Inner landscape**, emulator | 1100×840 | 360 (32.7 %) | **300 (27.3 %)** | 300 (27.3 %) | 60 (was 72) |
| **Fold 8 portrait** 420 dpi | 704×932 | 304 (43.2 %) | **248 (35.2 %)** | 264 (37.5 %) | 36 / 32 (was 54) |
| **Fold 8 landscape** 420 dpi | 932×704 | 324 (34.8 %) | **280 (30.0 %)** | 280 (30.0 %) | 52 / 48 (was 60) |
| Fold 8 portrait, zoom | 642×851 | 264 (41.1 %) | 248 (38.6 %) | 264 (41.1 %) | 36 / 32 (was **0**) |
| Fold 8 landscape, zoom | 851×642 | 324 (38.1 %) | 256 (30.1 %) | 264 (31.0 %) | 36 / 32 |
| fontScale 1.3, fixture | 840×1100 / 1100×840 | 324 / 360 | — | 328 / 328 | 56 zh, 52 en |
| fontScale 1.3, fixture, Fold portrait | 704×932 | 304 | — | 316 (cap 0.45) | 44 / 40 |

Freed space on the Fold 8 goes to the right pane. Portrait: 399 → 455 dp (base) or 439 dp (fixture). Landscape: 607 → 651 dp. No right-pane breakpoint flips: `PortfolioScreen.kt:87` `wideSummary ≥600` and `StockDetail.kt:164` `compact ≥600` both give the same result before and after in every row of the table. On the 1100-wide emulator the detail stays capped at `widthIn(max = 760)` (`MainActivity.kt:257`) and is centered. P&L and Positions use the full 799 dp.

Without positions, Fold 8 portrait drops to **248 dp (35 %)** and keeps a 60 dp sparkline (main need ≈ 162). With an 18360-share holding it is 264 dp (37.5 %, −40 dp). That is narrower than today and nothing truncates.

**Option B (Zhuo's call, not the default):** in the sidebar only, abbreviate money ≥ $1 M (`$5.74M`, `+$1.23M (+27.43%)`). The position line then needs about 210, so Fold portrait would be 248 even with 18360 shares. It hides exact dollars, so I recommend A (exact numbers; the pane grows by 16 dp for large holdings).

### 2.4 Cover and widget
The cover (`sidebar == 0`) keeps the current code paths: 76/60 sparkline, 88/72 column, 12/8 gaps, 68/74 badge, and the current position-line Row. The 2×2 and other widgets are not touched (`StockWidget.kt`, `WidgetFit.kt` are untouched).

### 2.5 Not changed
- Hinge snap, single-pane rules, the 480 dp height guard, posture rules.
- `LocalChartHeight` and chart math.

---

## 3. Code changes (exact)

### 3.1 `WatchlistLayout.kt` — new pure math (unit-testable)
Before `:9-18` (quoted in §1.1). After:
```kotlin
internal fun sidebarWidth(width: Int, height: Int, posture: FoldingFeature.State?): Int {
    if (height < 480 || width < 600) return 0
    if (width < 840 && posture != null && posture != FoldingFeature.State.FLAT && posture != FoldingFeature.State.HALF_OPENED) return 0
    return ((width * .30f / 4f).roundToInt() * 4).coerceIn(248, 300)
}

/** Widest content of any watchlist row, in dp, already including the 16 dp side paddings where noted. */
internal data class SidebarNeeds(val symbolLine: Float, val price: Float, val change: Float, val line: Float)
internal data class SidebarRow(val width: Int, val sparkline: Int, val right: Int)

internal fun sidebarRow(base: Int, window: Int, needs: SidebarNeeds, forced: Int? = null): SidebarRow {
    if (base == 0) return SidebarRow(0, 0, 0)
    val right = maxOf(72, ceil(needs.price).toInt(), ceil(needs.change).toInt() + 16)
    val main = 32 + ceil(needs.symbolLine).toInt() + 8 + right
    val required = (maxOf(main, ceil(needs.line).toInt()) + 7) / 8 * 8
    val width = forced ?: maxOf(base, required).coerceAtMost(maxOf(base, (window * .45f).toInt()))
    val free = width - main - 8
    return SidebarRow(width, if (free >= 28) minOf(free, 60) else 0, right)
}
```
(add `import kotlin.math.ceil`).

### 3.2 `StockList.kt` — measure needs (new composable next to `StockRow`)
```kotlin
private fun String.widthTemplate() = map { if (it.isDigit()) '0' else if (it == '-') '+' else it }.joinToString("")

@Composable internal fun sidebarNeeds(state: MarketState): SidebarNeeds {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val density = LocalDensity.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val base = androidx.compose.material3.LocalTextStyle.current
    return remember(state.tickers, state.positions, state.snapshot, ctx, density) {
        fun w(text: String, size: Int, weight: FontWeight = FontWeight.Normal, spacing: Float = 0f) = with(density) {
            measurer.measure(text.widthTemplate(), base.merge(androidx.compose.ui.text.TextStyle(fontSize = size.sp, fontWeight = weight,
                letterSpacing = spacing.sp, fontFeatureSettings = "tnum")), maxLines = 1, softWrap = false).size.width.toDp().value }
        val titles = listOf(Session.OVERNIGHT, Session.PRE_MARKET, Session.AFTER_HOURS).maxOf { w(it.title(ctx), 11, FontWeight.SemiBold) }
        val awaiting = w(ctx.getString(R.string.session_awaiting_quote), 11)
        var symbol = 0f; var price = 0f; var change = 0f; var line = 0f
        for (t in state.tickers) {
            val q = state.snapshot.availableQuote(t.symbol)
            val pos = state.positions[t.symbol]
            val shares = pos?.let { ctx.getString(R.string.pos_row_shares_short, decimal(it.shares)) }
            symbol = maxOf(symbol, w(t.symbol, 17, FontWeight.Bold, -.2f) + (shares?.let { 5f + w(it, 10) + 10f } ?: 0f))
            price = maxOf(price, w(formatPrice(q?.price), 16, FontWeight.SemiBold, -.1f))
            change = maxOf(change, w(formatChange(q?.percent, true), 13, FontWeight.SemiBold, -.1f), w(formatChange(q?.change, false), 13, FontWeight.SemiBold, -.1f))
            if (q != null) line = maxOf(line, 32f + 14f + titles + 4f + maxOf(w(formatPrice(q.price), 11, FontWeight.SemiBold) + 4f + w("+00.00%", 11, FontWeight.SemiBold), awaiting))
            if (pos != null && shares != null) {
                val value = q?.price?.times(pos.shares); val gain = value?.minus(pos.totalCost)
                val pct = gain?.takeIf { pos.totalCost > 0 }?.let { " (${formatChange(it / pos.totalCost * 100, true)})" }.orEmpty()
                line = maxOf(line, 32f + w(shares, 11) + w(" · " + money(value, q?.currency.orEmpty(), digits = 0), 11) + 8f +
                    w(money(gain, q?.currency.orEmpty(), true, 0) + pct, 11))
            }
        }
        SidebarNeeds(symbol, price, change, line)
    }
}
```
(The sidebar is always "narrow", so the gain uses `digits = 0`, the same as `StockList.kt:270` today.)

### 3.3 `MainActivity.kt:152-158, 229, 240` — use it
Before:
```kotlin
val tier = sidebarWidth(maxWidth.value.toInt(), maxHeight.value.toInt(), fold?.state)
...
val sidebar = hingeStart ?: tier.dp
```
After:
```kotlin
val tier = sidebarWidth(maxWidth.value.toInt(), maxHeight.value.toInt(), fold?.state)
...
val needs = sidebarNeeds(state)
val row = sidebarRow(tier, maxWidth.value.toInt(), needs, hingeStart?.value?.toInt())
val sidebar = row.width.dp
```
`:229`: add `.testTag("watchlistPane")` to the left-pane Box. `:243-244`: add `.testTag("rightPane")` to the detail Box. Add the same tag to the `pnlPane` card at `:279` when `pnlPane`.
`:240`: pass `row.width` instead of `tier` (it is non-zero only when `wide`), plus `row.takeIf { wide }` as a new `StockList` parameter `geometry: SidebarRow?`. Thread it through `StockList.kt:29` and `:105` into `StockRow`.

### 3.4 `StockRow` (`StockList.kt:222-283`)
Before `:241-263` (key lines):
```kotlin
horizontalArrangement = Arrangement.spacedBy(if (narrow) 8.dp else 12.dp)) {
...
val width = when (sidebar) { 264 -> 0.dp; 304 -> 54.dp; 324 -> 60.dp; 360 -> 72.dp; else -> if (narrow) 60.dp else 76.dp }
if (loading) LoadingBar(...) else Canvas(Modifier.size(width, ...)) { ... }
Column(Modifier.width(if (narrow) 72.dp else 88.dp), horizontalAlignment = Alignment.End) {
...
val cap = Modifier.size(if (narrow) 68.dp else 74.dp, 24.dp)
```
After:
```kotlin
horizontalArrangement = Arrangement.spacedBy(if (geometry != null || narrow) 8.dp else 12.dp)) {
    Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Label(ticker.symbol, 17, p.text, Modifier.testTag("rowSymbol_${ticker.symbol}"), FontWeight.Bold, lineHeight = 21.sp, letterSpacing = (-.2).sp)
            if (session != null && position != null) Label(shares, 10, p.secondary,
                Modifier.testTag("rowShares_${ticker.symbol}").background(Color(p.elevated), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp))
        }
        Label(ticker.name, 13, p.secondary, Modifier.padding(top = 2.dp).testTag("rowName_${ticker.symbol}"), lineHeight = 16.sp) // the only text allowed to ellipsize
    }
    val width = geometry?.sparkline?.dp ?: if (narrow) 60.dp else 76.dp
    if (width > 0.dp) { /* LoadingBar / Canvas as today, + .testTag("rowSpark_${ticker.symbol}") */ }
    Column(Modifier.width(geometry?.right?.dp ?: if (narrow) 72.dp else 88.dp).testTag("rowRight_${ticker.symbol}"), horizontalAlignment = Alignment.End) {
        ... Label(formatPrice(...), 16, ..., Modifier.testTag("rowPrice_${ticker.symbol}"), ...)
        val cap = Modifier.size(geometry?.let { (it.right - 4).dp } ?: if (narrow) 68.dp else 74.dp, 24.dp).testTag("rowChange_${ticker.symbol}")
        ... inner Label gets Modifier.testTag("rowChangeText_${ticker.symbol}")
```
- `sidebar == 264 → 0 dp` with an emitted 0-wide Canvas is **removed**. A hidden sparkline no longer leaves an extra 8 dp gap.
- Position line `:265-271`, **sidebar only** (`geometry != null`). The cover keeps the single Label:
```kotlin
Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(18.dp).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
    Label(shares, 11, p.secondary, Modifier.testTag("rowPosShares_$s"))                       // never shrinks
    Label(" · " + money(value, cur, digits = 0), 11, p.secondary, Modifier.weight(1f).testTag("rowPosValue_$s")) // only this may ellipsize past the cap
    Spacer(Modifier.width(8.dp))
    Label(money(gain, cur, true, 0) + percent, 11, p.market(gain, invert).stroke, Modifier.testTag("rowPosGain_$s"))
}
```
- Session line `:272-282`: add tags `rowSession_$s` (Row), `rowSessionTitle_$s`, `rowSessionPrice_$s`, `rowSessionPct_$s`, `rowSessionAwaiting_$s`. No layout change; the width now guarantees the title gets its full intrinsic width.
- Add the tag `stockRow_$s` on the row Box (`:229`). Add `import androidx.compose.ui.platform.testTag`.

### 3.5 List header (overlap guard at 248–264)
The More/Search pill covers x ∈ [W−100, W−16], y ≈ 16–52. The `MMMM d` date at 22 sp (`StockList.kt:59`) spans x = 16 → 150 for "September 30". At W = 248 the pill starts at 148, which is a **2 dp overlap** in en. Change it for the sidebar only: measure the full date with the existing `TextMeasurer` pattern (`:69-72`). If `16 + width > W − 100 − 8`, use `"MMM d"` ("Sep 30", ≈ 70 dp). zh `M月d日` always fits. Tag the date `listDate` and the pill Row (`:150`) `listActions`.

### 3.6 Edit Watchlist in the sidebar
`EditWatchlist.kt:65-75` fits at 248: "Edit Watchlist" 124 + Done 68 ≤ 216, zh "编辑自选股" 100. No change.

---

## 4. Tests

### 4.1 Unit — `tests/android/unit/WatchlistLayoutTest.kt`
- Update `windowBoundsAndFoldPostureSelectSidebarWidth` (`:32-35`). New expected values: `(600,480)→248`, `(700,900)→248`, `(840,1100)→252`, `(1100,840)→300`. Add `(704,932)→248`, `(932,704)→280`, `(642,851)→248`, `(851,642)→256`, `(1280,800)→300`. Keep all the existing `0` cases.
- New `sidebarRowGrowsOnlyForMeasuredContent`:
  - `sidebarRow(252, 840, SidebarNeeds(50f, 58f, 47f, 190f))` → `SidebarRow(252, 60, 72)` (typical, no positions)
  - `sidebarRow(252, 840, SidebarNeeds(111.1f, 60f, 47.5f, 259.6f))` → `(264, 32, 72)` (en fixture)
  - `sidebarRow(300, 1100, same)` → `(300, 60, 72)`
  - `sidebarRow(248, 704, SidebarNeeds(139.9f, 78f, 71.3f, 325.4f))` → width 316 (capped at 0.45·704), right 88
  - `forced = 352` → width 352
  - `base 0` → `(0,0,0)`
  - free < 28 → sparkline 0

### 4.2 Connected — new `tests/android/instrumented/PaneWidthDeviceTest.kt`
Pattern: `RefreshNavigationDeviceTest` (fixture app, `createEmptyComposeRule`, saved state restored in `@After`, airplane mode, `wm size reset` at the end, `ActivityScenario.launch` per viewport). **Fixture data only** (`FixtureApplication`). The test never touches real holdings.

Fixture: tickers `GOOGL` "Alphabet Inc. Class A Common Stock" (lot 18360 sh @ 245.20, price 312.45), `BKNG` "Booking Holdings Inc." (5234.56, previous 5972.00 → −12.35 %), `NVDA` (100 sh), `BRK-B` "Berkshire Hathaway Inc. New Class B". Two clocks, both ET:
- **regular** 2026-12-09 12:00: GOOGL shows the position line `18360 sh · $5,736,582  +$1,234,710 (+27.43%)`.
- **after-hours** 2026-12-09 17:30: GOOGL gets `SessionPrint(AFTER_HOURS, 316.30, …)` → share badge + `After Hours 316.30 +1.23%`. BKNG has no print → `Awaiting quote`.

Viewports (dp): inner portrait **840×1100** and **704×932**, inner landscape **1100×840** and **932×704**, cover **345×840** (regression only). Languages zh and en. Font scale 1.0 everywhere, plus 1.3 at 840×1100 and 1100×840 (`settings put system font_scale`, restored in `finally`).

Tests:
1. `leftPaneWidthMatchesDesign`: `bounds("watchlistPane").width / density`, ±0.5 dp, equals the fixture column of §2.3: 840→264, 1100→300, 704→264, 932→280 (zh and en); at fs 1.3, 840 and 1100 → 328. Also assert it equals `sidebarRow(sidebarWidth(W,H,null), W, needs)` with `needs` computed in-test through `sidebarNeeds`. This catches font-metric drift: if the device measures differently, the constant fails while the formula holds. In that case agy updates the constant from the device and records the measured needs in the evidence. Assert `rightPane.left == watchlistPane.right + 1 dp`. Cover: `watchlistPane` is full width and `rowSpark_GOOGL` is 60 dp (unchanged).
2. `rowsShowEverythingButTheName` (both sessions × zh/en × the viewports): for tags `rowSymbol, rowShares, rowPrice, rowChangeText, rowSessionTitle, rowSessionPrice, rowSessionPct, rowSessionAwaiting` (BKNG), `rowPosShares, rowPosValue, rowPosGain`, run `GetTextLayoutResult` and check:
   - `!hasVisualOverflow`
   - `!isLineEllipsized(0)`
   - `lineCount == 1`
   - `layoutInput.text` equals the expected full string, e.g. `"18360股"` / `"18360 sh"`
   - `size.width ≤ layoutInput.constraints.maxWidth`

   Bounds (unmerged tree):
   - every element is inside `stockRow_GOOGL` and inside `watchlistPane` (±0.5 px)
   - no pairwise overlap in `[rowSymbol, rowShares, rowName, rowSpark (if present), rowPrice, rowChange]`
   - no overlap in `[rowSessionTitle, rowSessionPrice, rowSessionPct]` or `[rowPosShares, rowPosValue, rowPosGain]`
   - `rowName` may be ellipsized: assert it **is** ellipsized for GOOGL at 264, which proves the name absorbs the squeeze
   - `rowSpark` width equals `row.sparkline` (32/36 at 264, 48/52 at 280, 60 at 300), or the node does not exist when it is 0

   Header: `listDate` and `listActions` do not overlap.
3. `rightPaneShowsDetailPnlAndPositions`: tap `GOOGL,` → `rightPane` contains `detailHeader`. More → `盈亏`/`P&L` → `pnlEditColumns` is displayed and `pnlPane` left = sidebar + 1. More → `编辑持仓`/`Edit Positions` → the positions page is displayed. The `watchlistPane` width is unchanged in each state. Shots are taken here (§5).

Existing tests to re-run (their numbers change or they depend on the inner layout): `WatchlistLayoutTest`, `AdaptiveWatchlistTest`, `RefreshNavigationDeviceTest` (inner taps use bounds, which is fine), `PnlTableDeviceTest` (1100 inner), `Round8DeviceTest#narrowHeaderKeepsZone` (680×890 → sidebar 264→248; the detail header gets wider, which is fine), `ReleaseCapture` two-pane shots.

---

## 5. Screenshots
Emulator and fixture only, dark theme, airplane mode (as in the other suites). Name: `pane-width-r8k-<phase>-<orientation>-<right>-<session>-<lang>.png`, with
`phase ∈ {before, after}`, `orientation ∈ {portrait, landscape}` (840×1100 / 1100×840) plus `fold-portrait`, `fold-landscape` (704×932 / 932×704), `right ∈ {detail, pnl, positions}`, `session ∈ {regular, ah}` (detail only; pnl and positions use regular), `lang ∈ {zh, en}`.
Per phase: 4 orientations × (detail-regular, detail-ah, pnl, positions) × 2 langs = 32. After-only extras: `pane-width-r8k-after-portrait-detail-ah-fs130-{zh,en}.png`, `…-landscape-detail-ah-fs130-{zh,en}.png`, and `pane-width-r8k-after-cover-list-{zh,en}.png` (proves the cover is unchanged). The GOOGL row (18360股 / 18360 sh, long name) is visible in every shot.
Output: test files dir `files/round8k-pane` → `docs/screenshots/v0.1.9-pane-width/` (via `build_android.sh screenshots`), and copied to `~/market_viewer_notes/v0.1.9-pane-width/`.

**Before shots:** create a throw-away `git worktree` at 1467bcd. Copy only `PaneWidthDeviceTest.kt` and the new `capture_release.sh` branch into it, uncommitted, and run with `-e r8kPhase before`. In that phase the test only builds fixtures, navigates by content description and menu text, and shoots. It skips every tag-based assertion. This works because tags are plain strings, so the test compiles against the base code. Delete the worktree afterwards.

`docker/capture_release.sh` new branch (same shape as `round8j-resort`, `:5-19`): `MARKET_CAPTURE_SUITES=round8k-pane` (after) or `round8k-pane-before`. It runs `am instrument -w -e releaseShots yes [-e r8kPhase before] -e class $pkg.PaneWidthDeviceTest`, requires `OK (`, and pulls `files/round8k-pane/*.png` to `/screenshots/v0.1.9-pane-width`.

---

## 6. Steps for agy (Gemini Neon) and commit plan
1. **Commit 1 — design doc:** copy this design (trimmed) to `docs/design/round8k-pane-width.md`. Add a one-line pointer in `docs/design/two-pane.md` §2 ("sidebar width superseded by round8k"). Message: `Add round 8k pane-width investigation and design`.
2. Implement §3.1–3.5 (WatchlistLayout.kt, StockList.kt, MainActivity.kt). Do not touch cover paths, widgets or the version.
3. Update `WatchlistLayoutTest` and add the `sidebarRow` unit test (§4.1). Run `./build_android.sh verify`.
4. Add `PaneWidthDeviceTest.kt` and the capture branch (§4.2, §5). Run `./build_android.sh instrumented-test` for `PaneWidthDeviceTest`, `AdaptiveWatchlistTest`, `RefreshNavigationDeviceTest`, `PnlTableDeviceTest` and `Round8DeviceTest#narrowHeaderKeepsZone`. If the width constant differs from 264/280/300/328 by one 8 dp step because of device font metrics, fix the **constant** (not the formula) and note the measured `SidebarNeeds` in the evidence.
5. **Commit 2 — implementation:** `Narrow the inner-screen watchlist pane and keep rows complete` (code + unit + connected tests + capture branch).
6. Capture the before shots (worktree at 1467bcd, §5) and the after shots (`MARKET_CAPTURE_SUITES=round8k-pane ./build_android.sh screenshots`). Copy them to `~/market_viewer_notes/v0.1.9-pane-width/`.
7. **Commit 3 — evidence:** `docs/screenshots/v0.1.9-pane-width/*.png`, a table of measured pane widths and sparkline widths per viewport, fs and lang, and test output. Message: `Add round 8k pane-width verification evidence`.
8. No push. Keep versionCode 10 / 0.1.9.

---

## Summary
- **Root:** `WatchlistLayout.kt:9-18` `sidebarWidth()` uses fixed tiers 264/304/324/360 dp by window width. It is consumed at `MainActivity.kt:152` (two-pane decision `:153` `wide = tier > 0`, hinge override `:155-157`, pane `:229`, right pane `:244`/`:279`). The row sparkline is keyed on the tier at `StockList.kt:251`. Two panes are used in **both** inner portrait and inner landscape; the cover and phone landscape use a single pane.
- **Before → after** (base; fixture with 18360 shares in brackets):
  - inner **portrait** 840×1100: 324 (38.6 %) → **252 (30.0 %)** [264, 31.4 %]
  - inner **landscape** 1100×840: 360 (32.7 %) → **300 (27.3 %)**
  - Fold 8 portrait 704×932: 304 (43.2 %, matches the 335/773 screenshot) → **248 (35.2 %)** [264, 37.5 %]
  - Fold 8 landscape 932×704: 324 (34.8 %) → **280 (30.0 %)**

  New rule: `clamp(round4(0.30·W), 248, 300)`, raised to the measured row requirement (rounded up to 8 dp), capped at 0.45·W.
- **Row changes (sidebar only; cover untouched):**
  - the sparkline width is computed from the leftover space (≤ 60 dp; dropped below 28 dp, with no leftover gap)
  - the right column is ≥ 72 dp and grows for large fonts
  - only the company name (and, beyond the cap, the position line's `· $value`) may ellipsize
  - the share count is a separate, never-shrinking label
  - the list header date falls back from "MMMM d" to "MMM d" so it never overlaps the More/Search pill
  - new test tags: `watchlistPane`, `rightPane`, `stockRow_*`, `rowSymbol_*`, `rowShares_*`, `rowName_*`, `rowSpark_*`, `rowPrice_*`, `rowChange_*`/`rowChangeText_*`, `rowSession*_*`, `rowPos*_*`, `listDate`, `listActions`
- **Tests:**
  - unit: `WatchlistLayoutTest` gets new tier expectations and a `sidebarRow` geometry test
  - connected: `PaneWidthDeviceTest`, covering pane width = design, full text with no overflow or ellipsis, in-bounds, no overlaps, zh/en, 840×1100, 1100×840, 704×932, 932×704, fs 1.0 and 1.3, regular and after-hours, and the cover regression
- **Screenshots:** `pane-width-r8k-{before,after}-{portrait,landscape,fold-portrait,fold-landscape}-{detail-regular,detail-ah,pnl,positions}-{zh,en}.png` (64), plus after-only fs1.3 and cover shots. Saved to `docs/screenshots/v0.1.9-pane-width/` and `~/market_viewer_notes/v0.1.9-pane-width/`.
