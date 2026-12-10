# Portfolio P&L Page Specification — `market_viewer` v0.1.9

Authoritative UI, navigation, data, calculation, and localization specification for the new **P&L / 盈亏** page in **`info.zhuoyin.marketviewer`**. It shows each held ticker **and** the whole portfolio in USD and percent for three periods:

| Period | EN label | zh-CN label | Baseline (per share) |
|---|---|---|---|
| Today | `Today` | `当日` | Existing v0.1.6 Day P&L rule ([positions.md](positions.md) §4.2, shipped `returns()` in `Positions.kt`) |
| Year to date | `YTD` | `年初至今` | Prior year-end **regular** close (split-adjusted), or avg cost if the position was opened this year |
| Since open | `Since Open` | `开仓以来` | Split-adjusted average cost (identical to the Detail card's `Unrealized P&L` / `浮动盈亏`) |

Industry grounding: [pnl-research.md](pnl-research.md). Mark-price and Day P&L rules are inherited unchanged from [positions.md](positions.md) §4. Tokens: [tokens.md](tokens.md) / [tokens.json](tokens.json). Strings follow [language.md](language.md). Round summary: [round8-v019.md](round8-v019.md) §P&L.

Reference mockups (`1 CSS px = 1 dp`, `@2x` PNGs under `mockups/png/`; **numbers are illustrative sample data, internally consistent with the formulas below — not market data**):
- Overview — EN Dark / Light: [pnl-overview-dark.html](mockups/pnl-overview-dark.html) · [pnl-overview-light.html](mockups/pnl-overview-light.html)
- Overview — 简体中文 Dark: [pnl-overview-zh-dark.html](mockups/pnl-overview-zh-dark.html)
- Empty state — EN Dark: [pnl-empty-dark.html](mockups/pnl-empty-dark.html)
- Two-pane inner landscape (`1100 × 840 dp`, table layout) — EN Dark: [pnl-two-pane-dark.html](mockups/pnl-two-pane-dark.html)

---

## 1. Scope & Non-Goals

**In scope (v0.1.9)**
1. A new page reachable from the overflow menu (`•••`) as **`P&L`** / **`盈亏`**.
2. Portfolio summary: total market value, total cost, and Today / YTD / Since Open in `$` and `%`.
3. One row per saved position (all entries in `MarketState.positions`, **independent of the watchlist** — a position whose ticker was removed from the watchlist still appears; see [round8-v019.md](round8-v019.md) item 7).
4. Empty, loading, partial-data, and unavailable states. Phone, Fold cover, single-pane landscape, and two-pane.
5. A keyless, cached source for the prior year-end regular close (Yahoo v8 chart).

**Non-goals (explicit)**
- No realized P&L, no sell transactions, no lots, no tax basis (the model stores one `shares` + `avgCost` per ticker).
- No dividends (all three metrics are **price return** on the share count). Documented on-page in the footnote.
- No time-weighted / money-weighted return and no portfolio history chart (no cash-flow ledger exists to compute them honestly — see §4.5).
- No FX conversion. Non-USD positions are shown per row in their own currency and excluded from USD totals (§4.6).
- No P&L on home-screen widgets (privacy rule of [positions.md](positions.md) §3.3 still applies).

---

## 2. Navigation & Entry Point

### 2.1 Overflow Menu Item
- Add **`P&L`** (`en`) / **`盈亏`** (`zh-CN`) as the **first** item of the Stock List `•••` menu (`216dp`, `14dp` radius; `StockList.kt` `DropdownMenu`). It is a destination page, so it leads; actions follow.
- Leading `18dp` line icon (rising line-chart glyph, `1.6dp` stroke, `color.icon.primary`), label `16sp` Regular `color.text.primary`, `minHeight = 46dp`, `0.5dp` `14dp`-inset dividers — identical to existing items.
- Always shown, even with zero positions (it opens the empty state, §6), so the feature is discoverable.
- v0.1.9 menu order (coordinated with [round8-v019.md](round8-v019.md) items 6–8: `Refresh Now` removed, all-positions editor added):

| # | EN | zh-CN | Action |
|---|---|---|---|
| 1 | `P&L` | `盈亏` | Open P&L page (this spec) |
| 2 | `Edit Watchlist` | `编辑自选股` | In-place reorder/remove |
| 3 | `Edit Positions` | `编辑持仓` | All-positions editor ([round8-v019.md](round8-v019.md) §7; label confirmed in §8) |
| 4 | `Settings` | `设置` | Settings |

### 2.2 Presentation by Window Class

| Window | Presentation | Close / Back | Holding-row tap |
|---|---|---|---|
| **Phone / Fold cover** (`< 600dp` W or `< 480dp` H) | Full-screen overlay page (`page = "PnL"` in `MainActivity`, same host as `Settings`), `color.bg.canvas` | Top-left `‹ Stocks` / `‹ 股市` and system Back restore the Stock List at its exact scroll offset | Opens Stock Detail overlay with Back label **`P&L`** / **`盈亏`**; Back returns to the P&L page at its exact scroll offset |
| **Two-pane** (`>= 840dp`, or open `>= 600dp` with `H >= 480dp`) | P&L **replaces the right Detail pane in place** (not a modal): the watchlist sidebar stays live; no sidebar row is highlighted while P&L is shown | `×` close button (top-right, `48dp` target) and system Back return to the previously shown Detail ticker | Opens that ticker in the right pane (P&L closes). Detail shows a small `‹ P&L` / `‹ 盈亏` text back affordance in its top bar only when entered from P&L |
| **Two-pane sidebar row tap while P&L open** | Switches right pane to that ticker's Detail (normal behaviour) | — | — |

Rationale for in-pane (not a `560dp` modal like Settings): the holdings table needs the full `515–739dp` pane, and keeping the sidebar's live prices visible beside P&L matches TradingView's holdings-beside-chart model ([pnl-research.md](pnl-research.md)).

### 2.3 Live Quotes While Open
- `LocalQuotesVisible` must be `true` while P&L is shown (today it is `page == "Stocks"`; extend to `page in {"Stocks","PnL"}` and to the two-pane P&L pane), so the existing foreground cadence (`10s` Regular / `15s` Pre-Post / `30s` Overnight / idle when closed, [refresh-v016.md](refresh-v016.md)) keeps marks live.
- Polled symbol set = `watchlist ∪ positions.keys` (positions are independent of the watchlist in v0.1.9). A held symbol not in the watchlist is fetched in the same batched quote request; it is never added to the watchlist implicitly.
- The `0 fps` idle-redraw invariant ([round7-v018.md](round7-v018.md) §1) holds: the page only recomposes on quote/state change.

---

## 3. Data Inputs

| Input | Source | Already in app? |
|---|---|---|
| `shares Q`, `avgCost C`, `totalCost`, `entryDate`, split `history` | `MarketState.positions` (`positions.v1`, `Positions.kt`) | Yes |
| Mark `P_cur`, `regular.close`, `regular.previous`, `activePrint`, `marketTime` | Foreground quotes + `activePrint(market)` | Yes |
| Trade date `D`, regular window | `marketSchedule(...)` (US 23/5, `9:00 PM ET` rollover) | Yes |
| Prior year-end regular close `P_ye` | **New**: Yahoo v8 chart, cached (§5) | No |
| Currency | `ChartHistory.currency` / quote meta | Yes |

---

## 4. Exact Calculations

Notation per position *i*: `Q = shares`, `C = avgCost` (split-adjusted), `Cost = totalCost` (stored; equals `Q × C` to the cent and is invariant across splits), `D = schedule.tradeDate`, `Y = D.year`.

### 4.1 Mark Price `P_cur` (unchanged)
Exactly [positions.md](positions.md) §4.1 / shipped `returns()`: `P_cur = activePrint.price` when an extended/overnight print is accepted for `D`, else `regular.close`; `null` when the quote is unavailable. When any held row uses an extended print, the summary shows the basis badge (`Incl. Overnight` / `含夜盘报价`, `Incl. Pre-Market` / `含盘前报价`, `Incl. After Hours` / `含盘后报价`; if rows differ, the active session's badge — all US 23/5 rows share one session).

### 4.2 Per-Position Metrics

| Metric | `$` | Baseline value `B` (denominator) | `%` |
|---|---|---|---|
| Market value | `MV = Q × P_cur` | — | — |
| **Today** | `Day$ = (P_cur − P_dayBase) × Q` | `B_day = P_dayBase × Q` | `Day$ / B_day × 100` |
| **YTD** | `YTD$ = (P_cur − P_ytdBase) × Q` | `B_ytd = P_ytdBase × Q` | `YTD$ / B_ytd × 100` |
| **Since Open** | `Open$ = MV − Cost` | `B_open = Cost` | `Open$ / Cost × 100` |

Baselines:
- **`P_dayBase`** (unchanged v0.1.6 rule): `C` if `entryDate == D`; else `regular.close` if `regular.time < window.regular` (overnight / pre-market of `D`); else `regular.previous`. (Shipped code sets `Day$ = Open$` for same-day entries, which is the same value.)
- **`P_ytdBase`**:
  - `entryDate < LocalDate(Y, 1, 1)` → `P_ye(Y−1)`: the last **regular-session** daily close of calendar year `Y−1` in the venue zone, split-adjusted to today (§5).
  - `entryDate >= LocalDate(Y, 1, 1)` (opened this year) → `C`. YTD then equals Since Open by definition; the row shows the quiet tag `Opened Feb 10, 2026` / `2026年2月10日 开仓` so the equality is explained, not surprising.
  - `P_ye` required but unavailable → **YTD is `null` → renders `—`**. Never fall back to cost, to `regular.previous`, to a 52-week value, or to any estimate.
- `Y` is the year of the **trade date `D`**, not the wall clock: at `9:00 PM ET Dec 31` the overnight session belongs to the first trading day of `Y+1`, so YTD rebases to the Dec 31 close at that moment (and Today == YTD for carried positions until the first close of the year — correct and expected).

Null / zero rules (each metric independently):
- `P_cur == null` → `MV`, `Day`, `YTD`, `Open` all `null` → `—`.
- `B <= 0` (e.g. `avgCost = 0` RSU/gift) → `$` still shown, `%` is `—` (matches positions.md).
- Never coerce `null` to `0`.

### 4.3 Portfolio Totals (Dollar-Weighted — Recommended & Specified)

Let `S_m` be the set of **USD** positions whose metric `m` is non-null.

```
TotalValue = Σ_{i∈S_mv}  MV_i
TotalCost  = Σ_{i∈S_mv}  Cost_i                     (same set as TotalValue, so they are comparable)
Total$_m   = Σ_{i∈S_m}   m$_i                        m ∈ {Day, YTD, Open}
Total%_m   = Total$_m / Σ_{i∈S_m} B_m,i × 100        (— if Σ B_m,i <= 0 or S_m is empty)
```

So:
- `Today %  = Σ Day$  / Σ (P_dayBase × Q)` — return on the capital as it stood at the day's baseline.
- `YTD %    = Σ YTD$  / Σ (P_ytdBase × Q)` — return on start-of-year value (or cost for positions opened this year).
- `Since Open % = Σ (MV − Cost) / Σ Cost` — return on total invested cost.

**Why dollar-weighted.** `Total%_m` is identical to the average of per-position `%` weighted by each position's baseline dollars (`Σ w_i · r_i` with `w_i = B_i / Σ B`). It is the only aggregate that (a) makes `Total$` and `Total%` describe the same money, (b) cannot be dominated by a tiny position with an extreme %, and (c) matches TradingView's portfolio `Unrealized gain % = Σ unrealized / Σ invested` and Robinhood's per-position `Total return` and day return (Modified Dietz, which reduces to `Σ Δ$ / Σ start value` when there are no intraday cash flows — always true here). TradingView's `Total gain %` / performance chart use TWR, which needs a transaction ledger we do not have (§4.5) ([pnl-research.md](pnl-research.md)). An unweighted mean of row percents is **rejected** (sample data: simple mean of the six Since-Open % is `+11.93%`, while the dollars actually gained are `+$7,423.15` on `$49,657.50` cost = dollar-weighted `+14.95%`; the unweighted mean contradicts the `$` total shown beside it; with a $50 lottery position at `+400%` the simple mean would be meaningless).

### 4.4 Worked Example (matches the mockups)
Trade date `Wed Dec 9, 2026`, Regular session; `Y = 2026`; `P_ye` = Dec 31, 2025 close.

| Sym | Q | C | Entry | P_cur | P_dayBase | P_ytdBase | Today | YTD | Since Open |
|---|---|---|---|---|---|---|---|---|---|
| NVDA | 100 | 118.40 | 2024-06-03 | 138.81 | 134.97 | 134.25 (YE) | +$384.00 +2.85% | +$456.00 +3.40% | +$2,041.00 +17.24% |
| VOO | 25 | 512.30 | 2025-03-14 | 669.37 | 679.49 | 612.80 (YE) | −$253.00 −1.49% | +$1,414.25 +9.23% | +$3,926.75 +30.66% |
| QQQ | 12 | 455.00 | 2024-11-20 | 590.20 | 588.10 | 520.40 (YE) | +$25.20 +0.36% | +$837.60 +13.41% | +$1,622.40 +29.71% |
| AAPL | 40 | 228.50 | 2026-02-10 | 245.10 | 243.70 | 228.50 (cost) | +$56.00 +0.57% | +$664.00 +7.26% | +$664.00 +7.26% |
| TSLA | 15 | 410.00 | 2025-12-01 | 352.40 | 360.00 | 445.00 (YE) | −$114.00 −2.11% | −$1,389.00 −20.81% | −$864.00 −14.05% |
| AMD | 30 | 142.00 | 2026-12-09 (today) | 143.10 | 142.00 (cost) | 142.00 (cost) | +$33.00 +0.77% | +$33.00 +0.77% | +$33.00 +0.77% |
| **Total** | | | | | Σ B = 56,949.45 | Σ B = 55,064.80 | **+$131.20 +0.23%** | **+$2,015.85 +3.66%** | **+$7,423.15 +14.95%** |

Total value `$57,080.65`, total cost `$49,657.50`.

### 4.5 Why Not TWR / MWR
TWR needs every external cash flow with timestamps; MWR/IRR needs dated contributions. The app keeps one aggregated `(shares, avgCost, entryDate)` per ticker; edits overwrite history. Any TWR would be fabricated. The page therefore labels nothing as "return" in the performance-reporting sense — only `P&L` with explicit baselines — and the footnote states "Price change only; dividends and closed trades are not included."

### 4.6 Currency
- Rows render in their quote currency using positions.md §4.3 symbols (`$`, `CA$`, `HK$`, `£`, `€`).
- **Totals include USD-quoted positions only.** If any non-USD position exists, the summary footnote reads `Totals include USD holdings only · 1 CAD holding shown separately` / `合计仅含美元持仓 · 另有 1 个 CAD 持仓单独显示`. No FX is fetched or invented in v0.1.9.

### 4.7 Partial Data Disclosure
Totals are sums over available rows **with disclosure**, never silent:
- Any held symbol with `P_cur == null` (e.g. `SPCX`): excluded from all totals; footnote `Excludes SPCX — no quote` / `不含 SPCX（暂无行情）` (list up to 2 symbols, then `+N`).
- YTD baseline missing for some rows: YTD total covers the rest and its tile shows a `ⓘ` marker; footnote `YTD excludes TSLA — year-end close unavailable · Retry` / `年初至今不含 TSLA（无法获取上年末收盘价）· 重试`.
- If **every** row lacks a metric, its total renders `—`.

### 4.8 Formatting & Color
- Inherit positions.md §4.3 exactly: `#,##0.00`, ASCII `+`/`-` before the currency symbol (`-$253.00`, never `$-253.00`), `0.00` unsigned, `tnum` everywhere.
- Percent: 2 decimals; `|x| >= 1000` → 0 decimals with grouping (`+1,234%`).
- Compaction only when width demands it (`TextMeasurer` overflow check), never by default, and only for `|x| >= $100,000`: `en` → `+$123.4K`, `+$1.24M`; `zh-CN` → `+$12.35万`, `+$1.24亿` (currency symbol kept, `万`/`亿` suffix per positions.md §4.3 `$124万`).
- Yahoo daily-bar timestamps are the session **open** (`09:30 ET`), so convert with the exchange zone and compare **dates**, never instants.
- Color: every `$` and `%` P&L value resolves via `p.market(delta, state.settings.invert)` (`.text` token). Zero → `color.text.secondary`. `null` → `—` in `color.text.tertiary`. Total Value, Cost, prices and share counts are never colored. `invertGainLoss` is never auto-flipped by language ([language.md](language.md) §2.2.5).

---

## 5. Prior Year-End Close Source (Keyless, Cached, Never Invented)

### 5.1 Request
Reuse the existing `YahooSession` (cookie + crumb, `query1` → `query2` → public fallback) exactly like the split check ([positions.md](positions.md) §5.1):

```
GET https://query1.finance.yahoo.com/v8/finance/chart/{SYMBOL}
    ?period1={epoch(Dec 15, Y−1, 00:00, venueZone)}
    &period2={epoch(Jan 1,  Y,   00:00, venueZone)}
    &interval=1d&includePrePost=false&events=split&crumb={crumb}
```

### 5.2 Parse & Validate
1. `chart.result[0].meta.symbol` must equal `SYMBOL` (same guard as `parseSplits`), else failure.
2. Zip `timestamp[k]` with `indicators.quote[0].close[k]`; convert each timestamp to a date in `meta.exchangeTimezoneName` (fallback `venue.zone`). Verified 2026-12-09: daily-bar timestamps are the `09:30 ET` session open (`1767191400` → `2025-12-31`), holidays (Dec 25, Jan 1) are simply absent, and for that window AAPL `close = 271.86` vs `adjclose = 270.9162`, NVDA `close = 186.50` vs `adjclose = 185.7677` — confirming `adjclose` is dividend-adjusted and must not be used.
3. Keep entries with `date <= Dec 31, Y−1`, `close` finite and `> 0`. Choose the **latest** such date. (`interval=1d` + `includePrePost=false` ⇒ regular-session daily bars; the window covers every possible last trading day incl. holiday-shortened weeks.)
4. Use **`close`** (split-adjusted), **not `adjclose`** (which additionally back-adjusts for dividends and would overstate a price-return YTD). Positions are split-adjusted shares/cost, so split-adjusted `close` is the matching unit.
5. No qualifying bar (IPO this year, delisted, symbol unknown, empty arrays) → **unavailable**. HTTP/parse failure → **unavailable**. Unavailable renders `—` with the §4.7 disclosure and a `Retry` action. Nothing is estimated.
6. Crypto (`BTC-USD`, 24/7, zone `UTC`): the Dec 31 UTC daily bar's `close` is used; label stays `YTD` (documented as UTC day-end in the footnote tooltip only for crypto rows).

### 5.3 Cache
DataStore key `yearEndCloses.v1` → `Map<String, YearEndClose>`:

```kotlin
@Serializable
data class YearEndClose(
    val year: Int,            // Y−1, e.g. 2025
    val date: String,         // ISO date of the bar actually used, e.g. "2025-12-31"
    val close: Double,        // split-adjusted as of fetchedOn
    val fetchedOn: String,    // trade date D when fetched
)
```

- Fetch only for held symbols that need it (`entryDate < Jan 1 of Y`), when `cache[symbol]?.year != Y−1`, on P&L page open or the once-per-trade-date position check (piggyback on `checkedDate`; zero cost in the 10 s quote loop).
- **Split invalidation**: Yahoo re-adjusts historical `close` when a split occurs. If the position's `history` contains a split with `exDate > fetchedOn`, the cached value is stale → refetch; until it succeeds YTD shows `—` (never divide the old value by a guessed ratio in v0.1.9 — refetch is authoritative).
- Re-validate once per trade date (cheap ~11-bar request). On refetch failure keep the cached value only if no split invalidated it.
- `Remove Position` deletes the symbol's cache entry. Year rollover (`D.year` changes) naturally misses the cache.

---

## 6. Layout — Phone (Reference `393 × 852 dp`)

```
| status bar 36                                                 |
| ‹ Stocks            P&L                         [⇅ Sort]   44 |
|---------------------------------------------------------------|
| PORTFOLIO · 6 HOLDINGS                ● Live · 2:14 PM EST    |
| Total Value                                                    |
| $57,080.65                                         (34sp Bold) |
| Cost $49,657.50                                                |
| ┌──────────── Today ─┬──── YTD ─────┬── Since Open ─┐         |
| │ +$131.20           │ +$2,015.85   │ +$7,423.15    │  tiles  |
| │ +0.23%             │ +3.66%       │ +14.95%       │         |
| └────────────────────┴──────────────┴───────────────┘         |
| Wed Dec 9 trading day · YTD vs Dec 31, 2025 close             |
|                                                               |
| HOLDINGS                 Today        YTD       Since Open    |  ← column header
| NVDA                                          $13,881.00      |
| 100 sh · Avg $118.40                              138.81      |
|                     +$384.00     +$456.00     +$2,041.00      |
|                      +2.85%       +3.40%        +17.24%       |
| ───────────────────────────────────────────────────────────── |
| …                                                              |
| footnote                                                       |
```

### 6.1 Top Bar (`44dp`)
- Left: back chevron (`22dp`, `color.accent.interactive`) + `Stocks` / `股市` (`15.5sp`).
- Center: `P&L` / `盈亏` (`17sp` Bold, `color.text.primary`).
- Right: sort icon button (`⇅`, `20dp`, `48dp` target) opening the sort menu (§6.5).
- On scroll past the summary (`> 120dp`), a `0.5dp` hairline appears under the bar and the bar gains a compact `Total $57,080.65 · +$131.20 today` subtitle (`12sp`, colors per §4.8) so the headline stays visible.

### 6.2 Summary Block (`paddingHorizontal = 16dp`)
1. **Eyebrow row** (`marginTop = 8dp`, `16dp` high): left `PORTFOLIO · 6 HOLDINGS` / `持仓组合 · 6 个持仓` (`11sp` SemiBold, `+0.4sp` tracking EN / `0` CJK, `color.text.secondary`); right live indicator reused from Detail footer (`5dp` green dot + `Live · 2:14 PM EST` / `实时 · 14:14 美东时间`, `11sp`, `color.text.secondary`; closed: `As of Fri 8:00 PM EST` / `截至 周五 20:00 美东时间`). Extended basis badge (§4.1) sits left of the live indicator when active.
2. **Total Value** label (`12sp`, secondary, `marginTop = 10dp`) + value (`type.displayTitle` `34sp` Bold `tnum`, `color.text.primary`, auto-shrink to `28sp` if it would overflow).
3. **Cost line** `Cost $49,657.50` / `总成本 $49,657.50` (`13sp`, secondary, `marginTop = 2dp`).
4. **Metric tiles** (`marginTop = 12dp`): one `color.bg.surface` card (`radius.card 14dp`, `0.5dp` hairline border, `height = 76dp`) split into 3 equal columns by `0.5dp` vertical `color.divider.hairline` (inset `12dp` top/bottom). Each column `padding = 10dp 12dp`:
   - Label `Today` / `当日`, `YTD` / `年初至今`, `Since Open` / `开仓以来` (`11.5sp` Medium, secondary).
   - `$` value (`17sp` Bold `tnum`, semantic color; shrinks to `15sp` then compacts per §4.8).
   - `%` value (`13sp` SemiBold `tnum`, same color).
   - Column order is fixed **Today → YTD → Since Open** (short → long horizon), and the holdings columns use the same order.
5. **Basis caption** (`marginTop = 8dp`, `11sp`, `color.text.tertiary`, max 2 lines): `Wed Dec 9 trading day · YTD vs Dec 31, 2025 close` / `12月9日 周三交易日 · 年初至今对比 2025年12月31日收盘价`.

### 6.3 Holdings Section
- Header row (`marginTop = 20dp`, `28dp`): left `HOLDINGS` / `持仓明细` (`type.sectionHeader`); right three column captions aligned to the row grid (`Today`, `YTD`, `Since Open` / `当日`, `年初至今`, `开仓以来`; `10.5sp` SemiBold, `color.text.tertiary`, right-aligned in each column). `0.5dp` hairline below.
- **Holding row** (`minHeight = 96dp`, `paddingHorizontal = 16dp`, `paddingVertical = 12dp`, full-row clickable, ripple):
  - Line 1 (`22dp`): ticker `type.rowTicker` (`17sp` Bold) left; market value `16sp` SemiBold `tnum` right.
  - Line 2 (`17dp`): `100 sh · Avg $118.40` / `100股 · 均价 $118.40` (`12.5sp`, secondary) + optional tag pill (`Opened today` / `今日开仓`, `Opened Feb 10, 2026` / `2026年2月10日 开仓`, extended badge) (`10sp` SemiBold, `color.bg.surfaceElevated`, `4dp` radius); right: last mark `138.81` (`12.5sp` Medium `tnum`, secondary).
  - Line 3 (`marginTop = 8dp`, `34dp`): 3 equal columns occupying the row's right `75%` (left `25%` empty, aligned under the header captions — keeps numbers in vertical columns for scanning). Each: `$` (`13.5sp` SemiBold `tnum`, semantic) over `%` (`11.5sp` Medium `tnum`, semantic), right-aligned.
  - `0.5dp` hairline inset `16dp` between rows.
- **Default sort**: market value, descending (largest position first). Ties → watchlist order, then symbol.
- **Footnote** (after last row, `paddingHorizontal = 16dp`, `marginTop = 14dp`, `11sp`, `color.text.tertiary`, `lineHeight 15sp`):
  - `Today follows the US 23/5 trading day. YTD compares with each stock's last regular close of 2025 (or your cost if opened in 2026). Since Open compares with your split-adjusted average cost. Price change only; dividends are not included. Quotes from Yahoo Finance.`
  - zh: `当日盈亏按美股 23/5 交易日计算。年初至今对比各股票 2025 年最后一个常规交易日收盘价（2026 年开仓则对比持仓成本）。开仓以来对比拆股调整后的平均成本。仅计算价格变动，不含分红。行情来自 Yahoo Finance。`
  - Plus any §4.6 / §4.7 disclosure lines above it, in `color.status.warningText` only for missing-data lines.
- Bottom `contentPadding = 24dp + navigationBars`. No Business News dock on this page.

### 6.4 Fold Cover (`345dp`) & Narrow (`< 360dp`)
- Horizontal padding `14dp`; tile `$` `15sp`, `%` `12sp`; row grid uses the full width under line 2 (left `25%` gutter removed); row caption `Since Open` → `Open` / `开仓` in the header only (full label kept in TalkBack).

### 6.5 Sort Menu
Anchored `220dp` dropdown (same component as Settings dropdowns): `Market value` / `持仓市值` (default, checked), `Today` / `当日盈亏`, `YTD` / `年初至今盈亏`, `Since Open` / `开仓以来盈亏`, `Symbol` / `代码`. `$`-based, descending (Symbol ascending). Kept for the session (not persisted) in v0.1.9.

### 6.6 Single-Pane Landscape (`paneH < 440dp && paneW >= 600dp`, e.g. `852 × 393`)
Use the table layout of §7.2 with the summary collapsed into one `64dp` strip: Total Value (`22sp` Bold) + Cost on the left, three inline tiles on the right.

---

## 7. Layout — Two-Pane

### 7.1 Pane Width `< 600dp` (inner portrait `840 × 1100`, `515dp` pane)
Phone layout (§6) inside the right pane, `paddingHorizontal = 20dp`, `×` close instead of `‹ Stocks`, title `P&L` as a `28sp` Bold large title (matches Detail ticker scale).

### 7.2 Pane Width `>= 600dp` (inner landscape `1100 × 840`, `739dp` pane; `maxWidth = 760dp`)
- **Header** (`56dp`): `P&L` / `盈亏` (`28sp` Bold) left; live indicator + `×` right.
- **Summary row** (`96dp`): left block Total Value (`30sp` Bold) + `Cost …` line; right a `420dp` tile card with the 3 columns of §6.2.
- **Basis caption** under the summary.
- **Holdings table** (`row height = 56dp`, header `32dp` sticky):

| Column | Width | Content |
|---|---|---|
| Symbol | `weight(1.4)` | Ticker `16sp` Bold over `100 sh · Avg $118.40` `12sp` secondary (+ tag pill) |
| Price | `84dp` | Mark `14sp` Medium `tnum`, right |
| Value | `112dp` | MV `14sp` SemiBold `tnum`, right |
| Today | `weight(1)` | `$` `14sp` SemiBold over `%` `12sp`, semantic, right |
| YTD | `weight(1)` | same |
| Since Open | `weight(1)` | same |

- Column headers (`11sp` SemiBold `color.text.tertiary`) are tappable to sort (tap again toggles direction; active header `color.text.primary` + `▾`/`▴`). Same sort keys as §6.5.
- Footnote below the table, `maxWidth = 640dp`.

---

## 8. Empty, Loading & Error States

### 8.1 Empty (no positions)
Mockup: [pnl-empty-dark.html](mockups/pnl-empty-dark.html). Same top bar (sort hidden).
- Centered block (`marginTop = 72dp`): `56dp` circle (`color.bg.surfaceElevated`) with `28dp` line-chart glyph (`color.text.secondary`).
- Title `No positions yet` / `暂无持仓` (`20sp` Bold, `marginTop = 16dp`).
- Body (`14sp`, secondary, centered, `maxWidth = 300dp`): `Add shares and average cost to any stock to see Today, YTD and Since Open P&L here.` / `为任意股票添加持仓数量与平均成本，即可在此查看当日、年初至今与开仓以来的盈亏。`
- Section `ADD FROM WATCHLIST` / `从自选股添加` (`marginTop = 28dp`, `type.sectionHeader`) followed by up to 6 watchlist rows (`52dp`: ticker `16sp` Bold + company `12.5sp` secondary + trailing `+ Add` / `+ 添加` pill `color.accent.interactive`). Tapping opens the **existing** Add Position sheet/dialog (positions.md §2.2, round7 IME rules) for that ticker; on Save, the page transitions to the populated layout in place.
- If the watchlist is also empty: CTA `Search Stocks` / `搜索股票` instead of the list.

### 8.2 Loading
- Positions exist, quotes not yet loaded: summary and row values render `color.shimmer.*` bars (`14dp` tall, widths matching typical text), no fake numbers; ticker/shares/avg (local data) render immediately.
- YTD baseline loading: only YTD cells shimmer; Today and Since Open render as soon as quotes arrive.

### 8.3 Offline / Stale
- Use the app-wide stale rule from [round8-v019.md](round8-v019.md) item 4; when stale, show the existing offline strip under the top bar and compute from cached quotes, with the live indicator replaced by `As of …` / `截至 …`.

---

## 9. Accessibility
- Each holding row is one merged node: `NVDA, 100 shares, market value $13,881.00. Today up $384.00, 2.85 percent. Year to date up $456.00, 3.40 percent. Since open up $2,041.00, 17.24 percent.` / `NVDA，100 股，持仓市值 13,881.00 美元。当日盈利 384.00 美元，2.85%。年初至今盈利 456.00 美元，3.40%。开仓以来盈利 2,041.00 美元，17.24%。` ("up/down", "盈利/亏损" — never color-only).
- `—` is announced as `unavailable` / `暂无数据`.
- Tiles: `Today, up $131.20, 0.23 percent`.
- Min touch target `48dp`; font scale `1.3×` must not clip tiles (they grow vertically, the `76dp` height is a minimum).

---

## 10. Strings (`en` / `zh-CN`)

| Key | `en` | `zh-CN` | Surface |
|---|---|---|---|
| `menu_pnl` | `P&L` | `盈亏` | Overflow menu item |
| `pnl_title` | `P&L` | `盈亏` | Page title / two-pane header |
| `pnl_back_label` | `P&L` | `盈亏` | Detail back label when opened from P&L |
| `pnl_close` | `Close P&L` | `关闭盈亏` | `×` contentDescription |
| `pnl_eyebrow` | `PORTFOLIO · %1$d HOLDINGS` | `持仓组合 · %1$d 个持仓` | Summary eyebrow (plural: `1 HOLDING`) |
| `pnl_total_value` | `Total Value` | `总市值` | Summary label |
| `pnl_total_cost` | `Cost %1$s` | `总成本 %1$s` | Summary cost line |
| `pnl_today` | `Today` | `当日` | Tile / column |
| `pnl_ytd` | `YTD` | `年初至今` | Tile / column |
| `pnl_since_open` | `Since Open` | `开仓以来` | Tile / column |
| `pnl_since_open_short` | `Open` | `开仓` | Narrow column header |
| `pnl_basis_caption` | `%1$s trading day · YTD vs %2$s close` | `%1$s交易日 · 年初至今对比 %2$s收盘价` | Under tiles (`%2$s` = `MMM d, yyyy` / `yyyy年M月d日`) |
| `pnl_holdings` | `HOLDINGS` | `持仓明细` | Section header |
| `pnl_tag_opened_today` | `Opened today` | `今日开仓` | Row tag |
| `pnl_tag_opened_on` | `Opened %1$s` | `%1$s 开仓` | Row tag (opened this year) |
| `pnl_sort` | `Sort` | `排序` | Sort button a11y |
| `pnl_sort_value` | `Market value` | `持仓市值` | Sort option |
| `pnl_sort_today` | `Today` | `当日盈亏` | Sort option |
| `pnl_sort_ytd` | `YTD` | `年初至今盈亏` | Sort option |
| `pnl_sort_open` | `Since Open` | `开仓以来盈亏` | Sort option |
| `pnl_sort_symbol` | `Symbol` | `代码` | Sort option |
| `pnl_empty_title` | `No positions yet` | `暂无持仓` | Empty |
| `pnl_empty_body` | `Add shares and average cost to any stock to see Today, YTD and Since Open P&L here.` | `为任意股票添加持仓数量与平均成本，即可在此查看当日、年初至今与开仓以来的盈亏。` | Empty |
| `pnl_empty_add_from` | `ADD FROM WATCHLIST` | `从自选股添加` | Empty section |
| `pnl_empty_add` | `Add` | `添加` | Empty row pill |
| `pnl_excludes_no_quote` | `Excludes %1$s — no quote` | `不含 %1$s（暂无行情）` | Disclosure |
| `pnl_ytd_excludes` | `YTD excludes %1$s — year-end close unavailable` | `年初至今不含 %1$s（无法获取上年末收盘价）` | Disclosure |
| `pnl_usd_only` | `Totals include USD holdings only · %1$d %2$s holding shown separately` | `合计仅含美元持仓 · 另有 %1$d 个 %2$s 持仓单独显示` | Disclosure |
| `pnl_footnote` | *(§6.3 text)* | *(§6.3 text)* | Footnote (`%1$d` years substituted) |
| `pnl_unavailable_a11y` | `unavailable` | `暂无数据` | TalkBack for `—` |
| `pnl_a11y_up` / `pnl_a11y_down` | `up` / `down` | `盈利` / `亏损` | TalkBack direction |

Existing keys reused: `pos_basis_extended`, `live_updated`, `live_as_of`, `action_retry`, `empty_search_cta`, `pos_row_shares_short`.

---

## 11. Conformance Checklist
1. `•••` shows `P&L` / `盈亏` first; opens the page with 0 or more positions.
2. Today per row equals the Detail card's `Day P&L` for the same ticker at the same instant (same `returns()` call — do not reimplement).
3. Since Open per row equals the Detail card's `Unrealized P&L`.
4. YTD uses `close` (not `adjclose`) of the last regular daily bar `<= Dec 31, Y−1`; `Y = tradeDate.year`; opened-this-year rows use cost and show the `Opened …` tag.
5. YTD with a failed/missing baseline shows `—` and a disclosure; never cost, previous close, or `0`.
6. Totals are dollar-weighted per §4.3; worked example §4.4 reproduces exactly (unit test).
7. Non-USD rows excluded from totals with disclosure; unpriced rows excluded with disclosure.
8. All P&L colors follow `invertGainLoss`; toggling it recolors the page live; switching language never flips colors.
9. Positions not in the watchlist are listed and live-polled.
10. Phone, Fold cover, single-pane landscape, two-pane portrait (`515dp`) and landscape (`739dp`, table) layouts match §6–§7 with zero clipping at `1.3×` font scale.
11. Holding-row tap → Detail (phone overlay with `‹ P&L`; two-pane in place) and Back returns to P&L at the same scroll offset.
12. Page idles at `0 fps` between quote updates.
