# Market Viewer v0.1.7 Design Summary (`2×2` & `2×4` Widget Session Subtitles)

## Scope & Non-Changes
- **Scope**: `2×2` (Small) and `2×4` (Medium) home-screen widgets ONLY.
- **`4×4` (Large) widget**: **Unchanged from v0.1.6** (keeps Company Name during Regular / closed / no-print rows and keeps its per-row extended line during active extended sessions).
- **App watchlist**: **App watchlist unchanged** (full-width phone and Two-Pane sidebar rows at `68–74dp` already fit both Company Name and the extended-hours sub-row cleanly).
- **Source untouched**: Only `docs/design/**` files were updated/created; all changes left uncommitted with no git push.

## Key Design Decisions
1. **Company Name Permanently Removed on `2×2` & `2×4`**: Never bind `ticker.name` to `R.id.company` on `WidgetSize.Small` or `WidgetSize.Medium`.
2. **Session-Subtitle Slot (`R.id.company`)**:
   - **Active `OVERNIGHT`, `PRE_MARKET`, `AFTER_HOURS`** (`quote.activePrint(schedule) != null`): `View.VISIBLE`, `9.5dp` (`COMPLEX_UNIT_DIP`, matching `type.widgetExtendedSub`), SemiBold (`600` / `StyleSpan(Typeface.BOLD)`), `LH 11.5–12dp`, `LS -0.1sp`, `tnum` (add `fontFeatureSettings="tnum"` to `R.id.company`), `maxLines = 1`, `ellipsize = end`, bounded by `@+id/identity` (`weight(1f)`).
   - **Regular Hours (`REGULAR`, incl. early close)**: **`View.GONE`** — zero blank `9.5sp` gap; ticker vertically centers cleanly inside `@+id/columns` (`gravity="center_vertical"`).
   - **Closed / Paused / Holiday / Weekend (`!session.active`)**: **`View.GONE`** (do not carry forward stale prior-session prints; reuses `quote.activePrint(schedule)` verbatim and stays honest alongside `"Paused"` / `"Closed"` / `"Holiday"` caption bars).
   - **Unavailable (`SPCX`) & No-Print Tickers (`IBKR` overnight)**: **`View.GONE`** (ticker vertically centers; never shows `"—"`, `"N/A"`, or company name).
   - **Inline `R.id.session_glyph`**: stays `View.GONE` (marker is inline at start of subtitle `SpannableString`).
3. **Color Tokens (All `>= 4.5:1` WCAG AA)**:
   - Session marker/label: `color.session.<key>.glyph` / `chipText` (`Session.tint(p)` — Overnight `#9E9BFF`/`#4338CA`, Pre `#64D2FF`/`#006B9A`, Post `#BF94FF`/`#6001D2`).
   - Session price: **`color.text.secondary`** (`#8E8E93` Dark `5.25:1` / `#6C6C70` Light `5.18:1`) for calm hierarchy subordinate to the primary right-hand regular price.
   - Session `%` change (when shown): `color.market.<resolved>.text` (`p.market(pct, invert).stroke`), honoring `invertGainLoss`.
4. **Exact Format Strings (EN & `zh-CN`) & `2×2` Width Justification**:
   - **`2×2` Narrow `W1` (`< 155dp`, col `54dp`) & Standard `W2-Std` (`155–187dp`, col `56dp` @ `168dp`)**: **`☾ 668.42`** / **`☀ 139.40`** / **`◐ 138.45`** (identical EN & `zh-CN`; `36.9dp` 3-digit / `42.2dp` 4-digit). *Why no `%`*: at `9.5sp` `tnum`, `☾ 668.42 -0.14%` is `67.5dp` and bare `668.42 -0.14%` is `59.7–65.0dp`, overflowing `56dp` (`168dp` Ref) and `54dp` (Fold Cover `5×6`).
   - **`2×2` Wide `W2-Wide` (`188–239dp`, col `76–84dp`, e.g. Fold Inner Landscape `196dp`)**: **`☾ 668.42 -0.14%`** (`67.5–72.8dp`, identical EN & `zh-CN`).
   - **`2×4` Full `W4` (`>= 290dp`, col `144–168dp`)**: **`☾ Overnight 668.42 -0.14%`** / **`☀ Pre 139.40 +0.43%`** / **`◐ Post 138.45 -0.26%`** (`zh-CN`: **`☾ 夜盘`** / **`☀ 盘前`** / **`◐ 盘后`**; `84.6–110.1dp`).
   - **`2×4` Medium `W3` (`260–289dp`, Fold Cover `5×6` `268dp`, col `118dp`)**: **`☾ Night 668.42 -0.14%`** / `☀ Pre` / `◐ Post` (`zh-CN` unchanged; `84.6–92.3dp`).
   - **`2×4` Tight `W3-Min` (`240–259dp`, col `90–109dp`)**: **`☾ 668.42 -0.14%`** (`67.5–72.8dp`).
   - **Bilingual Keys**: 100% reuses existing `language.md` §4.7 keys (`session_overnight`, `session_overnight_short`, `session_pre_short`, `session_post_short`) and `Session.glyph`; **zero new string keys needed**.
5. **Preserved v0.1.6 Geometry & Verified Full-Row Counts**:
   - Keeps `system_app_widget_background_radius` (`24dp` fallback), `hInsetDp`/`baseVerticalInsetDp`, `4dp` ticker↔sparkline gap, `28×16dp` sparkline, `6dp` sparkline↔price gap, `48dp` price column, bottom caption bars, scroll pill, and `computeRowLayout()` (`32–40dp` whole-row band; left content `26.5–28.5dp` fits inside `32.0dp` floor).
   - **Pixel Ref (`168×162` / `336×162`, `R=24`)**: `4` whole × `32.5dp` (Extended) · `4` whole × `36.5dp` (Regular).
   - **One UI Ref (`168×162` / `336×162`, `R=28`)**: `4` whole × `32.0dp` (Extended) · `4` whole × `36.0dp` (Regular).
   - **Fold Cover `5×6` (`132×140` / `268×140`, `R=28`)**: `3` whole × `35.5dp` (Extended) · `3` whole × `40.0dp` (Regular).
   - **Fold Cover `4×5` (`152×180` / `312×180`, `R=28`)**: `4` whole × `36.5dp` (Extended) · `5` whole × `32.0dp` (Regular).
   - **Fold Inner Portrait (`168×200` / `344×200`, `R=28`)**: `5` whole × `33.0dp` (Extended) · `5` whole × `36.0dp` (Regular).
   - **Fold Inner Landscape (`196×156` / `396×156`, `R=28`)**: `3` whole × `40.0dp` (Extended) · `4` whole × `34.5dp` (Regular).

## Files Updated / Created (`docs/design/**`)
- Updated: `docs/design/widgets.md`, `docs/design/README.md`
- Created: `docs/design/round6-v017.md`
- Created HTML + `@2x` PNG mockups (`53–144 KB`, all `< 300 KB`):
  - `widget-2x2-session-overnight-{dark,light}.{html,png}`
  - `widget-2x4-session-overnight-{dark,light}.{html,png}`
  - `widget-2x2-session-regular-dark.{html,png}`
  - `widget-2x4-session-regular-dark.{html,png}`
  - `widget-2x2-session-pre-dark.{html,png}`
  - `widget-2x4-session-post-dark.{html,png}`
  - `widget-2x2-session-corners-dark.{html,png}`

## Settings Dropdown Add-On (v0.1.7)
- **Unified Pick-One Dropdowns**: Audited all `Settings` fields (`Models.kt`/`Overlays.kt`) — the 3 pick-one settings (`Widget refresh interval`, `Theme`, `Language`) now reuse one shared `SettingsDropdownRow` control (exact v0.1.6 widget-refresh pattern: `minHeight = 56dp`, `16sp` left label, `15sp` right value + `12×14dp` up/down chevron, `color.text.secondary` closed → `color.accent.interactive` open); `Invert Gain / Loss Colors` remains a toggle card.
- **Grouped Inset Layout & Menus**: Kept `WIDGET REFRESH` (1-row + footer) and `COLORS` (toggle), and grouped `Theme` + `Language` into a 2-row `DISPLAY & LANGUAGE` (`显示与语言`) inset card (`~555dp` total height, zero scroll); `DropdownMenu` right-aligned `4dp` below row (`220dp` for Theme/Language, `248dp` for Widget refresh, `14dp` radius, `46dp` items, `10%` accent tint + checkmark), applying immediately and dismissing.
- **Strings & Docs Updated**: Added 3 bilingual keys (`settings_section_display`, `settings_theme_row`, `settings_language_row`) preserving `English`/`简体中文` autonyms; appended §7 to `docs/design/round6-v017.md` and updated `language.md`, `design-spec.md`, `tokens.json`, and `README.md`.
- **Mockups Created (`@2x` PNGs, `96–101 KB`)**: `settings-dropdowns-{dark,light}.{html,png}` and `settings-theme-menu-{dark,light}.{html,png}`.
