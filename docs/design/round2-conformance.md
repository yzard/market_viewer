# Round 2 Design Conformance Checklist — `market_viewer`

Audit of current Android emulator captures (`docs/screenshots/`, Pixel 6 `1080×2400 px` @ `2.625` density = `411×914 dp`) and current layout/UI implementation against canonical specs (`design-spec.md`, `tokens.md`, `tokens.json`, `widgets.md`, `mockups/*.html`, `mockups/png/*.png`).

> **Scope**: Conformance targets only. All colors, dimensions (`dp`), type sizes (`sp`, or `dp`-locked inside widgets), and quoted strings are authoritative from the design tokens and specs.

---

## 1. Home-Screen Widgets (`2×2`, `2×4`, `4×4`)

### 1.1 Measured Pixel 6 Bounds vs. Visible Row Count (Critical)

Pixel Launcher (`1080×2400 @ 2.625`) allocates taller cells than the reference canvas (`168×162`, `336×162`, `336×346 dp`). Current `Cell.visibleRows` divides available height by fixed `46–50dp` rows, producing **4, 4, and 8** visible rows instead of **3, 3, and 6**.

| Widget | Measured Pixel 6 Card (`dp`) | Current Visible Rows | Required Visible Rows | Reference Row Height (`dp`) | Dynamic Row Height Formula (`dp`) | Resulting Pixel 6 Row Height (`dp`) |
|---|---|---|---|---|---|---|
| **2×2 (Small)** | `171.4 × 223.2` | **4** (`VOO..NVDA`) | **3** | `46` (`40` on Fold `H1 < 152dp`) | `floor((H - padTop - padBottom) / 3)` | `68` (`3×68 = 204dp` in `205dp` list) |
| **2×4 (Medium)** | `359.6 × 223.2` | **4** (`VOO..NVDA`) | **3** | `48` (`42` on Fold `H1 < 152dp`) | `floor((H - padTop - padBottom) / 3)` | `68` (`3×68 = 204dp` in `205dp` list) |
| **4×4 (Large)** | `359.6 × 463.2` | **8** (`VOO..GOOG`) | **6** (`5` on Fold `5×6` `<310dp`) | `49` (`48` on Fold `5×6` `292dp`) | `floor((H - padTop - padBottom - 32.5) / 6)` | `68` (`6×68 = 408dp` in `412dp` list) |

- [ ] **Bind `targetRows` by widget provider / height tier** (`SmallWidget` = `3`, `MediumWidget` = `3`, `LargeWidget` = `6`; switch `LargeWidget` to `5` only when `height < 310dp`, and switch a vertically resized `SmallWidget` to `6` only when `height >= 280dp`). Never let taller launcher cells add a 4th/7th/8th row.
- [ ] **Hide trailing row divider** (`R.id.rule`) on the final item (`position == tickers.lastIndex` when no footer is present) so no orphan hairline sits at the bottom of the card.

### 1.2 Widget Dimensions, Typography, Capsules & Sparklines

All widget text uses `COMPLEX_UNIT_DIP` (`dp`-locked) to prevent launcher font-scale clipping. Colors inherit `color.widget.bg` (`#1C1C1E` dark / `#FFFFFF` light), `color.divider.hairline` (`#262628` / `#E5E5EA`), `color.text.primary` (`#FFFFFF` / `#000000`), `color.text.secondary` (`#8E8E93` / `#6C6C70`).

| Property | `2×2` Narrow (`W1 < 155dp`) | `2×2` Standard (`W2 155–239dp`) | `2×4` (`W3 240–289` / `W4 ≥ 290dp`) | `4×4` (`W3 240–289` / `W4 ≥ 290dp`) | Current Delta to Fix |
|---|---|---|---|---|---|
| **Corner radius & border** | `22dp`; `0.5dp` border `#14FFFFFF` (D) / `#0F000000` (L) | `22dp`; same border | `22dp`; same border | `22dp`; same border | Light border is `#14000000`; change to **`#0F000000`** (`color.widget.border`) |
| **Container padding (`H` / `V`)** | `10dp` H / `8dp` V | `12dp` H / `9dp` V | `12dp` H / `8dp` V (`W3`) · `14dp` H / `9dp` V (`W4`) | `12dp` H (`W3`) · `14dp` H (`W4`) / `10dp` top, `8dp` bottom | `H1` uses `7dp` V (use `8dp`); `4×4` uses `9dp` top + excess bottom pad (use `10dp` top / `8dp` bottom) |
| **Header block** | Omitted | Omitted | Omitted | `28dp` header (`2dp` bottom pad) + `0.5dp` divider (`#262628`/`#E5E5EA`) + `4dp` margin = **`32.5dp`** | Current `32dp` header has **no bottom hairline divider**; add `0.5dp` divider + `3–4dp` gap |
| **Header typography & refresh** | — | — | — | `"Stocks"` `15dp` **Bold (700)** `-0.25dp` tracking; date `"Dec 6"` `15dp` **SemiBold (600)** `6dp` gap; time `"6:44 PM"` `11dp` **Medium (500)** `tnum` `5dp` gap; `14–16dp` vector refresh icon (`2.2dp` stroke) in `32×28dp` box | Date is `14dp` Regular `5dp` gap (fix to **`15dp` SemiBold, `6dp` gap**); time is Regular (fix to **Medium `tnum`**); replace dropped Unicode `"↻"` with centered vector icon |
| **Scrollable footer row** | `28dp` height, `"6:44 PM ↻"` (`11dp` Medium `tnum`) | `28dp` height, `"6:44 PM ↻"` (`11dp` Medium `tnum`) | `30dp` height, `"Updated 6:44 PM · Tap to refresh ↻"` (`11dp` Medium `tnum`) | Omitted (refresh is in header) | Current footer uses full `rowHeight` (`48–68dp`) and string `"7:21 PM · Refresh ↻"`; tighten height to **`28dp`/`30dp`** and exact copy |
| **Column gaps (`L↔Chart↔R`)** | `6dp` (`L↔R`) | `6dp` / `6dp` | `8dp` (`W3`) / `10dp` (`W4`) | `8dp` (`W3`) / `10dp` (`W4`) | Currently **`0dp`** between left column and sparkline, and `4dp`/`8dp` before numbers; add symmetric gaps |
| **Ticker type** | `13dp` **Bold (700)**, LH `16dp`, LS `-0.2dp` | `13dp` **Bold (700)**, LH `16dp`, LS `-0.2dp` | `14dp` **Bold (700)**, LH `17dp`, LS `-0.2dp` | `14dp` **Bold (700)**, LH `17dp`, LS `-0.2dp` | Match tracking (`-0.2dp`) |
| **Company name type** | `10dp` **Regular (400)**, LH `13dp`, `1dp` top margin, 1 line ellipsis | `10dp` **Regular (400)**, LH `13dp`, `1dp` top margin, 1 line ellipsis | `11dp` **Regular (400)**, LH `14dp`, `1dp` top margin, 1 line ellipsis | `11dp` **Regular (400)**, LH `14dp`, `1dp` top margin, 1 line ellipsis | Conforms in size; add `6dp` end spacing on `2×2` (see §1.4) |
| **Price type** | `12dp` **SemiBold (600)**, LH `15dp`, `tnum` | `12dp` **SemiBold (600)**, LH `15dp`, `tnum` | `13dp` **SemiBold (600)**, LH `16dp`, `tnum` | `13dp` **SemiBold (600)**, LH `16dp`, `tnum` | Currently `sans-serif-medium` (500); upgrade to **SemiBold (600)** on API 28+ (`textFontWeight="600"`) |
| **Capsule size, radius, alignment & type** | `50 × 17dp`, **`r = 4dp`**, `4dp` H-pad, **right-aligned**, `10.5dp` **SemiBold (600)** `tnum`, `2dp` top gap | `48 × 17dp`, **`r = 4dp`**, `4dp` H-pad, **right-aligned**, `10.5dp` **SemiBold (600)** `tnum`, `2dp` top gap | `60 × 19dp` (`W3`) / `64 × 19dp` (`W4`), **`r = 5dp`**, `5dp` H-pad, **right-aligned**, `11dp` **SemiBold (600)** `tnum`, `2dp` top gap | `60 × 19dp` (`W3`) / `64 × 19dp` (`W4`), **`r = 5dp`**, `5dp` H-pad, **right-aligned**, `11dp` **SemiBold (600)** `tnum`, `2dp` top gap | **Fix 3 deltas**: (a) change `gravity="center"` to **`end\|center_vertical`**; (b) add `4dp`/`5dp` H-padding; (c) add `4dp`-radius capsule drawables for `2×2` (all currently `5dp`) |
| **Sparkline size, stroke & baseline** | **Hidden** (`0 × 0`) | `34 × 20dp`, `1.2dp` stroke, `2dp` V-pad, **no baseline** | `52 × 24dp` (`W3`) / `64 × 26dp` (`W4`), `1.3dp` stroke, `3dp` V-pad, **`1.0dp` dotted baseline** (`1.5/2.5dp`) when prevClose in range | Same as `2×4` | `2×2` currently uses `1.3dp` stroke & `3dp` V-pad (tighten to `1.2dp` / `2dp`); light red gradient uses alpha `0.20` instead of `tokens.json` **`0.18`** (`#2EFF3B30`) |

### 1.3 Widget Scroll Indicator Spec & `RemoteViews` Fallback

| Item | Target Specification | Current State |
|---|---|---|
| **Visibility rule** | Shown only when `watchlist.size > visibleRows`; hidden otherwise | `android:scrollbars="none"` — completely absent |
| **Dimensions & radius** | `width = 2.5dp` (`3dp` integer), `height = 28dp` (`2×2` & `2×4`) / `48dp` (`4×4`), `radius = 1.5dp` | Missing |
| **Position** | `right = 4dp` from widget card edge; `top = 18dp` (`2×2`, `2×4`) / `top = 44dp` (`4×4`) | Missing |
| **Colors** | Dark: **`#38FFFFFF`** (`rgba(255,255,255,0.22)`); Light: **`#2E000000`** (`rgba(0,0,0,0.18)`) | Missing |
| **Primary implementation** | `ListView` with `android:scrollbars="vertical"`, `android:scrollbarStyle="outsideOverlay"`, `android:scrollbarSize="2.5dp"`, `android:fadeScrollbars="false"`, `android:scrollbarThumbVertical="@drawable/widget_scroll_thumb_dark"` / `_light` | Not implemented |
| **Fallback (if host strips `ListView` scrollbar styling)** | Keep `android:scrollbars="none"` on `ListView` inside a root `FrameLayout`, and overlay a non-interactive `ImageView` (`@+id/scroll_indicator`, `layout_gravity="top\|end"`, `width="3dp"`, `height="28dp"` or `"48dp"`, `marginEnd="4dp"`, `marginTop="18dp"` or `"44dp"`) using the exact `#38FFFFFF`/`#2E000000` rounded pill drawable, toggled `VISIBLE` whenever `tickers.size > visibleRows`. Guarantees identical scrollability cue on both Pixel Launcher and Samsung One UI. | — |

### 1.4 `2×2` Company-Name Treatment

- [ ] **Keep truncated single-line company name** (`10dp` Regular, `lineHeight = 13dp`, `marginTop = 1dp`, `maxLines = 1`, `ellipsize="end"`, `layout_width="0dp"` + `layout_weight="1"`, `color.text.secondary`). Do not hide it on `W2` (`155–239dp`).
- [ ] **Prevent sparkline collision**: Add `6dp` end padding/margin between the left column and `34×20dp` sparkline so ellipsized names (`"Vanguard S…"`) have clean breathing room.
- [ ] **Narrow `W1` (`<155dp`, Fold cover `5×6` at `132dp`)**: Hide the sparkline column so the left column expands to `~54dp` and the `10dp` company name remains readable rather than clipping to 2–3 characters.

---

## 2. Unavailable-Quote State (App Rows & Every Widget Size)

Triggered whenever `quote == null` (or `regularMarketPrice` / `percent` missing, e.g., `SPCX`). Never omit row, crash, or display `$0.00` / `NaN` / `-100.00%`.

| Surface | Sparkline Slot | Price Slot | Change / Capsule Slot | Tap Behavior & Delta |
|---|---|---|---|---|
| **App Stock List Row** (`76×34dp` / `60×34dp` `<360dp`) | Centered horizontal dashed line (`y = height/2`, `x = 2dp..w-2dp`), stroke **`1.0dp`**, dash **`3.0dp`** / gap **`3.0dp`**, `StrokeCap.Round`; Dark **`#636366`**, Light **`#AEAEB2`** | **`"—"`** (em dash `U+2014`), `16sp` SemiBold `tnum`, `color.text.secondary` (Dark **`#8E8E93`**, Light **`#6C6C70`**) | Neutral capsule `74×24dp` (`68×24dp` `<360dp`), `r = 6dp`, right-aligned `6dp` H-pad, **`"N/A"`** (`13sp` SemiBold); Dark fill **`#3A3A3C`** / text **`#AEAEB2`**; Light fill **`#E5E5EA`** / text **`#6C6C70`** | **FIX snackbar copy** (`StockList.kt:73`): currently `"$symbol: Quote currently unavailable"` → change to exact spec: **`"<SYMBOL>: Quote currently unavailable from Yahoo Finance"`** (e.g., `"SPCX: Quote currently unavailable from Yahoo Finance"`). Also inset dashed line `2dp` from edges (currently `1dp`). |
| **Widget `2×2` Narrow (`W1 < 155dp`)** | **Hidden** (sparkline slot hidden) | **`"—"`**, `12dp` SemiBold, `#8E8E93` (D) / `#6C6C70` (L) | **Em dash instead of capsule**: plain right-aligned **`"—"`** (`10.5dp` SemiBold, `#AEAEB2` D / `#6C6C70` L) with **NO capsule background** (`setBackgroundResource(0)`) | **FIX** (`StockWidget.kt:137-141`): currently still draws gray neutral capsule behind `"—"` on narrow `2×2`; clear background drawable when `tier == 0 && quote?.percent == null` |
| **Widget `2×2` Standard (`W2 155–239dp`)** | `34×20dp` centered dashed line (`1.0dp`, `3dp/3dp`, `#636366` D / `#AEAEB2` L) | **`"—"`**, `12dp` SemiBold, `#8E8E93` (D) / `#6C6C70` (L) | Neutral capsule `48×17dp`, `r = 4dp`, right-aligned `4dp` H-pad, **`"—"`** (`10.5dp` SemiBold); Dark `#3A3A3C` / `#AEAEB2`; Light `#E5E5EA` / `#6C6C70` | **FIX** alignment (`end\|center_vertical`) and `4dp` corner radius |
| **Widget `2×4` & `4×4` (`W3/W4`)** | `52×24dp` (`W3`) / `64×26dp` (`W4`) centered dashed line (`1.0dp`, `3dp/3dp`, `#636366` D / `#AEAEB2` L) | **`"—"`**, `13dp` SemiBold, `#8E8E93` (D) / `#6C6C70` (L) | Neutral capsule `60×19dp` (`W3`) / `64×19dp` (`W4`), `r = 5dp`, right-aligned `5dp` H-pad, **`"N/A"`** (`11dp` SemiBold); Dark `#3A3A3C` / `#AEAEB2`; Light `#E5E5EA` / `#6C6C70` | **FIX** alignment (`end\|center_vertical`) + `5dp` H-pad (currently centered) |

---

## 3. Search & Add Ticker Screen (`app-search-dark.png` vs. `search.html` & `design-spec.md` §3)

### 3.1 Mismatches & Exact Targets

| Element | Current Implementation (`Overlays.kt`) | Required Target (`search.html` & `design-spec.md` §3) |
|---|---|---|
| **Search bar padding & placeholder** | Header `top = 8dp, end = 6dp, bottom = 0dp`; placeholder `15sp`; `"Cancel"` is M3 default `14sp` `TextButton` | Header `paddingHorizontal = 16dp, paddingTop = 10dp, paddingBottom = 12dp, gap = 12dp`; box `height = 40dp, radius = 10dp, fill = #2C2C2E (D) / #E5E5EA (L)`; placeholder **`"Search symbols or companies"`** at **`16sp` Regular**; `"Cancel"` at **`16sp` Medium**, `#0A84FF` (D) / `#007AFF` (L), `48dp` min touch target |
| **Clear (`×`) button** | Bare gray `"×"` text (`18sp`, `#8E8E93`) | **`18×18dp` circle** (`r = 9dp`) inside accessible touch target, fill `color.text.tertiary` (**`#636366`** D / **`#8E8E93`** L), `×` `12sp` Bold in `color.bg.canvas` (**`#000000`** D / **`#FFFFFF`** L) |
| **Loading progress bar** | Unstyled `LinearProgressIndicator` (`2dp`) | `height = 2dp`, `color = #0A84FF (D) / #007AFF (L)`, `trackColor = Color.Transparent` |
| **`"Added"` pill (`NVDA`)** | `#2C2C2E` pill, no border, `#0A84FF` blue `"✓ Added"` (`13sp`), `6dp` uniform pad | `height = 26dp`, `paddingHorizontal = 10dp`, `r = 13dp`, fill `color.bg.surface` (**`#1C1C1E`** D / **`#FFFFFF`** L), **`0.5dp` border** (`#262628` D / `#E5E5EA` L), `13dp` check icon + `4dp` gap + `"Added"` (`12sp` SemiBold) in semantic green **`#30D158`** (D) / **`#248A3D`** (L) |
| **Result metadata tag (`NASDAQ · EQUITY`)** | `11sp` Regular, `6dp` start pad, center-aligned vertically | `11sp` **SemiBold (600)** (`500` in spec), `letterSpacing = +0.2sp`, `8dp` gap from symbol, baseline-aligned, `color.text.secondary` |
| **Suggested section header** | Always `"SUGGESTED TICKERS"` at `12sp` Medium, `8dp` start pad | `"SUGGESTED TICKERS"` (empty query) / `"SUGGESTED"` (below active results), `12sp` **SemiBold (600)**, `letterSpacing = +0.4sp`, `paddingStart = 16dp, top = 14dp, bottom = 6dp`, `color.text.secondary` |
| **Suggested section contents** | `exchange = ""` on all 6 entries (missing exchange/type tags!) | Include full exchange/type metadata on all 6 suggested tickers (excluding active-result duplicates): see §3.2 table below |
| **Manual-add hint card (Unlisted symbol)** | **MISSING** completely | Persistent card at bottom of Search list (`marginHorizontal = 16dp, marginTop = 18dp, padding = 12dp 14dp, r = 12dp`, fill `#1C1C1E` D / `#FFFFFF` L, `0.5dp` border `#262628` D / `#E5E5EA` L, `12.5sp` / `13sp`, LH `17sp`). Exact wording: **`"Unlisted symbol? Type any ticker (e.g. SPCX) to add it manually—symbols without Yahoo quotes display a clean placeholder state."`** (`Unlisted symbol?` & `SPCX` SemiBold `text.primary`; body Regular `text.secondary`) |
| **Zero-results custom fallback row** | Subtitle `"Add unlisted symbol · Quote may be unavailable"` | Exact title: **`Add "<SYMBOL>" anyway`** (e.g. `Add "SPCX" anyway`); exact subtitle: **`"No Yahoo Finance quote found — will display placeholder state"`**; trailing `30dp` `+` circle (`48dp` target) |
| **`Added X` snackbar with `View` action** | Uses system `Toast` with `"Added $sym to watchlist"` — **no `View` action**, wrong wording | Compose `SnackbarHost` inside `SearchScreen` (`paddingHorizontal = 16dp, bottom = 16dp + ime/navBars`, `minHeight = 44dp`, `r = 12dp`, `paddingHorizontal = 16dp`). Exact copy: **`"Added <SYMBOL> to your watchlist"`** + trailing action **`"View"`** (dismisses Search and scrolls Stock List to `<SYMBOL>`). **Colors**: Dark fill **`#2C2C2E`**, `0.5dp` border **`#1AFFFFFF`**, msg **`#FFFFFF`** (`14sp` Medium), action **`#0A84FF`** (`14sp` SemiBold); Light fill **`#FFFFFF`**, `0.5dp` border **`#E5E5EA`** + `6dp` elevation, msg **`#000000`**, action **`#007AFF`**. **Timing**: **`4000ms`** (`SnackbarDuration.Short`), immediately replacing any active snackbar on rapid adds. |

### 3.2 Canonical Suggested Section Rows

| Order | Symbol | Exchange / Type Tag | Company Name |
|---|---|---|---|
| 1 | `MSFT` | `NASDAQ · EQUITY` | `Microsoft Corporation` |
| 2 | `SPY` | `NYSE ARCA · ETF` | `SPDR S&P 500 ETF Trust` |
| 3 | `AVGO` | `NASDAQ · EQUITY` | `Broadcom Inc.` |
| 4 | `BRK-B` | `NYSE · EQUITY` | `Berkshire Hathaway Inc.` |
| 5 | `NFLX` | `NASDAQ · EQUITY` | `Netflix, Inc.` |
| 6 | `BTC-USD` | `CCC · CRYPTOCURRENCY` | `Bitcoin USD` |

*(Empty query shows all 6; active query shows non-duplicate suggestions starting with `MSFT`, `SPY`, `AVGO`.)*

---

## 4. News: Chrome Custom Tabs & Sheet Footer Hint

### 4.1 Chrome Custom Tab Colors per Theme (`BusinessNews.kt:82-86`)

Current code sets `toolbarColor` only and omits `secondaryToolbarColor`, `navigationBarColor`, `navigationBarDividerColor`, and explicit `setColorSchemeParams(...)` bindings.

| CustomTabs Parameter | Dark Theme (`COLOR_SCHEME_DARK`) | Light Theme (`COLOR_SCHEME_LIGHT`) | Token / Status |
|---|---|---|---|
| `setToolbarColor` | **`#1C1C1E`** | **`#FFFFFF`** | `color.bg.surface` (present — keep) |
| `setSecondaryToolbarColor` | **`#1C1C1E`** | **`#FFFFFF`** | `color.bg.surface` (**MISSING** — add) |
| `setNavigationBarColor` | **`#000000`** | **`#FFFFFF`** | `color.bg.canvas` (**MISSING** — add) |
| `setNavigationBarDividerColor` | **`#262628`** | **`#E5E5EA`** | `color.divider.hairline` (**MISSING** — add) |
| `setColorScheme` & `setColorSchemeParams` | Pass `COLOR_SCHEME_DARK` + dark params | Pass `COLOR_SCHEME_LIGHT` + light params | Bind both default & scheme-specific params so in-app theme overrides OS night mode |
| Behavior flags | `setShowTitle(true)`, `setUrlBarHidingEnabled(true)`, `setShareState(SHARE_STATE_ON)` | Same | Present — keep |
| No-browser fallback snackbar | Message **`"No browser app found"`**, action **`"Copy Link"`** | Same | **FIX** `"Copy link"` → **`"Copy Link"`** (`BusinessNews.kt:90`) |

### 4.2 News Sheet Sticky Footer Hint (`app-news-dark.png` vs. `news.html`)

- [ ] **Add sticky footer bar** below `LazyColumn` (`Modifier.weight(1f)` on list) inside expanded `NewsScreen`:
  - **Top divider**: `0.5dp`, `color.divider.hairline` (`#262628` D / `#E5E5EA` L).
  - **Padding**: `top = 8dp`, `horizontal = 16dp`, `bottom = 12dp + WindowInsets.navigationBars`.
  - **Layout**: Centered horizontal `Row`, `gap = 6dp`, `verticalAlignment = CenterVertically`.
  - **Icon**: `13×13dp` external-link vector icon (`strokeWidth = 2.0dp`, `color.text.secondary`: `#8E8E93` D / `#6C6C70` L).
  - **Exact wording & style**: **`"Tap any headline to read in Chrome Custom Tabs"`** (`12sp` Regular [`11.5sp` in mockup], `color.text.secondary`).

---

## 5. List, Settings & News Sheet Typography / Spacing Deltas + Defaults

### 5.1 Shared Typography Helper (`MainActivity.kt:33-38`)

- [ ] Extend `Label(...)` with explicit `lineHeight: TextUnit` and `letterSpacing: TextUnit` parameters. Currently `lineHeight` is hardcoded to `(size * 1.2f).sp` and `letterSpacing` is omitted globally, drifting from `tokens.json` on display headers, tickers, prices, section headers, and news headlines.

### 5.2 Stock List Screen (`app-list-dark.png`, `app-list-light.png`)

| Component | Current Implementation | Target Value (`tokens.md` / `design-spec.md` §2 / `list-*.html`) |
|---|---|---|
| **Header `"Stocks"` + Date** | `34sp` LH `40.8sp`, LS `0sp`, `0dp` vertical gap | `34sp` Bold / `34sp` SemiBold, **LH `38sp`**, **LS `-0.4sp`**, date **`marginTop = -2dp`** tight optical lockup |
| **Header bottom divider** | **Missing** | **`0.5dp`** `color.divider.hairline` (`#262628` D / `#E5E5EA` L), inset **`16dp`** from start below header |
| **Top-right `•••` / Search pill** | No border; Search icon `20dp`; light tint `#000000`; `36dp` hit height | Add **`0.5dp` hairline border** (`#14FFFFFF` D / `#0F000000` L); Search icon **`18dp`**; icon tint `color.icon.primary` (`#FFFFFF` D / **`#1C1C1E`** L); expand vertical touch target to **`48dp`** |
| **`•••` Dropdown menu** | Text-only items, default M3 container | `containerColor = color.bg.surface`, `r = 14dp`, leading icons (`Edit Watchlist` pencil/list, `Refresh Now` refresh + muted timestamp, `Settings` gear) |
| **Row typography & capsule pad** | Missing `lineHeight`/`letterSpacing`; capsule `padding(end = 6.dp)` only | `rowTicker` `17sp` Bold LH `21` LS `-0.2`; `rowCompany` `13sp` Reg LH `16`; `rowPrice` `16sp` SemiBold LH `20` LS `-0.1` `tnum`; `rowPercent` `13sp` SemiBold LH `16` LS `-0.1` `tnum`; capsule **`paddingHorizontal = 6dp`** |
| **Loading shimmer** | Sparkline bar `24dp` tall; alpha pulse ignores reduced motion | Sparkline bar **`34dp`** tall (`76×34dp`); sweep `color.shimmer.base` (`#1C1C1E`/`#EBEBF0`) → `highlight` (`#2C2C2E`/`#F7F7FA`); disable sweep when `AnimatorDurationScale == 0` |
| **Docked `"Business News"` sheet** | Root `safeDrawing` inset leaves solid black/white bar below sheet; no light shadow; `yahoo!finance` vertically centered; subtitle Regular `0dp` top gap; top highlight/grabber alpha `.10`/`.26` | Extend frosted surface to physical bottom edge (**`96dp + WindowInsets.navigationBars`**); light mode **`12dp` upward elevation** (`rgba(0,0,0,0.10)`); exact tokens `topHighlight` (**`#24FFFFFF`** D / **`#14000000`** L) & `grabber` (**`#47FFFFFF`** D / **`#38000000`** L); `"From Yahoo Finance"` **`13sp` Medium (500)** `marginTop = 2dp`; align `"yahoo!finance"` (`14–15sp`, LS `-0.4sp`) to **bottom/subtitle baseline** |
| **Offline banner & Empty / Swipe** | `"Showing saved quotes · 14m ago"` in `text.primary`; empty state missing subtitle; swipe-delete missing Trash icon | Offline strip text **`"Offline · Showing quotes from <age>"`** in `warningText` (`#FFD60A` D / `#9A6700` L); total error uses `errorBg`/`errorText` (`#2C1616`/`#FF6961` D, `#FEECEB`/`#C62828` L); empty state add **`"Search to add stocks or restore the default list."`**; swipe-delete add white Trash icon |

### 5.3 Settings Screen (`app-settings-dark.png`, `app-settings-light.png`)

| Component | Current Implementation | Target Value (`design-spec.md` §5 / `settings-*.html`) |
|---|---|---|
| **Defaults (Required)** | `Models.kt:45`: `theme = Theme.System`, `interval = Interval.Fifteen`, `invert = false` | **Verified conformant in code** (`Follow System` + `15 minutes` + `invert = false`). *(Note: emulator screenshots show `Dark`/`Light` selected only because `ScreenshotCapture.kt` switches themes for capture; do not change production defaults.)* |
| **Top App Bar** | Height `52dp`; Unicode `"‹"` `32sp`; `"Settings"` missing LH/LS | Height **`56dp`**; crisp **`22dp` vector back chevron** (`2.4dp` stroke, `#0A84FF` D / `#007AFF` L) in `48×48dp` target; `"Settings"` `20sp` Bold LH `24sp` LS `-0.2sp` |
| **Section headers (`REFRESH INTERVAL`, `COLORS`, `THEME`)** | `12sp` Medium, LS `0`, `start = 8dp, top = 16dp, bottom = 6dp` | `12sp` **SemiBold (600)**, LH `16sp`, **LS `+0.4sp`**, `paddingStart = 12dp`, `marginTop = 20dp` (`4dp` first section), `marginBottom = 8dp` |
| **Grouped cards & option rows** | No outer border; trailing hint `12sp` `0dp` gap; Unicode `"✓"` | Add subtle **`0.5dp` border** (`#0FFFFFFF` D / `#0A000000` L); keep `minHeight = 56dp` (`52–56dp` accessible); hint `12.5–13sp` with **`8dp` gap** before **`18–20dp` vector checkmark** (`2.5dp` stroke) |
| **Refresh interval footer copy** | `"Android schedules periodic jobs every 15 minutes or longer. At 1 or 5 minutes, widgets use alarms. Doze can delay updates, and frequent refreshes use more battery."` (`padding = 8dp`) | Exact canonical copy (`design-spec.md` §5.1): **`"Android limits standard periodic background jobs to 15 minutes. Selecting 1 or 5 minutes refreshes live while the app is open and uses scheduled alarms for widgets, which increases battery usage and may be deferred by Doze mode."`** (`12sp` Reg, LH `16sp`, `paddingHorizontal = 12dp`, `paddingTop = 8dp`) |
| **COLORS card & Switch** | Swatches `+2.76%` / `-0.94%`, `top = 4dp, gap = 4dp`; default M3 outlined `Switch`; `14dp` uniform pad | Card `minHeight = 64dp`, `paddingStart = 16dp, end = 14dp, vertical = 12dp`; swatches **`+2.76%` / `-1.49%`**, `marginTop = 7dp, gap = 6dp, height = 18dp, paddingHorizontal = 6dp, r = 4dp, 11sp` SemiBold `tnum`; restyle `Switch` to borderless iOS track (`uncheckedTrack = #39393D` D / `#E5E5EA` L, `uncheckedBorder = Transparent`, `uncheckedThumb = #FFFFFF`, `checkedTrack = #0A84FF` D / `#007AFF` L) |
| **Global footer copy** | Left-aligned `"All settings apply immediately to the app and home-screen widgets."` | **Center-aligned**, `12sp` Reg, LH `16sp`, `marginTop = 12–16dp`, `paddingHorizontal = 12dp`; exact copy (`design-spec.md` §5.1): **`"All settings apply immediately to both the app and your home-screen widgets."`** |

### 5.4 Business News Expanded Sheet (`app-news-dark.png` vs. `news.html`)

| Component | Current Implementation | Target Value (`design-spec.md` §6 / `news.html`) |
|---|---|---|
| **Scrim & top highlight** | Default M3 scrim; flat straight `Spacer` top line clips at `24dp` corners | Explicit `scrimColor = #80000000` (D) / `#4D000000` (L); follow `24dp` rounded top edge with `0.5dp` `color.sheet.topHighlight` (`#24FFFFFF` D / `#14000000` L) |
| **Header & Close (`×`) button** | `"yahoo!finance"` on right next to bare `"×"` `IconButton` | Place `"yahoo!finance"` inline after `"From Yahoo Finance"` (`8dp` gap, `13sp`) and render Close as a **`30×30dp` circular pill** (`#2C2C2E` D / `#E5E5EA` L, `×` `17sp` SemiBold `#8E8E93`/`#6C6C70`) inside a **`48×48dp`** touch target |
| **Filter chips (`All`, `VOO`…)** | `paddingHorizontal = 10dp, gap = 6dp, bottom = 10dp`, `12sp` Regular | `height = 28dp, r = 14dp, paddingHorizontal = 12dp, gap = 7–8dp, bottom = 12dp`, **`12.5–13sp` SemiBold (600)** |
| **Article row alignment & type** | `CenterVertically`; meta `12sp` Regular; headline LH `19.2sp` LS `0`; thumbnail lacks placeholder bg | **`Alignment.Top`** (`thumbnail marginTop = 2dp`); meta publisher **`12sp` SemiBold (600)** + `" · "` + time `12sp` Regular `tnum`; headline `16sp` SemiBold **LH `21sp` LS `-0.1sp`**; add `color.bg.surfaceElevated` loading placeholder behind `76×76dp` (`r = 10dp`) thumbnail |
| **Related ticker tags** | `top = 6dp, gap = 4dp`, `5×2dp` pad, `Medium`, `fill @ 14%` | `marginTop = 8dp, gap = 6dp`, fixed **`height = 20dp`**, `paddingHorizontal = 7dp, r = 5dp`, `11sp` **SemiBold (600)** (ticker Bold), fill `color.stroke @ 14%` (D) / `12%` (L), text `color.stroke` |
| **Loading / Error states** | Shimmer omits 2nd headline bar & `76×76dp` thumb box; error is left-aligned `TextButton` | 4 shimmer rows with meta bar + 2 headline bars + `76×76dp` (`r = 10dp`) thumb box; centered error **`"Unable to load Business News"`** + **`[Retry]`** button (`48dp` target) |

---

## 6. Stock Detail (Candlestick / K-Line Screen)

Authoritative specification: [detail.md](detail.md) · Mockups: `detail-dark-1d.html`, `detail-light-1d.html`, `detail-dark-1y.html`, `detail-light-1y.html`, `detail-unavailable.html` (and `@2x` PNGs under `mockups/png/`).

### 6.1 Navigation & Watchlist Affordances

- [ ] **Watchlist row tap → Detail**: Tapping any row on the Stock List (including unavailable `SPCX`) opens Stock Detail with Back label `"Stocks"`. Returning restores exact Stock List scroll position without reloading. *(Optional: tapping only the right `74×24dp` percent capsule may keep `%` ↔ point-change toggle; tapping the row body always opens Detail.)*
- [ ] **Search row tap → Detail**: Tapping the left/body area of any Search result or Suggested row opens this **same** Stock Detail screen with Back label `"Search"`. Returning preserves the Search query and results. Tapping the trailing circular `+` button still adds inline and shows `"Added <SYMBOL> to your watchlist [View]"` per §3.
- [ ] **Add / Remove Watchlist pill (`topbar`, `height = 52dp`)**: Top-right stadium pill (`32dp` visual height, `r = 16dp`, `paddingHorizontal = 12dp`, `48dp` vertical touch target):
  - Not in watchlist: filled accent (`#0A84FF` D / `#007AFF` L), white `14dp` `+` icon + **`"Watchlist"`** (`13sp` SemiBold). Adds immediately, flips pill, broadcasts widget refresh, shows snackbar **`"Added <SYMBOL> to watchlist"`**.
  - In watchlist: elevated pill (`#2C2C2E` D / `#E5E5EA` L, `0.5dp` border), semantic green checkmark (`#30D158` D / `#248A3D` L — never inverted) + **`"Watchlist"`** (`13sp` SemiBold, `color.text.primary`). Tapping removes immediately, flips pill, broadcasts widget refresh, shows Undo snackbar **`"Removed <SYMBOL> from watchlist"`** + **`[Undo]`** (`4000ms`).

### 6.2 Header, Range Chips & Yahoo v8 Mapping

| Component | Target Values (`tokens.json` / `detail.md`) |
|---|---|
| **Ticker & Company** | Ticker `28sp` Bold LH `32sp` LS `-0.4sp` (`color.text.primary`) + inline exchange/currency `12sp` SemiBold LS `+0.2sp` (`color.text.secondary`); company `14sp` Reg LH `18sp`, `marginTop = 2dp`; `0.5dp` divider `marginTop = 10dp, bottom = 12dp` |
| **Hero Price & Delta** | Price **`36sp` Bold LH `40sp` LS `-0.6sp` `tnum`** (2 decimals; 4 if `< 1.00`; `"—"` if unavailable); Delta **`15sp` SemiBold LH `20sp` LS `-0.1sp` `tnum`** formatted **`+3.84 (+2.76%)`** / **`-10.12 (-1.49%)`** + context (`Today`, `Past Week`, `Past Month`, `Past 3 Months`, `Past Year`, `Past 5 Years`) |
| **Extended Hours / Closed** | When extended data exists: `20dp` pill (`r = 6dp`, `#14A277FF` D / `#0F6001D2` L, text `#BF94FF` D / `#6001D2` L) **`"After Hours"`** / **`"Pre-Market"`** + price `13sp` SemiBold `tnum` + colored delta + timestamp. When market closed without extended data: **`"Market closed · At close <time>"`** (`12sp` Medium, `color.text.secondary`) |
| **Range Chips (6)** | **`1D` · `1W` · `1M` · `3M` · `1Y` · `5Y`** (`30dp` visual / `48dp` touch height, `minWidth = 44dp`, `r = 8dp`). Selected: `#2C2C2E` D / `#E5E5EA` L + `0.5dp` border, Bold `#FFFFFF`/`#000000`. Unselected: transparent, SemiBold `#8E8E93`/`#6C6C70`. Disabled: `#636366`/`#AEAEB2` `alpha = 0.55` |
| **Yahoo v8 Mapping** | Reuse existing `YahooSession` + `query1`/`query2` failover on `/v8/finance/chart/{symbol}`: **`1D`**=`range=1d&interval=5m&includePrePost=true` (client-side OHLC roll-up to `15m` if `> 80` bars); **`1W`**=`5d/30m`; **`1M`**=`1mo/1d`; **`3M`**=`3mo/1d`; **`1Y`**=`1y/1wk`; **`5Y`**=`5y/1mo` |

### 6.3 Candlestick (K-Line) Geometry, Volume, Stats & States

- [ ] **Canvas & Chrome**: OHLC readout strip (`20dp`, `11.5sp` Medium `tnum`) above `244dp` chart (`188dp` candle pane + `36dp` optional volume sub-pane + `20dp` X-axis labels; candle pane expands to `224dp` when volume is absent), right Y-axis gutter `48dp` (`11sp` Medium `tnum`), 4 solid `0.5dp` horizontal gridlines (`#1F1F22` D / `#EBEBF0` L), 3–4 dashed vertical gridlines (`2dp/3dp`), `1.0dp` dotted previous-close reference line on `1D` (`#59FFFFFF` D / `#40000000` L) with right-axis pill suppressing any grid label within `16dp`, and `color.chart.extendedBg` shaded extended-hours zone on `1D`.
- [ ] **Candle Body & Wick**: Solid filled rectangles, `bodyW = clamp(slotW * 0.64, 2.0dp, 10.0dp)` enforcing `>= 1.0dp` inter-candle gap, corner radius `1.0dp` (`0.5dp` if `< 4dp`), minimum doji height **`1.5dp`**, centered round-cap wick **`1.2dp`** (`1.0dp` if `bodyW < 3dp`). Volume bars share `bodyW`, alpha **`0.28`** (D) / **`0.24`** (L).
- [ ] **Global `invertGainLoss` Applied**: Swaps green (`#30D158` D / `#248A3D` L) ↔ red (`#FF453A` D / `#D70015` L) across header delta, extended-hours delta, bullish/bearish candle bodies & wicks, and volume bars; **never** flips `+`/`-` signs or the Watchlist `✓` checkmark.
- [ ] **Key Statistics Grid**: 2-column flat hairline table (`36dp` rows, `13sp` Reg label / `13sp` SemiBold `tnum` value): `Open`, `Prev Close`, `Day High`, `Day Low`, `52W High`, `52W Low`, `Volume`, `Exchange` — all sourced from Yahoo v8 `meta` / series (no extra network call).
- [ ] **Unavailable / Market-Closed / Error States**:
  - Unlisted (`SPCX`): `"—"` hero price, **`"Quote unavailable"`**, disabled range chips, `14dp`-radius `color.bg.surface` panel with dashed horizon, **`"Chart Data Unavailable"`**, **`"Yahoo Finance does not provide market quotes or candlestick history for <SYMBOL>."`**, `[Retry]` pill (`48dp` target), `"—"` across all 8 stats. Never render `$0.00`, `NaN`, or `-100.00%`.
  - Closed market with empty `1D` bars: valid header quote + **`"Market closed"`** + **`"No intraday candles yet. Switch to 1W or 1M to view recent sessions."`** + `[View 1W]` pill.
  - Missing OHLC nulls: drop bars with `close == null`; coerce missing `open`/`high`/`low` from `prevClose`/`close` so wicks never invert.

