# `market_viewer` v0.1.9 Widget Revision (Round 8c) — Design Summary

- **Repo:** `/home/zyin/dev/market_viewer` (local tip `b770ead`, version stays **0.1.9**, `versionCode 10`)
- **Scope:** Design specs and `@2x` HTML/PNG mockups under `docs/design/**` only (no Kotlin/XML source edited; prior uncommitted Round 8b edits preserved; left uncommitted; no git push or remote changes).
- **Authoritative spec:** `docs/design/round8c-widget-footer-icons.md`
- **Updated index/reference docs:** `docs/design/widgets.md` (header callout + §3.7), `docs/design/round8b-widget-columns.md` (Round 8c pointer), `docs/design/README.md` (core doc table, mockups table, item 12).

---

## 1. Footer Removal on `2×2` & `2×4` Only (+ Refresh Affordance Decision)

- **Removed on `2×2` (`Small`) and `2×4` (`Medium`) only:**
  - Fixed `16.5dp` bottom caption bar (`R.id.caption_bar` + `R.id.caption_rule` in `widget.xml`) → `View.GONE` in all sessions.
  - Scrollable list footer row (`widget_footer.xml`, `R.id.footer`, `28–30dp`) → omitted whenever the watchlist is non-empty (`TickerService.getCount() = if (it.isEmpty()) 1 else it.size`), preventing stray footers on short watchlists and preventing broken whole-row pitch at scroll end.
- **Unchanged on `4×4` (`Large`):** `27.5dp` top header (`Stocks Dec 7`, session pill, timestamp, `↻` button) and `16.5dp` fixed bottom caption bar (`Close · Fri Dec 4 | ☾ Mon Dec 7 trading day`) remain intact.
- **Refresh & click affordance audit (no silent removal):**
  - Tapping any ticker row on `2×2`/`2×4` still opens `MainActivity` (`WidgetTapActivity`), which immediately triggers Round 8 item 4 foreground launch refresh (`ON_START`) and updates all widgets synchronously (`StockWidget.updateAll`).
  - Periodic background refresh (`WorkManager` `15/30/60m`, `AlarmManager` `1/5m`) continues unchanged.
  - Best-effort screen-on/unlock refresh (`ACTION_SCREEN_ON` + `ACTION_USER_PRESENT` → `needsWakeRefresh()` → expedited `QuoteWorker`) continues unchanged on all intervals, including `Interval.Manual`.
  - Dedicated in-widget manual refresh (`↻` header button + `caption_bar` tap) stays on `4×4`; `WidgetTapActivity`'s `refresh=true` branch is retained.
  - Trade-off documented explicitly: a user on `Manual only` with *only* `2×2`/`2×4` widgets refreshes by unlocking during an active session (wake refresh) or tapping any row to open the app (`ON_START` refresh).

---

## 2. Session Icons on Every Extended Row (`2×2`, `2×4`, `4×4`)

- **No ladder level drops the session icon** (including `2×2` `132dp` Fold cover and L5-stacked overflow). Round 8b's L2 ("drop glyph, tint price") is deleted.
- **Icon vocabulary (consistent with app, shape-distinct + color-distinct down to `7dp`):**
  - **Overnight:** `R.drawable.session_overnight` (crescent moon) — `#9E9BFF` Dark / `#4338CA` Light.
  - **Pre-Market:** `R.drawable.session_pre_market` (sunrise over horizon + 3 rays) — `#64D2FF` Dark / `#006B9A` Light.
  - **After Hours:** `R.drawable.session_after_hours` refined to a **twilight half-disc (`◐`)** — `#BF94FF` Dark / `#6001D2` Light — replacing the near-duplicate sun-over-horizon vector so Pre-Market and After Hours are 100% shape-distinct at `7–9.5dp` even without color, matching `Session.glyph = "◐"` in `SessionDisplay.kt` and `4×4` chrome.
- **Right-aligned session column (`R.id.session_col`):**
  - Renders `R.id.session_icon` (cached tinted vector `Bitmap`, `7.0–9.5dp`) immediately left of `R.id.session_quote` (`color.text.secondary` full-precision price, plus `p.market(...).stroke` `%` at L0) inside a fixed-width `gravity="end|center_vertical"` `LinearLayout` (`setMinimumWidth(fit.sessionPx + gap)` — API 26–35 safe).
  - Rows without an extended print (`IBKR`, `SPCX`, waiting handoffs) hide `R.id.session_icon` and set `R.id.session_quote` to `""` while keeping `R.id.session_col` at the exact same fixed width so the sparkline never shifts.
  - Regular hours / closed / paused / no prints omit `R.id.session_col` widget-wide (`View.GONE`).

---

## 3. Compact Typography, Sparkline Preservation & Whole-Row Counts

- **Base fonts stepped down `1–1.5sp` across all sizes** (`COMPLEX_UNIT_DIP`), keeping full-precision cents and the `2×2` sparkline at every size (`16×13dp` inline floor with spare-width expansion, `40dp` floor on `2×4`/`4×4`):
  - `2×2` base (`L0/L1`): `12.5 / 9.5 / 11.5 / 9` (`43×13.5` cap, `8.5dp` icon, `28×15` spark).
  - `2×4` base (`L0/L1`): `13.5 / 10.5 / 12 / 9.5` (`56×13.5` cap [`52` W3], `9.5dp` icon, `54×18` spark [`48×17` `< 330dp`]).
  - `4×4` base (`L0/L1`): `13.5 / 10.5 / 9.5 comp / 12.5 / 10` (`58×15` cap [`54` W3], `9.5dp` icon, `56×19` spark [`50×18` `< 330dp`]).
- **Per-window `2×2` fonts (Extended / Regular):**
  - Ref `168×162` & Fold inner port `168×200`: **L3** (`11 / 8.5 / 10.5 / 8`, `7.5dp` icon, `28×15` spark) / **L0** (`12.5 / 11.5 / 9`).
  - Fold inner land `196×156`: **L1** (`12.5 / 9.5 / 11.5 / 9`, `8.5dp` icon, `28×15` spark) / **L0**.
  - Fold cover `4×5` `152×180`: **L4** (`10 / 8 / 10 / 8`, `7.5dp` icon, `25×14` spark) / **L0**.
  - Fold cover `5×6` `132×140`: **L5** (`8.5 / 7.5 / 8.5 / 7`, `7.0dp` icon, full `668.42`, `16–18×13` spark; L5-stacked only on overflow) / **L3** (`11 / 10.5 / 8`).
- **Per-window `2×4` & `4×4` levels:** **L0** on all devices except `4×4` Fold cover `5×6` `268×292` (**L1**, `9.5dp` icon + price, `sessCol 45`) and `2×4` `268×140` (**L0** `41/40`, falling to **L1** if device Bold is wider).
- **Whole-row counts (`minRowDp`: `28.0dp` on `2×2`/`2×4`, `33.0dp` on `4×4`; `maxWholeRowDp = 40.0dp` everywhere, zero half rows, corner-safe `R = 28dp` insets unchanged):**

| Device & Grid | `2×2` & `2×4` Overnight (8b → **8c**) | `2×2` & `2×4` Regular (8b → **8c**) | `4×4` Overnight (8b → **8c**) | `4×4` Regular (8b → **8c**) |
|---|---|---|---|---|
| Pixel Ref (`162` / `346`, `R=24`) | `4` → **`5` whole** (`29.0dp`) | `4` → **`5` whole** (`29.0dp`) | `7+peek` → **`8` whole** (`35.5dp`) | `8` → **`9` whole** (`33.0dp`) |
| One UI Ref (`162` / `346`, `R=28`) | `4` → **`5` whole** (`28.5dp`) | `4` → **`5` whole** (`28.5dp`) | `7+peek` → **`8` whole** (`35.0dp`) | `8` → **`9` whole** (`33.0dp`) |
| Fold Cover `5×6` (`140` / `292`) | `3` → **`4` whole** (`30.5dp`) | `3` → **`4` whole** (`30.5dp`) | `6` → **`7` whole** (`33.0dp`) | `6+peek` → **`7` whole** (`35.0dp`) |
| Fold Cover `4×5` (`180` / `368`) | `4` → **`5` whole** (`32.0dp`) | `5` → **`5` whole** (`32.0dp`) | `8` → **`9` whole** (`33.5dp`) | `8+peek` → **`9` whole** (`35.5dp`) |
| Fold Inner Portrait (`200` / `408`) | `5` → **`6` whole** (`30.0dp`) | `5` → **`6` whole** (`30.0dp`) | `9` → **`10` whole** (`34.0dp`) | `9+peek` → **`10` whole** (`36.0dp`) |
| Fold Inner Landscape (`156` / `320`) | `3` → **`4` whole** (`34.5dp`) | `4` → **`4` whole** (`34.5dp`) | `7` → **`7` whole** (`37.0dp`) | `7+peek` → **`8` whole** (`34.0dp`) |

---

## 4. Mockups Generated (`docs/design/mockups/` & `png/`, all `< 300 KB`)

- `widget-2x2-nofooter-overnight-{dark,light}.{html,png}` (`57.4 KB` / `60.4 KB`)
- `widget-2x2-cover-nofooter-overnight-{dark,light}.{html,png}` (`216.9 KB` / `241.0 KB`)
- `widget-2x4-nofooter-overnight-{dark,light}.{html,png}` (`39.7 KB` / `43.9 KB`)
- `widget-4x4-icons-overnight-{dark,light}.{html,png}` (`73.9 KB` / `75.7 KB`)
- `widget-sessions-pre-post-{dark,light}.{html,png}` (`77.5 KB` / `78.8 KB`)
