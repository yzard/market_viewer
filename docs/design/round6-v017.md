# Round 6 Design Specification & Conformance Checklist — `market_viewer` v0.1.7

Focused widget refinement for **`info.zhuoyin.marketviewer` v0.1.7** (superseding v0.1.6 Option A on **`2×2`** and **`2×4`** widgets only). Authoritative layout geometry and formulas live in [widgets.md](widgets.md) §3.5.

---

## 1. Scope & Explicit Non-Changes

- **In Scope**: **`2×2` (Small)** and **`2×4` (Medium)** home-screen widgets ONLY.
- **`4×4` (Large) Widget — UNCHANGED**: Retains exact v0.1.6 behavior (gray Company Name during Regular / closed / no-print rows; per-row `☾ Overnight 138.07 -0.53%` extended line with `p.text` price during active extended sessions; `37–39dp` row height).
- **App Watchlist — UNCHANGED**: Full-screen phone (`393dp`) and Two-Pane sidebar (`324–360dp`) rows have `68–74dp` height and ample width for both Company Name (`13sp`) and the dedicated extended-hours sub-row (`11sp`). No change is needed or desired.
- **v0.1.6 Geometry Preserved Verbatim**: Keep `system_app_widget_background_radius` corner resolution (`[16f, 32f]`, `24f` fallback), `hInsetDp` / `baseVerticalInsetDp` formulas (`13dp` H / `8dp` V at `R = 28dp`), `2×2` `4dp` ticker↔sparkline gap + `28×16dp` sparkline + `6dp` sparkline↔price gap + `48dp` price column, whole-row `32–40dp` `computeRowLayout()` formula (zero half-cut rows), right-edge scroll pill (`y >= max(topPad + 16dp, ceil(R))`), and all v0.1.6 fixed bottom caption bars (`☾ Overnight | Close · Fri Dec 4` on `2×2`; `☾ Mon Dec 7 day · Close · Fri Dec 4 | Sun 10:48 PM ↻` on `2×4`).

---

## 2. Session-Subtitle State Rules (`2×2` and `2×4`)

The gray company-name subtitle under each ticker (`"Vanguard S&P 500 ETF"`, `"NVIDIA Corporation"`) is **permanently removed** on `2×2` and `2×4`. That `R.id.company` slot is now dedicated strictly to live extended-hours prices:

| Market State / Quote Condition | `R.id.company` Visibility | Visual Behavior on `2×2` and `2×4` |
|---|---|---|
| **Active `OVERNIGHT`, `PRE_MARKET`, or `AFTER_HOURS`** (`quote.activePrint(schedule) != null`) | **`View.VISIBLE`** | Displays live extended session subtitle (`9.5sp` SemiBold `tnum`, single line; exact format in §3). Primary right-hand price, `%` capsule, and sparkline stay locked to official regular session. |
| **`REGULAR` (normal & early-close)** | **`View.GONE`** | Subtitle omitted — main right-hand price is already live regular last. Zero blank `9.5sp` gap; ticker vertically centers cleanly inside `@+id/columns` (`gravity="center_vertical"`). |
| **`PAUSED` (`8–9 PM ET`), `WEEKEND_CLOSED`, `HOLIDAY`** (`!session.active`) | **`View.GONE`** | **Omit subtitle** — do **not** carry forward a stale prior-session extended print during closed/paused periods. Keeps `2×2`/`2×4` honest alongside `"Paused"` / `"Closed"` / `"Holiday"` footer captions and 100% consistent with `quote.activePrint(schedule)` (which returns `null` when `!session.active`), `4×4`, and Stock List. |
| **Unavailable quote (`SPCX`) or no print yet in active extended session (`IBKR`)** | **`View.GONE`** | **Omit subtitle** (ticker vertically centers). Never render `"—"`, `"N/A"`, `"No trades"`, or company name under the ticker. |

> **Why Regular & Extended Row Heights Stay Identical to v0.1.6**: On both `2×2` and `2×4`, the right-hand `numbers` stack (`price` + `1.5dp` + `capsule`) is `29.5dp` (`2×2`) / `30.5dp` (`2×4`), which already sets the `32.0dp` floor (`minRowDp`). Left-column Extended content is `26.5dp` (`2×2`) / `28.5dp` (`2×4`) — fitting inside `32.0dp` with `3.5–5.5dp` spare (including CJK). In Regular hours (no `16.5dp` caption bar), `computeRowLayout()` naturally gives `36.0–36.5dp` rows at `162dp` with vertically centered bold tickers and **4 whole rows visible** in both modes.

---

## 3. Exact Subtitle Typography, Color Tokens & Format Strings

### 3.1 Typography & Overflow Contract (`R.id.company` on `2×2` and `2×4`)

- **Size**: **`9.5dp`** (`TypedValue.COMPLEX_UNIT_DIP`, matching `type.widgetExtendedSub` `9.5sp` without system font-scale blowup).
- **Weight**: **SemiBold (`600`)** (`sans-serif-medium` + `textFontWeight="600"` on API 28+, or `StyleSpan(Typeface.BOLD)` on `SpannableString` matching `4×4`'s `extendedWidgetLine`).
- **Line Height & Tracking**: `11.5dp` (`2×2`) / `12.0dp` (`2×4`), `letterSpacing = -0.1sp` (`-0.01em`), `includeFontPadding = false`, `layout_marginTop = 1dp`, **`fontFeatureSettings = "tnum"`** (add `tnum` to `R.id.company` in `widget_row.xml`).
- **Overflow / Max Width**: `maxLines = 1`, `ellipsize = end`, bounded automatically by `@+id/identity` (`layout_width="0dp"`, `layout_weight="1"` → `56dp` on `168dp` `2×2`, `54dp` on `132dp` `2×2`, `168dp` on `336dp` `2×4`, `118dp` on `268dp` `2×4`). Can never wrap or clip the sparkline or price column.
- **Inline Ticker Glyph (`R.id.session_glyph`)**: Remains **`View.GONE`** across all sizes (marker is inline at the start of the subtitle `SpannableString`).

### 3.2 Color Tokens (All `>= 4.5:1` WCAG AA on `#1C1C1E` Dark & `#FFFFFF` Light)

| Span Segment | Token | Dark (`#1C1C1E` bg) | Light (`#FFFFFF` bg) | Notes |
|---|---|---|---|---|
| **Session Marker / Label** (`☾`, `☾ Overnight`, `☀`, `☀ Pre`, `◐`, `◐ Post`, `☾ 夜盘`, `☀ 盘前`, `◐ 盘后`) | `color.session.<key>.glyph` / `chipText` (`Session.tint(p)`) | Overnight `#9E9BFF` (`7.1:1`) · Pre `#64D2FF` (`9.9:1`) · Post `#BF94FF` (`7.3:1`) | Overnight `#4338CA` (`7.0:1`) · Pre `#006B9A` (`5.9:1`) · Post `#6001D2` (`8.4:1`) | Non-polarity session colors per [sessions.md](sessions.md) |
| **Session Price** (`668.42`, `138.07`) | **`color.text.secondary`** | `#8E8E93` (`5.25:1`) | `#6C6C70` (`5.18:1`) | Clear hierarchy subordinate to `#FFFFFF`/`#000000` ticker and right-hand regular price; never green/red |
| **Session `%` Change** (`-0.14%`, `+0.43%`, when shown) | `color.market.<resolved>.text` (`p.market(pct, invert).stroke`) | Gain `#30D158` (`8.6:1`) · Loss `#FF453A` (`5.4:1`) · Flat `#AEAEB2` | Gain `#248A3D` (`4.5:1`) · Loss `#D70015` (`5.6:1`) · Flat `#6C6C70` | **Honors `invertGainLoss`** (colors swap; `+`/`-` signs never flip) |

### 3.3 Exact Format Strings (`en-US` & `zh-CN`) & Width Justification

Measured in headless Chrome (`Roboto` / system sans-serif, `9.5px` SemiBold `tnum`, `letter-spacing: -0.1px`):

| Widget & Width Tier | Left Col (`R=28dp`) | Overnight (`EN` / `zh-CN`) | Pre-Market (`EN` / `zh-CN`) | After Hours (`EN` / `zh-CN`) | Measured Width (`3-dig` / `4-dig`) |
|---|---|---|---|---|---|
| **`2×2` Narrow `W1` (`< 155dp`)** *(Fold Cover `5×6` `132dp`)* | `54dp` | `☾ 668.42` / `☾ 668.42` | `☀ 139.40` / `☀ 139.40` | `◐ 138.45` / `◐ 138.45` | `36.9dp` / `42.2dp` (`+11.8–17.1dp` spare) |
| **`2×2` Std `W2-Std` (`155–187dp`)** *(Ref `168dp`, Inner Port `168dp`)* | `56dp` *(min `43dp` @ `155dp`)* | `☾ 668.42` / `☾ 668.42` | `☀ 139.40` / `☀ 139.40` | `◐ 138.45` / `◐ 138.45` | `36.9dp` / `42.2dp` (`+13.8–19.1dp` spare) |
| **`2×2` Wide `W2-Wide` (`188–239dp`)** *(Fold Inner Land `196dp`)* | `84dp` *(min `76dp` @ `188dp`)* | `☾ 668.42 -0.14%` / *(same)* | `☀ 139.40 +0.43%` / *(same)* | `◐ 138.45 -0.26%` / *(same)* | `67.5dp` / `72.8dp` (`+11.2–16.5dp` spare) |
| **`2×4` Tight `W3-Min` (`240–259dp`)** *(Min resized `240dp`)* | `90–109dp` | `☾ 668.42 -0.14%` / *(same)* | `☀ 139.40 +0.43%` / *(same)* | `◐ 138.45 -0.26%` / *(same)* | `67.5dp` / `72.8dp` (`+17.2–22.5dp` spare) |
| **`2×4` Med `W3` (`260–289dp`)** *(Fold Cover `5×6` `268dp`)* | `118dp` | `☾ Night 668.42 -0.14%` / `☾ 夜盘 668.42 -0.14%` | `☀ Pre 139.40 +0.43%` / `☀ 盘前 139.40 +0.43%` | `◐ Post 138.45 -0.26%` / `◐ 盘后 138.45 -0.26%` | `84.6–92.3dp` (`+25.7dp` spare) |
| **`2×4` Full `W4` (`>= 290dp`)** *(Ref `336dp`, Cover `4×5` `312dp`)* | `168dp` *(`144dp` @ `312dp`)* | `☾ Overnight 668.42 -0.14%` / `☾ 夜盘 668.42 -0.14%` | `☀ Pre 139.40 +0.43%` / `☀ 盘前 139.40 +0.43%` | `◐ Post 138.45 -0.26%` / `◐ 盘后 138.45 -0.26%` | `84.6–110.1dp` (`+34–58dp` spare) |

- **Why `2×2` (`width < 188dp`) Omits `%`**: At `9.5sp` `tnum`, `☾ 668.42 -0.14%` measures **`67.5dp`**, and bare `668.42 -0.14%` still measures **`59.7dp`** (`61.8dp` for `+1.24%`, `65.0dp` for `1042.50 -1.24%`) — exceeding both `56dp` (`168dp` Ref) and `54dp` (`132dp` Fold Cover `5×6`). Even shrinking to an unreadable `8.5sp` still overflows `54dp` (`55.2–58.0dp`). Using **`<glyph> <price>`** (`36.9–42.2dp`) keeps the full 3- and 4-digit price 100% unclipped down to `155dp` (`43dp` col), gives instant session identity via the colored glyph (`☾`/`☀`/`◐`), and lets the user compare extended vs. regular price side-by-side at a glance. When a `2×2` widens to `>= 188dp` (Fold Inner Landscape `196dp`, `84dp` col), `%` automatically appends cleanly.
- **Why `2×4` Uses Price + `%` (No Dollar Amount)**: `☾ Overnight 668.42 -0.14%` (`110.1dp`) matches `4×4`'s exact vocabulary, aligns with the right-hand `%` capsule, leaves `34–58dp` breathing room on `W4` (`312–336dp`), and adapts gracefully to `☾ Night` (`92.3dp`) on Fold Cover `5×6` (`268dp`, `118dp` col) and `☾ 668.42 -0.14%` (`67.5dp`) at `240dp` min resize.
- **Bilingual Strings**: Reuses existing [language.md](language.md) §4.7 keys (`session_overnight`, `session_overnight_short`, `session_pre_short`, `session_post_short`) and `Session.glyph` (`☾`, `☀`, `◐`). **Zero new string keys needed.**

---

## 4. Verified Visible Full-Row Counts (`2×2` & `2×4` — Zero Half-Cut Rows)

Unchanged from v0.1.6 §3.5.4 `computeRowLayout()` (`minRowDp = 32.0f`, `maxWholeRowDp = 40.0f`, `dividerDp = 0.5f`, `footerDp = 16.5f` extended / `0f` regular):

| Device & Launcher Grid | Bounds (`2×2` / `2×4`, `dp`) | Corner `R` | **Extended (`Overnight`/`Pre`/`Post`)** | **Regular (No Caption Bar)** |
|---|---|---|---|---|
| **Pixel Phone Ref** | `168×162` / `336×162` | `24dp` | **`4` whole** × `32.5dp` (`v = 7/7dp`, 0 peek) | **`4` whole** × `36.5dp` (`v = 7/8dp`, 0 peek) |
| **One UI Standard Ref** | `168×162` / `336×162` | `28dp` | **`4` whole** × `32.0dp` (`v = 8/8dp`, 0 peek) | **`4` whole** × `36.0dp` (`v = 8/9dp`, 0 peek) |
| **Z Fold Cover `5×6` (Tightest)** | `132×140` / `268×140` | `28dp` | **`3` whole** × `35.5dp` (`v = 8/8dp`, 0 peek) | **`3` whole** × `40.0dp` (`v = 9/10dp`, 0 peek) |
| **Z Fold Cover `4×5` (Default)** | `152×180` / `312×180` | `28dp` | **`4` whole** × `36.5dp` (`v = 8/8dp`, 0 peek) | **`5` whole** × `32.0dp` (`v = 9/9dp`, 0 peek) |
| **Z Fold Inner Portrait** | `168×200` / `344×200` | `28dp` | **`5` whole** × `33.0dp` (`v = 8/9dp`, 0 peek) | **`5` whole** × `36.0dp` (`v = 9/9dp`, 0 peek) |
| **Z Fold Inner Landscape** | `196×156` / `396×156` | `28dp` | **`3` whole** × `40.0dp` (`v = 9/10dp`, 0 peek) | **`4` whole** × `34.5dp` (`v = 8/9dp`, 0 peek) |

---

## 5. v0.1.7 Mockup Index (`@2x` PNGs under `mockups/png/`, `< 300 KB`)

| Deliverable | State & Theme | Canvas (`dp`) | HTML | PNG (`@2x`) |
|---|---|---|---|---|
| **`2×2` Overnight Dark** | `☾ <price>`, `IBKR` centered (no print) | `200 × 194` (`168×162` card) | [widget-2x2-session-overnight-dark.html](mockups/widget-2x2-session-overnight-dark.html) | [widget-2x2-session-overnight-dark.png](mockups/png/widget-2x2-session-overnight-dark.png) |
| **`2×2` Overnight Light** | `☾ <price>`, `IBKR` centered (no print) | `200 × 194` (`168×162` card) | [widget-2x2-session-overnight-light.html](mockups/widget-2x2-session-overnight-light.html) | [widget-2x2-session-overnight-light.png](mockups/png/widget-2x2-session-overnight-light.png) |
| **`2×4` Overnight Dark** | `☾ Overnight <price> <pct>`, `IBKR` centered | `368 × 194` (`336×162` card) | [widget-2x4-session-overnight-dark.html](mockups/widget-2x4-session-overnight-dark.html) | [widget-2x4-session-overnight-dark.png](mockups/png/widget-2x4-session-overnight-dark.png) |
| **`2×4` Overnight Light** | `☾ Overnight <price> <pct>`, `IBKR` centered | `368 × 194` (`336×162` card) | [widget-2x4-session-overnight-light.html](mockups/widget-2x4-session-overnight-light.html) | [widget-2x4-session-overnight-light.png](mockups/png/widget-2x4-session-overnight-light.png) |
| **`2×2` Regular Dark** | Subtitle `View.GONE`, centered tickers (`36dp`) | `200 × 194` (`168×162` card) | [widget-2x2-session-regular-dark.html](mockups/widget-2x2-session-regular-dark.html) | [widget-2x2-session-regular-dark.png](mockups/png/widget-2x2-session-regular-dark.png) |
| **`2×4` Regular Dark** | Subtitle `View.GONE`, centered tickers (`36dp`) | `368 × 194` (`336×162` card) | [widget-2x4-session-regular-dark.html](mockups/widget-2x4-session-regular-dark.html) | [widget-2x4-session-regular-dark.png](mockups/png/widget-2x4-session-regular-dark.png) |
| **`2×2` Pre-Market Dark** | `☀ <price>` cyan marker, `☀ Pre-Market` footer | `200 × 194` (`168×162` card) | [widget-2x2-session-pre-dark.html](mockups/widget-2x2-session-pre-dark.html) | [widget-2x2-session-pre-dark.png](mockups/png/widget-2x2-session-pre-dark.png) |
| **`2×4` After Hours Dark** | `◐ Post <price> <pct>` violet, green + red `%` | `368 × 194` (`336×162` card) | [widget-2x4-session-post-dark.html](mockups/widget-2x4-session-post-dark.html) | [widget-2x4-session-post-dark.png](mockups/png/widget-2x4-session-post-dark.png) |
| **`2×2` Corners Dark** | `28dp` One UI corner proof + `SPCX` centered | `280 × 252` (`168×162` card) | [widget-2x2-session-corners-dark.html](mockups/widget-2x2-session-corners-dark.html) | [widget-2x2-session-corners-dark.png](mockups/png/widget-2x2-session-corners-dark.png) |

---

## 6. Codex Implementation Conformance Checklist (v0.1.7)

- [ ] **`2×2` & `2×4` (`!cell.header`) never show `ticker.name`**: Bind `R.id.company` ONLY when `quote.activePrint(schedule) != null`; otherwise set `R.id.company` to **`View.GONE`** so `R.id.symbol` vertically centers cleanly inside `@+id/columns`.
- [ ] **`widget_row.xml`**: Add `android:fontFeatureSettings="tnum"` to `R.id.company`; preserve `maxLines="1"`, `ellipsize="end"`, `includeFontPadding="false"`, `layout_marginTop="1dp"`.
- [ ] **Exact compact subtitle builder**:
  - `2×2` (`width < 188dp`): `"${print.session.glyph} ${formatPrice(print.price)}"` (same EN & `zh-CN`).
  - `2×2` (`width >= 188dp`) and `2×4` (`width < 260dp`): `"${print.session.glyph} ${formatPrice(print.price)} ${formatChange(percent, true)}"`.
  - `2×4` (`width >= 260dp`): `"$tag ${formatPrice(print.price)} ${formatChange(percent, true)}"` where `tag` is `"${glyph} ${title(context)}"` in `zh-CN`, else `session.widgetLabel(cell.tier < 3)` (`☾ Overnight` on `W4 >= 290dp`, `☾ Night` on `W3 260–289dp`, `☀ Pre`, `◐ Post`).
  - Colors on `2×2` / `2×4`: marker/tag = `print.session.tint(p)`, **price = `p.secondary`** (`color.text.secondary`), `%` change = `p.market(percent, state.settings.invert).stroke` (honors `invertGainLoss`). Size = `9.5dp` (`COMPLEX_UNIT_DIP`), weight `600` (SemiBold / `StyleSpan(Typeface.BOLD)`).
- [ ] **Closed / Paused / Holiday / Weekend / Unavailable / No-Print**: `activePrint(schedule)` is `null` → `R.id.company` is `View.GONE` (never shows stale print, `"—"`, `"N/A"`, or company name).
- [ ] **`4×4` (`cell.header`) & App Watchlist**: Untouched from v0.1.6 (`4×4` keeps `ticker.name` + `extendedWidgetLine` with `p.text` price; app watchlist unchanged).
- [ ] **Geometry & Footers**: All v0.1.6 §3.5 whole-row math (`32–40dp`), corner-safe insets (`R = 28dp` / `24dp` fallback), `2×2` `4dp`/`28×16dp`/`6dp`/`48dp` widths, scroll pill, and bilingual bottom caption bars remain unchanged.


---

## 7. Add-On: Settings Unified Dropdown Rows (`Theme`, `Language` & `Widget Refresh`)

Focused Settings refinement for the same **v0.1.7** pass. Collapses every pick-one setting into a single iOS-style dropdown row reusing the **exact same control** introduced for `Widget refresh interval` in v0.1.6 ([refresh-v016.md](refresh-v016.md) §1), eliminating the multi-row radio cards for `Theme` and `Language` while preserving iOS-style grouped inset lists and leaving toggles as toggles.

### 7.1 Complete Settings Audit (Pick-One vs. Toggle)

Audited across `Models.kt` (`Settings`), `MarketStore.kt`, and `Overlays.kt` (`SettingsScreen`):

| Setting | Field (`Settings`) | Kind | v0.1.6 Control | v0.1.7 Control | Options & Default |
|---|---|---|---|---|---|
| **Widget refresh interval** | `interval: Interval` | **Pick-one** | Single-row dropdown (`248dp` menu) | **Same single-row dropdown** *(shared component)* | `1 minute`, `5 minutes`, **`15 minutes` (default)**, `30 minutes`, `1 hour`, `Manual only` |
| **Invert Gain / Loss Colors** | `invert: Boolean` | **Toggle** | Toggle card (`Switch` + live pills) | **Unchanged toggle card** | `false` (default, green up / red down) · `true` (red up / green down) |
| **Theme** | `theme: Theme` | **Pick-one** | 3-row radio card | **Single-row dropdown** *(shared component, `220dp` menu)* | `Light`, `Dark`, **`Follow System` (default)** |
| **Language** | `language: Language` | **Pick-one** | 3-row radio card | **Single-row dropdown** *(shared component, `220dp` menu)* | **`Follow System` (default)**, `English`, `简体中文` |

- **No other pick-one settings exist** in `market_viewer`. Every pick-one setting in the app (`Widget refresh interval`, `Theme`, `Language`) now uses the same dropdown row pattern; the sole boolean toggle (`Invert Gain / Loss Colors`) stays a toggle row with its live `+2.76%` / `-1.49%` preview pills.

### 7.2 Component Reuse Confirmation (`SettingsDropdownRow<T>`)

- **Same Control as Widget Refresh**: Extract the inline `Widget refresh interval` trigger + `DropdownMenu` in `Overlays.kt` into **one reusable composable** (`SettingsDropdownRow<T>`) and reuse it across **Widget refresh interval**, **Theme**, and **Language**.
- Retire the multi-row `Option()` radio helper in `SettingsScreen` (no remaining radio-group rows in Settings).
- **Card Grouping (iOS-Style Grouped Inset Lists)**:
  - Keep `color.bg.groupedCanvas` (`#000000` Dark / `#F2F2F7` Light) with `16dp` horizontal outer padding and `14dp`-radius `color.bg.surface` (`#1C1C1E` Dark / `#FFFFFF` Light) inset cards (`0.5dp` subtle card border `#0FFFFFFF` Dark / `#0A000000` Light applied consistently to all three cards).
  - Keep top-to-bottom section order while grouping `Theme` and `Language` into a single 2-row inset card under **`DISPLAY & LANGUAGE`** (`显示与语言`) — avoiding redundant `THEME`→`Theme` and `LANGUAGE`→`Language` single-row headers and showcasing true iOS grouped inset dividers (`0.5dp` `color.divider.hairline`, `16dp` start inset):
    1. **`WIDGET REFRESH` / `小组件刷新`** (`paddingTop = 4dp`): 1-row card (`Widget refresh interval`) + 3–4 line section footer explaining in-app live updates vs. widget-only scheduling.
    2. **`COLORS` / `颜色`** (`paddingTop = 20dp`): 1-row toggle card (`Invert Gain / Loss Colors`, subtitle, live `+2.76%` / `-1.49%` pills, trailing `Switch`).
    3. **`DISPLAY & LANGUAGE` / `显示与语言`** (`paddingTop = 20dp`): 2-row grouped inset card (`Theme` + `0.5dp` inset hairline divider + `Language`).
    4. **Global footer** (`paddingTop = 16dp`, centered): `"All settings apply immediately to both the app and your home-screen widgets."`
  - **Viewport Fit**: Total Settings height shrinks from `~792dp` (v0.1.6) to **`~555dp`** — fitting with zero scroll on `393 × 852 dp` phones, `345 × 844 dp` Fold Cover, `1.3×` font scale, and Two-Pane's centered `540dp` modal, while placing `Theme` (`y ≈ 428–484dp`) and `Language` (`y ≈ 484–540dp`) comfortably in the middle viewport so both menus open cleanly downward with `190–250dp` clearance above the gesture bar.

### 7.3 Exact `dp`, Typography, Color & Menu Geometry

| Property | Closed Trigger Row | Open Trigger Row | `DropdownMenu` Popover |
|---|---|---|---|
| **Row / Item Height** | `minHeight = 56dp` (grows at `1.3×` font scale; `>= 48dp` target) | Same (`subtle 3–4%` press highlight) | Item `minHeight = 46dp`, `paddingHorizontal = 14dp`, `paddingVertical = 8dp` |
| **Horizontal Padding & Gap** | `paddingHorizontal = 16dp`, `12dp` min gap between left label & right value | Same | Anchored `BottomEnd` beneath row (`right = 16dp`, `offset = DpOffset(0.dp, 4.dp)`) |
| **Menu Width** | — | — | **`220 dp`** (`minWidth = 200dp`, `sizingDp.settingsDropdownMenuWidth`) for single-line pickers (**Theme**, **Language**); **`248 dp`** (`minWidth = 228dp`, `sizingDp.widgetRefreshMenuWidth`) for **Widget refresh interval** (2-line hints) |
| **Surface & Border** | Inside `14dp`-radius `color.bg.surface` card (`0.5dp` border) | Same | `radius = 14dp`, container `color.edit.menuBg` (`#1C1C1E` D / `#FFFFFF` L), `0.5dp` `color.edit.menuBorder` (`#1FFFFFFF` D / `#17000000` L), `elevation = 12dp` |
| **Left Label** | `16sp` Regular (`400`), LH `21sp`, `color.text.primary` (`weight(1f)`) | Same | Item label: `15sp` Regular (`400`), LH `19sp`, `color.text.primary` (`SemiBold` `600` + `color.accent.interactive` when selected); optional hint `11.5–12sp` `color.text.secondary` (`marginTop = 1dp`, Widget refresh only) |
| **Right Value + Chevron** | Current value `15sp` Regular, LH `20sp`, `maxLines = 1`, **`color.text.secondary`** (`#8E8E93` D / `#6C6C70` L) + `6dp` gap + `12 × 14 dp` up/down double chevron (`1.6dp` round-cap stroke, `color.text.secondary`) | Value (`Medium` `500`) & chevron shift to **`color.accent.interactive`** (`#0A84FF` D / `#007AFF` L) | Selected item: `color.accent.interactive` at `10%` alpha fill (`#1A0A84FF` D / `#14007AFF` L) + trailing `18dp` `Icons.Default.Check` (`color.accent.interactive`) |
| **Dividers** | `0.5dp` `color.divider.hairline`, `16dp` start inset (between `Theme` & `Language`) | Same | `0.5dp` `color.divider.hairline`, `14dp` start inset between menu items |
| **TalkBack Semantics** | `role = Role.DropdownList`, `stateDescription = selectedLabel` | Same | `this.selected = isSelected` on each `DropdownMenuItem` |

- **Immediate Apply & Dismiss**: Tapping a menu item sets `expanded = false` immediately and invokes `save { ... }` immediately (DataStore persist + in-place Compose recomposition + `StockWidget.updateAll()` broadcast — zero activity recreation, zero lost Detail/scroll state). Tapping outside the menu or pressing system Back dismisses without changing the value.

### 7.4 Exact Bilingual Strings (`en` & `zh-CN`)

| Key | Status | `en` | `zh-CN` | Usage |
|---|---|---|---|---|
| `settings_section_widget_refresh` | Existing | `WIDGET REFRESH` | `小组件刷新` | Section 1 header |
| `settings_widget_refresh_row` | Existing | `Widget refresh interval` | `小组件刷新频率` | Dropdown trigger label |
| `settings_section_colors` | Existing | `COLORS` | `颜色` | Section 2 header |
| `settings_invert_title` | Existing | `Invert Gain / Loss Colors` | `涨跌颜色反转` | Toggle row label |
| `settings_invert_subtitle` | Existing | `Show gains in red and losses in green` | `红涨绿跌显示` | Toggle row subtitle |
| `settings_section_display` | **New** | `DISPLAY & LANGUAGE` | `显示与语言` | Section 3 header (replaces separate `THEME` / `LANGUAGE` headers) |
| `settings_theme_row` | **New** | `Theme` | `外观主题` | Theme dropdown trigger label |
| `settings_language_row` | **New** | `Language` | `语言` | Language dropdown trigger label |
| `theme_light` / `theme_dark` / `theme_system` | Existing | `Light` / `Dark` / `Follow System` | `浅色` / `深色` / `跟随系统` | Theme closed value & menu items |
| `lang_system` / `lang_en` / `lang_zh` | Existing | `Follow System` / `English` / `简体中文` | `跟随系统` / `English` / `简体中文` | Language closed value & menu items *(autonyms `English` and `简体中文` always preserved)* |
| `interval_1m` … `interval_manual` | Existing | `1 minute` … `Manual only` | `1 分钟` … `仅手动刷新` | Widget refresh closed value & menu items (plus existing hints) |
| `settings_widget_refresh_footer` / `settings_global_footer` | Existing | *(unchanged)* | *(unchanged)* | Section 1 footer & global centered footer |

### 7.5 Settings Dropdown Mockup Index (`@2x` PNGs under `mockups/png/`, `< 300 KB`)

| Deliverable | State & Theme | Canvas (`dp`) | HTML | PNG (`@2x`) |
|---|---|---|---|---|
| **Settings Dropdowns (Closed) — Dark** | `Widget refresh` (`15 minutes`), `Colors` toggle, `Theme` (`Dark`), `Language` (`Follow System`) | `393 × 852` | [settings-dropdowns-dark.html](mockups/settings-dropdowns-dark.html) | [settings-dropdowns-dark.png](mockups/png/settings-dropdowns-dark.png) |
| **Settings Dropdowns (Closed) — Light** | `Widget refresh` (`15 minutes`), `Colors` toggle, `Theme` (`Light`), `Language` (`Follow System`) | `393 × 852` | [settings-dropdowns-light.html](mockups/settings-dropdowns-light.html) | [settings-dropdowns-light.png](mockups/png/settings-dropdowns-light.png) |
| **Settings Theme Menu Open — Dark** | `Theme` menu open (`220dp`, `Dark` selected w/ blue tint & checkmark) | `393 × 852` | [settings-theme-menu-dark.html](mockups/settings-theme-menu-dark.html) | [settings-theme-menu-dark.png](mockups/png/settings-theme-menu-dark.png) |
| **Settings Theme Menu Open — Light** | `Theme` menu open (`220dp`, `Light` selected w/ blue tint & checkmark) | `393 × 852` | [settings-theme-menu-light.html](mockups/settings-theme-menu-light.html) | [settings-theme-menu-light.png](mockups/png/settings-theme-menu-light.png) |

### 7.6 Settings Dropdown Implementation Conformance Checklist (v0.1.7 Add-On)

- [ ] **Shared Component Reuse (`Overlays.kt`)**: Extract a single `SettingsDropdownRow<T>` composable from the v0.1.6 `Widget refresh interval` dropdown and use it for **Widget refresh interval**, **Theme**, and **Language**; retire the `Option()` radio-group rows in `SettingsScreen`.
- [ ] **Grouped Inset Cards**: Keep `WIDGET REFRESH` (1-row card + footer), `COLORS` (unchanged `Invert Gain / Loss Colors` toggle card with live pills & `Switch`), and **`DISPLAY & LANGUAGE`** (2-row grouped inset card: `Theme` + `0.5dp` `16dp`-inset hairline divider + `Language`), all with consistent `14dp` radius and `0.5dp` card border.
- [ ] **Closed & Open Visuals**: Closed rows show left label (`16sp` Regular `p.text`) + right selected value (`15sp` Regular `p.secondary`) + `6dp` gap + `12×14dp` up/down chevron (`p.secondary`); while open, right value & chevron tint `p.accent`.
- [ ] **Menu Geometry & Immediate Apply**: `DropdownMenu` right-aligned `4dp` below row (`220dp` width for Theme/Language, `248dp` for Widget refresh), `14dp` radius, `46dp` min item height, selected `10%` accent tint + trailing `18dp` checkmark, `0.5dp` `14dp`-inset dividers; selecting an option applies immediately (app + widgets) and dismisses.
- [ ] **Bilingual Strings & A11y**: Add `settings_section_display`, `settings_theme_row`, and `settings_language_row` to `values/strings.xml` and `values-zh-rCN/strings.xml`; preserve autonyms `English` and `简体中文`; expose `Role.DropdownList` + `stateDescription = selectedLabel` on each trigger row.
