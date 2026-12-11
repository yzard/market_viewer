# Market Viewer v0.1.8 Design Summary (Round 7 — Fold 8 Field-Test Fixes)

## Scope & Guardrails
- **Target**: `info.zhuoyin.marketviewer` v0.1.8 (from tip `db9f02a` / `0.1.7`), addressing all six issues observed during physical Galaxy Z Fold 8 testing of `0.1.6` / `0.1.7`.
- **Master Spec**: `docs/design/round7-v018.md`.
- **Source untouched**: Docs-only edits under `docs/design/**`, `docs/market-schedule.md`, and `docs/refresh.md`; zero Kotlin/XML edits; all changes left uncommitted with no git push.

## Key Design Decisions (Issues 1–6)

1. **Idle Redraw / Battery & Motion Invariant (P0)**:
   - **Confirmed root cause**: `StockList.kt:294–298` (`LiveStatus`) runs `rememberInfiniteTransition` forever on both `StockList` and `StockDetail` during active sessions, continuously invalidating Compose and re-recording `StockList`'s `PullToRefreshBox` `GraphicsLayer` + `24dp` News-dock blur (~50 fps, 35–55% CPU, stalling screen-reading automation). `ChartSkeleton.kt` and `LoadingBar` are transient-only; `SessionDisplay.displayClock()` already ticks once per minute (keep once-per-minute).
   - **Decision**: Replace the continuous `LiveStatus` pulse with a **static `5dp` green dot (`alpha = 1.0f`)**. Optional bounded one-shot pulse (`1.0 → 0.55 → 1.0`, `360ms`, non-repeating) is permitted **only** when displayed quote values actually change (never on no-op ticks, skipped when animations disabled).
   - **Idle-redraw rule**: Zero infinite animations on steady-state screens (`0 fps` idle target when quotes are unchanged and no transient loading UI/gesture is active); scope `pollStatus` reads inside `LiveStatus` so unchanged polls never invalidate `StockList`'s blurred `GraphicsLayer`.

2. **Overnight → Pre-Market Handoff (`3:55–4:00+ AM ET`, States `H1–H4`)**:
   - **Confirmed root cause**: Nasdaq's `window.overnightEnd` is `3:55 AM` while `schedule.session` remains `OVERNIGHT` until `4:00 AM`; `ForegroundQuotes.mergeQuote()` overwrote valid `< 3:55 AM` held prints with `null` when a poll returned no accepted print, and `Yahoo.sessionQuotes()` alternated cached vs. uncached responses on consecutive ticks.
   - **Decision (`H2` Nasdaq `3:55–4:00 AM`)**: **Hold last valid `< 3:55 AM` overnight print** idempotently (monotonic retention across all active extended sessions; never clear to `"No overnight trades yet"` / `"暂无夜盘成交"` or collapse `74dp` rows). Arca (`VOO`) stays active in `H1` until `4:00 AM`.
   - **Decision (`H3` `>= 4:00:00 AM` until first pre-market print)**: Single stable Pre-Market waiting state (never oscillating back to overnight or missing-overnight):
     - **Stock List (`74dp`, zero height jump)**: `☀ Pre-Market` | `Awaiting quote` (`☀ 盘前` | `等待报价`) for eligible US 23/5 tickers with `quote != null` (replaces in place when `H4` print arrives; held-position rows keep the compact `100 sh`/`100股` pill; unavailable `SPCX` stays `68dp`).
     - **Stock Detail**: `[☀ Pre-Market] Awaiting quote` (`[☀ 盘前] 等待报价`), keeping completed overnight trace in `DayChart`.
     - **Widgets**: `2×4` & `4×4` show `☀ Pre · Awaiting quote` (`W3`: `☀ Pre · Awaiting`; `zh-CN`: `☀ 盘前 · 等待报价`) for `quote != null`; `2×2` stays `View.GONE` (ticker centered, `☀ Pre-Market` / `☀ 盘前` footer).
     - Apply the same `H3` waiting behavior at `4:00 PM` `AFTER_HOURS` open; evaluate header and `activePrint` against the same `MarketSchedule` instance per frame.

3. **Chinese Timezone Label (`GMT-05:00` → `美东时间`)**:
   - **Confirmed root cause**: `Language.kt:28` maps `"EEE h:mm a z" -> "E HH:mm z"`, which Android ICU renders as `GMT-05:00` (EST) / `GMT-04:00` (EDT) under `zh-CN`.
   - **Decision**: Map `America/New_York` and `America/Toronto` (covering **both** EST `-05:00` and EDT `-04:00`) under `zh-CN` to **`美东时间`** in all full headers, Detail Line 3/4, List strips, and closed `LiveStatus` (`截至 周五 20:00 美东时间`), and **`美东`** on `DayChart` X-axis at all widths (including `< 345dp` Fold Cover), scrub readouts, and early-close widgets. Map other built-in zones in `zh-CN`: `America/Chicago` → `美中时间`/`美中`, `Europe/London` → `伦敦时间`/`伦敦`, `Asia/Hong_Kong` → `香港时间`/`港时`, `UTC` → `UTC`. English stays `EST`/`EDT`/`ET`.

4. **Edit Watchlist Polling**:
   - Remove `!edit` from `watching` and `LocalQuotesVisible` in `MainActivity.kt` so foreground real-time polling stays active while `Edit Watchlist` is open (in-place mode on `Stocks`, keeping Two-Pane right `StockDetail` live and preventing false `"Delayed · Retrying"` / `"行情延迟 · 重试中"` banners). Keep `EditWatchlist` top bar unchanged; only full-screen modal leaves (`Settings`, `News`, `Search` without `searchDetail`) pause polling.

5. **Copy Unification: `"day"` → `"trading day"` (EN) & `"交易日"` (`zh-CN`)**:
   - Audited and replaced all three bare `"day"` code sites (`MarketSchedule.kt:118`, `StockWidget.kt:188`, `StockWidget.kt:192`) with **`trading day`**:
     - List & Detail compact (`< 360dp`): `Mon Dec 7 trading day · Sun 10:48 PM` (`zh-CN`: `12/7 周一交易日 · 周日 22:48`).
     - `4×4` footer (`W3` & `W4` unified): `Close · Fri Dec 4` | `☾ Mon Dec 7 trading day` (`zh-CN`: `收盘 · 12月4日 周五` | `☾ 12月7日 周一交易日`, `W3`: `12/4 周五` / `12/7 周一交易日`).
     - `2×4` footer: `W4` `☾ Mon Dec 7 trading day · Close · Fri Dec 4` | `Sun 10:48 PM ↻` · `W3` `☾ Dec 7 trading day · Fri Dec 4` | `Sun 10:48 PM ↻` (`zh-CN`: `W4` `☾ 12月7日 周一交易日 · 收盘 · 12月4日 周五` · `W3` `☾ 12/7 周一交易日 · 收盘 · 12/4 周五`).
     - `2×2` footer unchanged (no `"day"` phrase). Confirmed `zh-CN` uses **`交易日`** uniformly.

6. **Position Form Keyboard in Landscape**:
   - Add `android:windowSoftInputMode="adjustResize"` on `MainActivity`.
   - Split `PositionEditor` into fixed Header + scrollable middle form (`Modifier.weight(1f, fill = false).verticalScroll(...)`) + **pinned sticky `Save Position` / `保存持仓` bar** directly above the IME (with `< 180dp` ultra-short fallback into scroll).
   - **`Dialog` (Two-Pane / Fold)**: `DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)` + full-size scrim `Box` with `.safeDrawingPadding().imePadding()`.
   - **`ModalBottomSheet` (Phone portrait & landscape)**: `contentWindowInsets = { WindowInsets(0) }` + `.navigationBarsPadding().imePadding()` on the root sheet `Column`.

## Files Created / Updated
- **Created**:
  - `docs/design/round7-v018.md`
  - `docs/design/mockups/list-handoff-nasdaq-{dark,light}.html` + `docs/design/mockups/png/list-handoff-nasdaq-{dark,light}.png` (`178 KB` / `177 KB`, `@2x`)
  - `docs/design/mockups/detail-waiting-pre-zh-{dark,light}.html` + `docs/design/mockups/png/detail-waiting-pre-zh-{dark,light}.png` (`140 KB` / `138 KB`, `@2x`)
- **Updated**:
  - `docs/design/sessions.md` (§4.1, §4.3, new §4.5 handoff state machine, §7.2)
  - `docs/design/language.md` (§3.1–§3.2 `美东时间`/`美东` & `trading day`, §4.6–§4.7 string keys)
  - `docs/design/refresh-v016.md` (§3.5 Edit Watchlist polling, §4.2–§4.3 static Live dot & `美东时间`)
  - `docs/design/positions.md` (§2.2 landscape keyboard sticky Save & IME host rules)
  - `docs/design/widgets.md` (§3.4 `"trading day"` footers & `H3` Pre-Market waiting subtitle)
  - `docs/design/design-spec.md` (List header `"trading day"` & `美东时间`)
  - `docs/design/README.md` (indexed `round7-v018.md`, 4 mockups, and v0.1.8 handoff highlight)
  - `docs/market-schedule.md` (`3:55–4:00 AM` Nasdaq handoff retention & `4:00 AM` transition)
  - `docs/refresh.md` (Edit Watchlist active polling & idle-redraw animation invariant)
