# Design Tokens — `market_viewer`

Canonical visual token specification for `info.zhuoyin.marketviewer` (Kotlin + Jetpack Compose + Android App Widgets). Machine-readable counterpart: [tokens.json](tokens.json).

All dimensions are expressed in Android **`dp`** (density-independent pixels) and **`sp`** (scale-independent pixels). Numeric stock prices, percentages, and timestamps **must** use tabular numerals (`fontFeatureSettings = "tnum"`) so decimal points and columns remain vertically aligned across rows and during live updates.

---

## 1. Color System

### 1.1 Surfaces & Chrome

| Token | Dark Theme | Light Theme | Usage |
|---|---|---|---|
| `color.bg.canvas` | `#000000` | `#FFFFFF` | Primary Stock List canvas, Search canvas (pure OLED black in dark) |
| `color.bg.groupedCanvas` | `#000000` | `#F2F2F7` | Settings & Edit grouped screen canvas |
| `color.bg.surface` | `#1C1C1E` | `#FFFFFF` | Grouped option cards, modal dialogs, news cards on grouped bg |
| `color.bg.surfaceElevated` | `#2C2C2E` | `#E5E5EA` | Top-right `•••` / Search pill, search input field, pressed chips |
| `color.bg.surfacePressed` | `#3A3A3C` | `#D1D1D6` | Ripple/pressed state for interactive rows and pills |
| `color.bg.sheetFrosted` | `#C71C1C1E` (`rgba(28,28,30,0.78)`) | `#D6F9F9FB` (`rgba(249,249,251,0.84)`) | Business News frosted bottom sheet (API 31+ blur) |
| `color.bg.sheetFallback` | `#F21E1E20` (`rgba(30,30,32,0.95)`) | `#F5F8F8FA` (`rgba(248,248,250,0.96)`) | Business News sheet fallback on API 26–30 (no RenderEffect blur) |
| `color.bg.scrim` | `#80000000` (`rgba(0,0,0,0.50)`) | `#4D000000` (`rgba(0,0,0,0.30)`) | Modal sheet / dialog backdrop scrim |
| `color.widget.bg` | `#1C1C1E` | `#FFFFFF` | Home-screen widget rounded container background |
| `color.widget.border` | `#14FFFFFF` (`rgba(255,255,255,0.08)`) | `#0F000000` (`rgba(0,0,0,0.06)`) | Subtle `0.5dp` inner hairline border on widget container |
| `color.divider.hairline` | `#262628` | `#E5E5EA` | Row inset hairline dividers (`0.5dp`), grouped option dividers |
| `color.sheet.topHighlight` | `#24FFFFFF` (`rgba(255,255,255,0.14)`) | `#14000000` (`rgba(0,0,0,0.08)`) | `0.5dp` specular top border on frosted Business News sheet |
| `color.sheet.grabber` | `#47FFFFFF` (`rgba(255,255,255,0.28)`) | `#38000000` (`rgba(0,0,0,0.22)`) | Top drag handle pill (`36dp × 5dp`) |

### 1.2 Typography & Icon Colors

| Token | Dark Theme | Light Theme | Contrast Check & Usage |
|---|---|---|---|
| `color.text.primary` | `#FFFFFF` | `#000000` | 21:1 on canvas; Title ("Stocks"), Ticker, Price, News headline |
| `color.text.secondary` | `#8E8E93` | `#6C6C70` | 6.3:1 on `#000000`, 5.2:1 on `#1C1C1E`, 5.25:1 on `#FFFFFF` (passes WCAG AA even at `13sp`); Date ("December 6"), Company name, Subtitle, News publisher & timestamp |
| `color.text.tertiary` | `#636366` | `#8E8E93` | Non-critical icons, chevrons, drag handles, disabled hints |
| `color.text.onCapsule` | `#FFFFFF` | `#FFFFFF` | Percent text inside filled gain/loss capsules |
| `color.icon.primary` | `#FFFFFF` | `#1C1C1E` | Icons inside top-right `•••` / Search pill, back/close actions |
| `color.accent.interactive` | `#0A84FF` | `#007AFF` | Radio/selection checkmarks, active switches, "Done" / "Cancel" text buttons |
| `color.accent.destructive` | `#FF453A` | `#D70015` | Swipe-to-delete background, minus-circle delete icon in Edit mode |
| `color.brand.yahoo` | `#A277FF` | `#6001D2` | Subtle `yahoo!` wordmark inside Business News sheet attribution |

> **Accessibility note (Light Theme `text.secondary`)**: Pure iOS `#8E8E93` on `#FFFFFF` achieves only `3.3:1` contrast, which fails WCAG AA for `13sp` company names. Using `#6C6C70` preserves the exact cool Apple neutral gray hue while reaching `5.25:1` contrast on `#FFFFFF`.

### 1.3 Market Semantic Colors (Normal vs. Inverted)

`market_viewer` supports a global **Invert gain/loss colors** setting (used in East Asian markets where red = up and green = down). Color palettes are decoupled into raw **Green** and **Red** ramps, and mapped dynamically by `invertGainLoss`.

#### Raw Color Ramps

| Ramp Token | Dark Theme | Light Theme | Usage |
|---|---|---|---|
| `color.market.green.capsuleBg` | `#249A42` | `#22943F` | Filled % change capsule background (calibrated for crisp `#FFFFFF` semibold numerals) |
| `color.market.green.stroke` | `#30D158` | `#248A3D` | Sparkline stroke and unboxed widget % text |
| `color.market.green.gradientTop` | `#4230D158` (`rgba(48,209,88,0.26)`) | `#3328A745` (`rgba(40,167,69,0.20)`) | Sparkline area gradient top stop |
| `color.market.green.gradientBottom` | `#0030D158` (`rgba(48,209,88,0.00)`) | `#0028A745` (`rgba(40,167,69,0.00)`) | Sparkline area gradient bottom stop |
| `color.market.red.capsuleBg` | `#E53830` | `#DC312A` | Filled % change capsule background (vivid iOS red with high white-text legibility) |
| `color.market.red.stroke` | `#FF453A` | `#D70015` | Sparkline stroke and unboxed widget % text |
| `color.market.red.gradientTop` | `#42FF453A` (`rgba(255,69,58,0.26)`) | `#2EFF3B30` (`rgba(255,59,48,0.18)`) | Sparkline area gradient top stop |
| `color.market.red.gradientBottom` | `#00FF453A` (`rgba(255,69,58,0.00)`) | `#00FF3B30` (`rgba(255,59,48,0.00)`) | Sparkline area gradient bottom stop |
| `color.market.neutral.capsuleBg` | `#3A3A3C` | `#E5E5EA` | Flat `0.00%` or unavailable (`SPCX` `N/A`) capsule |
| `color.market.neutral.capsuleText` | `#AEAEB2` | `#6C6C70` | Text inside neutral/unavailable capsule |
| `color.market.neutral.stroke` | `#636366` | `#AEAEB2` | Flat/unavailable sparkline stroke |

#### Semantic Resolution Table

| Market State | `invertGainLoss = false` (Default) | `invertGainLoss = true` (Inverted) | Sign Prefix |
|---|---|---|---|
| **Gain** (`changePercent > 0`) | `color.market.green.*` | `color.market.red.*` | `+` (e.g. `+2.76%`) |
| **Loss** (`changePercent < 0`) | `color.market.red.*` | `color.market.green.*` | `-` (e.g. `-1.49%`) |
| **Flat** (`changePercent == 0`) | `color.market.neutral.*` | `color.market.neutral.*` | `0.00%` |
| **Unavailable** (`quote == null`, e.g. `SPCX`) | `color.market.neutral.*` | `color.market.neutral.*` | `N/A` (or `—` in 2×2 widget) |

> **Rule**: Inversion changes **color mapping only**—never the `+`/`-` arithmetic sign. The setting applies synchronously to the main app, Stock Detail (header change, candlesticks, volume bars, and extended-hours change), search previews, and all home-screen widgets (`2×2`, `2×4`, `4×4`).

### 1.3.1 Stock Detail Chart, Candlesticks & Range Chips

| Token | Dark Theme | Light Theme | Usage |
|---|---|---|---|
| `color.candle.green.body` | `#30D158` | `#248A3D` | Up candle body fill (or down candle when `invertGainLoss = true`) |
| `color.candle.green.wick` | `#30D158` | `#248A3D` | Up candle high/low wick stroke |
| `color.candle.green.volume` | `#4730D158` (`rgba(48,209,88,0.28)`) | `#3D248A3D` (`rgba(36,138,61,0.24)`) | Volume bar fill paired with green candle |
| `color.candle.red.body` | `#FF453A` | `#D70015` | Down candle body fill (or up candle when `invertGainLoss = true`) |
| `color.candle.red.wick` | `#FF453A` | `#D70015` | Down candle high/low wick stroke |
| `color.candle.red.volume` | `#47FF453A` (`rgba(255,69,58,0.28)`) | `#3DD70015` (`rgba(215,0,21,0.24)`) | Volume bar fill paired with red candle |
| `color.candle.doji` | `#8E8E93` | `#6C6C70` | Neutral doji (`open == close`) when direction cannot be inferred |
| `color.chart.grid` | `#1F1F22` | `#EBEBF0` | `0.5dp` horizontal & dashed vertical chart gridlines |
| `color.chart.axisText` | `#8E8E93` | `#6C6C70` | Y-axis price labels and X-axis time/date labels (`11sp tnum`) |
| `color.chart.baseline` | `#59FFFFFF` (`rgba(255,255,255,0.35)`) | `#40000000` (`rgba(0,0,0,0.25)`) | `1.0dp` dotted previous-close reference line on `1D` chart |
| `color.chart.crosshair` | `#73FFFFFF` (`rgba(255,255,255,0.45)`) | `#59000000` (`rgba(0,0,0,0.35)`) | Interactive press-and-drag scrub vertical hairline |
| `color.chart.extendedBg` | `#14A277FF` (`rgba(162,119,255,0.08)`) | `#0F6001D2` (`rgba(96,1,210,0.06)`) | Subtle pre-market / after-hours shaded chart zone & badge fill |
| `color.chart.extendedDivider` | `#4DA277FF` (`rgba(162,119,255,0.30)`) | `#406001D2` (`rgba(96,1,210,0.25)`) | `0.5dp` dashed vertical boundary between regular & extended hours |
| `color.chart.extendedText` | `#BF94FF` | `#6001D2` | `"After Hours"` / `"Pre-Market"` badge text (5.8:1+ on canvas) |
| `color.chart.staleText` | `#FFB340` | `#8A5A00` | Under-chart stale overnight feed caption (`> 10 min` behind header quote; `9.9:1` D / `5.2:1` L; non-polarity amber) |
| `color.chart.staleDot` | `#FFB340` | `#8A5A00` | `5dp` leading indicator dot on stale overnight chart feed caption |
| `color.chart.skeletonBar` | `#14FFFFFF` (`rgba(255,255,255,0.08)`) | `#12000000` (`rgba(0,0,0,0.07)`) | Neutral translucent ghost-candle bodies, volume stubs, and axis pill stubs on transparent canvas while cold-cache chart data loads |
| `color.chart.skeletonHighlight` | `#24FFFFFF` (`rgba(255,255,255,0.14)`) | `#1F000000` (`rgba(0,0,0,0.12)`) | Soft shimmer sweep band clipped strictly to chart skeleton bars (`1200ms`; static when reduced motion is on) |
| `color.chip.selectedBg` | `#2C2C2E` | `#E5E5EA` | Selected timeframe chip (`1D`..`5Y`) background fill |
| `color.chip.selectedBorder` | `#14FFFFFF` (`rgba(255,255,255,0.08)`) | `#0F000000` (`rgba(0,0,0,0.06)`) | `0.5dp` crisp border on selected range chip |
| `color.chip.selectedText` | `#FFFFFF` | `#000000` | Selected range chip label (`13sp Bold`) |
| `color.chip.unselectedBg` | `#00000000` (`transparent`) | `#00000000` (`transparent`) | Unselected range chip background |
| `color.chip.unselectedText` | `#8E8E93` | `#6C6C70` | Unselected range chip label (`13sp SemiBold`) |
| `color.chip.disabledText` | `#636366` | `#AEAEB2` | Disabled range chip label when quote/range is unavailable |

### 1.4 Shimmer & Status Feedback

| Token | Dark Theme | Light Theme | Usage |
|---|---|---|---|
| `color.shimmer.base` | `#1C1C1E` | `#EBEBF0` | Loading skeleton base |
| `color.shimmer.highlight` | `#2C2C2E` | `#F7F7FA` | Loading skeleton sweep highlight |
| `color.status.warningBg` | `#2C2210` | `#FFF7E6` | Offline / stale-data notice pill background |
| `color.status.warningText` | `#FFD60A` | `#9A6700` | Offline / stale-data notice text & icon |
| `color.status.errorBg` | `#2C1616` | `#FEECEB` | Inline fetch error banner background |
| `color.status.errorText` | `#FF6961` | `#C62828` | Inline fetch error banner text |

### 1.5 US 23/5 Market Session Chips, Chart Shading & Pause Hatch

Non-polarity colors (indigo, cyan, violet, amber, slate) are strictly decoupled from green/red market polarity so they never conflict with `invertGainLoss`. Every chip text/background pairing exceeds WCAG AA (`>= 5.2:1` contrast). Full state matrix and behavior rules live in [sessions.md](sessions.md).

| Token | Dark Theme | Light Theme | Usage |
|---|---|---|---|
| `color.session.overnight.chipBg` | `#295E5CE6` (`rgba(94,92,230,0.16)`) | `#144845C7` (`rgba(72,69,199,0.08)`) | `"Overnight"` chip fill (Detail, Watchlist strip, 4×4 Widget) |
| `color.session.overnight.chipBorder` | `#407D7AFF` (`rgba(125,122,255,0.25)`) | `#334845C7` (`rgba(72,69,199,0.20)`) | `0.5dp` hairline chip border |
| `color.session.overnight.chipText` | `#9E9BFF` | `#4338CA` | `"Overnight"` label & `OVERNIGHT` zone tag (`7.7:1` D / `7.0:1` L) |
| `color.session.overnight.glyph` | `#9E9BFF` | `#4338CA` | Crescent moon vector glyph (`11dp` list / `9.5dp` widget / `10dp` chip) |
| `color.session.overnight.chartBg` | `#145E5CE6` (`rgba(94,92,230,0.08)`) | `#0F4845C7` (`rgba(72,69,199,0.06)`) | `1D` chart overnight band fill (`9:00 PM–4:00 AM ET`) |
| `color.session.overnight.chartDivider` | `#4D7D7AFF` (`rgba(125,122,255,0.30)`) | `#404845C7` (`rgba(72,69,199,0.25)`) | `0.75dp` dashed boundary entering overnight band |
| `color.session.preMarket.chipBg` | `#2432ADE6` (`rgba(50,173,230,0.14)`) | `#140071A4` (`rgba(0,113,164,0.08)`) | `"Pre-Market"` chip fill |
| `color.session.preMarket.chipBorder` | `#405AC8FA` (`rgba(90,200,250,0.25)`) | `#330071A4` (`rgba(0,113,164,0.20)`) | `0.5dp` hairline chip border |
| `color.session.preMarket.chipText` | `#64D2FF` | `#006B9A` | `"Pre-Market"` label & `PRE` zone tag (`10.5:1` D / `5.3:1` L) |
| `color.session.preMarket.glyph` | `#64D2FF` | `#006B9A` | Horizon sun vector glyph (`11dp` list / `9.5dp` widget / `10dp` chip) |
| `color.session.preMarket.chartBg` | `#1232ADE6` (`rgba(50,173,230,0.07)`) | `#0D0071A4` (`rgba(0,113,164,0.05)`) | `1D` chart pre-market band fill (`4:00–9:30 AM ET`) |
| `color.session.preMarket.chartDivider` | `#4D64D2FF` (`rgba(100,210,255,0.30)`) | `#400071A4` (`rgba(0,113,164,0.25)`) | `0.75dp` dashed boundary at `9:30 AM` regular open |
| `color.session.afterHours.chipBg` | `#24A277FF` (`rgba(162,119,255,0.14)`) | `#146001D2` (`rgba(96,1,210,0.08)`) | `"After Hours"` chip fill |
| `color.session.afterHours.chipBorder` | `#40A277FF` (`rgba(162,119,255,0.25)`) | `#336001D2` (`rgba(96,1,210,0.20)`) | `0.5dp` hairline chip border |
| `color.session.afterHours.chipText` | `#BF94FF` | `#6001D2` | `"After Hours"` label & `POST` zone tag (`7.8:1` D / `7.4:1` L; matches `color.chart.extendedText`) |
| `color.session.afterHours.glyph` | `#BF94FF` | `#6001D2` | Dusk twilight vector glyph (`11dp` list / `9.5dp` widget / `10dp` chip) |
| `color.session.afterHours.chartBg` | `#14A277FF` (`rgba(162,119,255,0.08)`) | `#0F6001D2` (`rgba(96,1,210,0.06)`) | `1D` chart after-hours band fill (`4:00–8:00 PM ET`; aliases `color.chart.extendedBg`) |
| `color.session.afterHours.chartDivider` | `#4DA277FF` (`rgba(162,119,255,0.30)`) | `#406001D2` (`rgba(96,1,210,0.25)`) | `0.75dp` dashed boundary at `4:00 PM` regular close (aliases `color.chart.extendedDivider`) |
| `color.session.paused.chipBg` | `#24FF9F0A` (`rgba(255,159,10,0.14)`) | `#1A9A6700` (`rgba(154,103,0,0.10)`) | Optional `"Paused"` pill fill during `8:00–9:00 PM ET` Mon–Thu maintenance pause |
| `color.session.paused.chipBorder` | `#40FF9F0A` (`rgba(255,159,10,0.25)`) | `#339A6700` (`rgba(154,103,0,0.20)`) | `0.5dp` hairline border on pause chip |
| `color.session.paused.chipText` | `#FFB340` | `#8A5A00` | Pause accent text (`9.9:1` D / `5.2:1` L) |
| `color.session.paused.hatchBg` | `#0DFFFFFF` (`rgba(255,255,255,0.05)`) | `#08000000` (`rgba(0,0,0,0.03)`) | Subtle neutral wash behind `8:00–9:00 PM` pause gap band |
| `color.session.paused.hatchStroke` | `#24FFFFFF` (`rgba(255,255,255,0.14)`) | `#1F000000` (`rgba(0,0,0,0.12)`) | `45°` diagonal hatch strokes (`1.0dp` width, `6.0dp` spacing) inside `8:00–9:00 PM` gap |
| `color.session.paused.chartDivider` | `#38FFFFFF` (`rgba(255,255,255,0.22)`) | `#33000000` (`rgba(0,0,0,0.20)`) | `0.75dp` dashed vertical boundary framing `8:00–9:00 PM` gap |
| `color.session.closed.chipBg` | `#2C2C2E` | `#EFEFF4` | Neutral `"Market closed"` chip fill (Weekend, Holiday, Pause) |
| `color.session.closed.chipBorder` | `#14FFFFFF` (`rgba(255,255,255,0.08)`) | `#0F000000` (`rgba(0,0,0,0.06)`) | `0.5dp` hairline border on closed chip |
| `color.session.closed.chipText` | `#AEAEB2` | `#5A5A5E` | `"Market closed"` label (`6.3:1` D / `6.0:1` L) |
| `color.session.earlyClose.chipBg` | `#2C2210` | `#FFF7E6` | `"Early close 1:00 PM"` schedule notice chip fill |
| `color.session.earlyClose.chipBorder` | `#40FFD60A` (`rgba(255,214,10,0.25)`) | `#339A6700` (`rgba(154,103,0,0.20)`) | `0.5dp` hairline border on early-close chip |
| `color.session.earlyClose.chipText` | `#FFD60A` | `#8A5A00` | `"Early close 1:00 PM"` label (`11.1:1` D / `5.6:1` L) |

### 1.6 Edit Watchlist & Overflow Menu Chrome (v0.1.5)

| Token | Dark Theme | Light Theme | Usage |
|---|---|---|---|
| `color.edit.dragHandle` | `#636366` | `#AEAEB2` | Trailing `≡` reorder grip bars at rest (`20dp × 14dp` inside `48dp` target) |
| `color.edit.dragHandleActive` | `#FFFFFF` | `#1C1C1E` | Trailing `≡` reorder grip bars while row is lifted mid-drag |
| `color.edit.dragRowBg` | `#2C2C2E` | `#FFFFFF` | Elevated background fill for actively dragged watchlist row (`elevation = 8dp`, `radius = 12dp`) |
| `color.edit.dragRowBorder` | `#24FFFFFF` (`rgba(255,255,255,0.14)`) | `#14000000` (`rgba(0,0,0,0.08)`) | `0.5dp` specular edge on lifted row during drag |
| `color.edit.menuBg` | `#1C1C1E` | `#FFFFFF` | Anchored `•••` overflow dropdown menu card (`width = 216dp`, `radius = 14dp`) |
| `color.edit.menuBorder` | `#1AFFFFFF` (`rgba(255,255,255,0.10)`) | `#14000000` (`rgba(0,0,0,0.08)`) | `0.5dp` border framing `•••` dropdown menu |
| `color.edit.menuDivider` | `#2C2C2E` | `#E5E5EA` | `0.5dp` divider between menu actions (`Edit Watchlist`, `Refresh Now`, `Settings`) |

### 1.7 Unfolded Two-Pane Chrome (Foldables & Wide Windows)

| Token | Dark Theme | Light Theme | Usage |
|---|---|---|---|
| `color.twoPane.sidebarBg` | `#0E0E10` | `#F5F5F7` | Persistent left Watchlist sidebar canvas in Two-Pane mode (subtle tonal contrast against `#000000`/`#FFFFFF` Detail canvas) |
| `color.twoPane.paneDivider` | `#262628` | `#E5E5EA` | Full-height `1dp` vertical divider separating left sidebar and right Stock Detail pane |
| `color.twoPane.rowSelectedBg` | `#242428` | `#FFFFFF` | Rounded (`12dp`) active ticker highlight card in left sidebar (light mode adds subtle `1dp` elevation shadow) |
| `color.twoPane.rowSelectedBorder` | `#1AFFFFFF` (`rgba(255,255,255,0.10)`) | `#14000000` (`rgba(0,0,0,0.08)`) | `0.5dp` specular border framing the selected sidebar row card |
| `color.twoPane.rowSelectedAccent` | `#0A84FF` | `#007AFF` | `3dp × 28dp` (`r = 1.5dp`) leading accent bar inside selected sidebar row card (never washes out green/red sparklines or capsules) |
| `color.twoPane.modalBorder` | `#1AFFFFFF` (`rgba(255,255,255,0.10)`) | `#14000000` (`rgba(0,0,0,0.08)`) | `0.5dp` hairline border around centered Search / Settings modal overlays in Two-Pane mode |

---

## 2. Typography Scale (`sp`)

Font family: **Android system sans-serif (`FontFamily.SansSerif`, Roboto / Samsung One UI Sans)** with `fontFeatureSettings = "tnum"` on all numeric tokens. Do not bundle proprietary commercial fonts (such as SF Pro); matching exact weight, size, negative display tracking, and tabular numerals achieves the clean iOS Stocks typographic cadence natively on Android.

| Token | Size (`sp`) | Weight | Line Height (`sp`) | Letter Spacing (`sp`) | Features | Usage |
|---|---|---|---|---|---|---|
| `type.displayTitle` | `34` | Bold (`700`) | `38` | `-0.4` | default | Main header `"Stocks"` |
| `type.displayDate` | `34` | SemiBold (`600`) | `38` | `-0.4` | default | Main header date `"December 6"` (same large gray size as title; **always `en-US` `MMMM d`, never system locale**) |
| `type.screenTitle` | `20` | Bold (`700`) | `24` | `-0.2` | default | Sub-screen top bars (`Settings`, `Edit Watchlist`) |
| `type.sheetTitle` | `22` | Bold (`700`) | `26` | `-0.3` | default | `"Business News"` sheet header |
| `type.sheetSubtitle` | `13` | Medium (`500`) | `16` | `0.0` | default | `"From Yahoo Finance"` |
| `type.rowTicker` | `17` | Bold (`700`) | `21` | `-0.2` | default | Watchlist row symbol (`VOO`, `NVDA`, `SPCX`) |
| `type.rowCompany` | `13` | Regular (`400`) | `16` | `0.0` | default | Watchlist company name (single-line ellipsis) |
| `type.rowPrice` | `16` | SemiBold (`600`) | `20` | `-0.1` | `tnum` | Watchlist last price (`669.37`) |
| `type.rowPercent` | `13` | SemiBold (`600`) | `16` | `-0.1` | `tnum` | Watchlist % capsule text (`-1.49%`, `N/A`) |
| `type.body` | `16` | Regular (`400`) | `22` | `0.0` | default | Settings row labels, search input text |
| `type.bodySecondary` | `14` | Regular (`400`) | `19` | `0.0` | default | Settings current value, option subtext, error descriptions |
| `type.sectionHeader` | `12` | SemiBold (`600`) | `16` | `+0.4` | default | Settings uppercase section headers (`DATA & REFRESH`, `APPEARANCE`) |
| `type.newsHeadline` | `16` | SemiBold (`600`) | `21` | `-0.1` | default | News article title (max 3 lines, ellipsis) |
| `type.newsMeta` | `12` | Medium (`500`) | `16` | `0.0` | `tnum` | Publisher name + relative timestamp (`Reuters · 18m ago`) |
| `type.widgetTicker` | `13.5` | Bold (`700`) | `15.5` | `-0.2` | default | Dense widget row ticker (`2×4` and `4×4`; `12.5sp` in `2×2`) |
| `type.widgetTickerCompact` | `12.5` | Bold (`700`) | `14` | `-0.2` | default | Dense `2×2` widget ticker |
| `type.widgetCompany` | `10.5` | Regular (`400`) | `12.5` | `0.0` | default | Dense widget row company name (`2×4` and `4×4`) |
| `type.widgetCompanyCompact` | `9.5` | Regular (`400`) | `11.5` | `0.0` | default | Dense `2×2` widget company name |
| `type.widgetPrice` | `12.5` | SemiBold (`600`) | `14` | `-0.15` | `tnum` | Dense widget row price (`2×4` and `4×4`) |
| `type.widgetPriceCompact` | `11.5` | SemiBold (`600`) | `13` | `-0.15` | `tnum` | Dense `2×2` widget price |
| `type.widgetPercent` | `10` | SemiBold (`600`) | `12` | `-0.1` | `tnum` | Dense widget % badge text (`2×4` and `4×4`) |
| `type.widgetPercentCompact` | `9.5` | SemiBold (`600`) | `11.5` | `-0.1` | `tnum` | Dense `2×2` widget % badge text |
| `type.detailTicker` | `28` | Bold (`700`) | `32` | `-0.4` | default | Stock Detail header ticker (`NVDA`, `SPCX`) |
| `type.detailCompany` | `14` | Regular (`400`) | `18` | `0.0` | default | Stock Detail company name below ticker |
| `type.detailPrice` | `36` | Bold (`700`) | `40` | `-0.6` | `tnum` | Stock Detail large bold hero price (`142.88`, `—`) |
| `type.detailChange` | `15` | SemiBold (`600`) | `20` | `-0.1` | `tnum` | Stock Detail colored delta (`+3.84 (+2.76%)`) |
| `type.detailExtended` | `13` | Medium (`500`) | `17` | `-0.1` | `tnum` | Stock Detail after-hours / pre-market price & delta |
| `type.rangeChip` | `13` | SemiBold (`600`) / Bold (`700` active) | `16` | `0.0` | `tnum` | Stock Detail range selector chips (`1D`..`5Y`) |
| `type.chartAxis` | `11` | Medium (`500`) | `14` | `0.0` | `tnum` | Candlestick chart Y-axis prices and X-axis timestamps |
| `type.chartOhlc` | `11.5` | Medium (`500`) | `15` | `0.0` | `tnum` | OHLC readout strip above candlestick plot |
| `type.statLabel` | `13` | Regular (`400`) | `17` | `0.0` | default | Key Statistics metric label (`Open`, `52W High`, `Volume`) |
| `type.statValue` | `13` | SemiBold (`600`) | `17` | `-0.1` | `tnum` | Key Statistics metric value (`141.90`, `48.2M`, `—`) |
| `type.sessionChip` | `11` | SemiBold (`600`) | `14` | `0.0` | default | Inline session pills (`Overnight`, `Pre-Market`, `After Hours`, `Market closed`, `Early close 1:00 PM`) |
| `type.chartZoneLabel` | `9.5` | SemiBold (`600`) | `12` | `+0.3` | default | Subtle top-of-band `1D` chart zone tags (`OVERNIGHT`, `PRE`, `POST`) |
| `type.chartCaption` | `10.5` | Medium (`500`) / SemiBold (`600` stale) | `14` | `0.0` | `tnum` | Under-chart caption row below X-axis (left: feed source + `"through H:MM PM"` / empty notice; right: session legend) |
| `type.chartCornerHint` | `9.5` | Medium (`500`) | `12` | `0.0` | default | Unobtrusive bottom-left corner hint inside empty `OVERNIGHT` band (`"No chart prints yet"` / `"No overnight prints"`) |
| `type.statsSectionTitle` | `10.5` | SemiBold (`600`) | `14` | `+0.4` | default | Uppercase Key Statistics panel title (`KEY STATISTICS`) |
| `type.statsSessionLabel` | `11.5` | Medium (`500`) | `15` | `0.0` | `tnum` | Right-aligned Key Statistics session scope label (`Regular session · Fri Dec 4`) |
| `type.rowExtendedSub` | `11` | SemiBold (`600`) | `14` | `-0.1` | `tnum` | Watchlist row inline extended-hours sub-line (`☾ Overnight  138.07  -0.53%`) |
| `type.widgetExtendedSub` | `9.5` | SemiBold (`600`) | `12` | `-0.1` | `tnum` | Dense `4×4` & `2×4` widget row extended-hours sub-line (`☾ Overnight 138.07 -0.53%`) |
| `type.widgetFooterCaption` | `9` | Medium (`500`) | `11.5` | `0.0` | `tnum` | Compact tooltip-free widget footer clarifying regular close vs. active overnight (`Close · Fri Dec 4` / `☾ Mon Dec 7 trading day`) |

### 2.1 Hard Rule: Mandatory `en-US` Locale & Market Timezone (`meta.locale`)

Every date, month name, weekday, AM/PM marker, and timezone abbreviation across the entire app and all home-screen widgets (`2×2`, `2×4`, `4×4`) **MUST** format using an explicit **`en-US` (`Locale.US`)** locale — **never** `Locale.getDefault()` or the Android system locale.

- **Never mix system-locale dates into English UI**: For example, on a device configured in `zh-CN` (such as a Galaxy Z Fold 8), the large Stock List header date must render as **`"December 6"`**, never `"十二月 6"`.
- **Large Stock List date typography preserved**: Keep the exact iOS Stocks lockup (`type.displayDate`: `34sp` SemiBold, LH `38sp`, LS `-0.4sp`, `color.text.secondary`), displaying the current local calendar month + day formatted with `Locale.US` and pattern `"MMMM d"`.
- **Universal coverage**: Applies equally to widget headers (`"Dec 7"`), regular-close captions (`"Close · Fri Dec 4"`, `"At close · Fri Dec 4"`), wall-clock timestamps (`"Sun 10:48 PM EST"`), reopen notices (`"Mon Dec 7 trading day starts 9:00 PM tonight"`), chart X-axis labels (`"9 PM"`, `"4 AM"`, `"Mon"`, `"Nov 19"`), and News relative timestamps (`"18m ago"`).
- **US market timezone**: All US 23/5 session boundaries, trade dates, and market-clock timestamps evaluate and format in **`America/New_York`** (`EST` / `EDT`). See [sessions.md](sessions.md) §7 for the complete formatting and string matrix.

---

## 3. Spacing, Layout & Corner Radii (`dp`)

### 3.1 Spacing Scale

| Token | Value (`dp`) | Usage |
|---|---|---|
| `space.2xs` | `2` | Tight vertical pair spacing (ticker-to-company, title-to-date overlap margin `-2dp`) |
| `space.xs` | `4` | Price-to-capsule gap, badge inner padding |
| `space.sm` | `8` | Tight inner gaps, widget horizontal item gaps, grabber top margin |
| `space.md` | `12` | Column gap between ticker, sparkline, and price; card inner padding |
| `space.lg` | `16` | Screen horizontal page margins, inset divider start offset, sheet padding |
| `space.xl` | `20` | Section spacing in Settings and News |
| `space.2xl` | `24` | Empty-state vertical rhythm |

### 3.2 Component Dimensions

| Token | Value (`dp`) | Usage |
|---|---|---|
| `size.headerPillHeight` | `36` | Visual height of top-right `•••` + Search pill (touch target expanded to `48dp` vertically) |
| `size.headerPillWidth` | `84` | Two `40dp` icon slots + `4dp` horizontal inset |
| `size.stockRowHeight` | `68` | Standard Stock List row height (`>= 48dp` touch target); expands to `74dp` (`size.stockRowExtendedHeight`) when active extended sub-line is shown |
| `size.sparklineWidth` | `76` | Main list intraday sparkline width (`64dp` on narrow `<360dp` Fold cover screen) |
| `size.sparklineHeight` | `34` | Main list intraday sparkline height |
| `size.percentCapsuleWidth` | `74` | Fixed right-aligned capsule width (`-12.34%` fits without wrapping) |
| `size.percentCapsuleHeight` | `24` | Fixed capsule height |
| `size.settingsRowHeight` | `56` | Minimum height for each single-option Settings row |
| `size.newsSheetCollapsedHeight` | `96` | Collapsed Business News dock height above navigation bar inset |
| `size.hairlineThickness` | `0.5` | Row divider and specular border thickness |
| `size.touchTargetMin` | `48` | Minimum accessible tap target across all interactive controls |
| `size.detailTopBarHeight` | `52` | Stock Detail top navigation bar height |
| `size.watchlistPillHeight` | `32` | Stock Detail top-right `+ Watchlist` / `✓ In Watchlist` pill visual height (`48dp` touch target) |
| `size.rangeChipHeight` | `30` | Stock Detail range chip visual height (`48dp` vertical touch target) |
| `size.rangeChipMinWidth` | `44` | Minimum range chip width so `3M` / `5Y` stay balanced across phone widths |
| `size.detailChartTotalHeight` | `clamp(160, 0.30 × paneH, 296)` (`238` phone ref) | Responsive chart height driven by usable Detail `paneHeightDp` (inside system bars); `238dp` on `393×852`, `235dp` on `345×844`, `236dp` on `1100×840`, `194–176dp` on physical Fold 8 `2448×1848px @ 420–460dpi`, `296dp` on `840×1100`, `160dp` on `852×393` |
| `size.detailChartCandlePaneHeight` | `total - volume - 20` (`182` phone ref) | Primary candlestick plot height (reclaims volume height `total - 20` when volume is absent) |
| `size.detailChartVolumePaneHeight` | `clamp(28, 0.15 × total, 44)` (`36` phone ref) | Optional integrated volume sub-bar pane below candlesticks |
| `size.detailChartXAxisHeight` | `20` | Bottom time/date tick label row |
| `size.detailChartYAxisWidth` | `48` | Right-aligned price axis label gutter |
| `size.detailStatRowHeight` | `34` | Key Statistics 2-column row height (`33–36dp`, `31dp` in compact 2-col landscape phone) |
| `size.sessionChipHeight` | `20` | Inline session chip height in Stock Detail header and Watchlist status strip |
| `size.widgetSessionChipHeight` | `17` | Compact session chip height in `4×4` widget header (`W4 >= 290dp`) |
| `size.rowSessionGlyph` | `11` | Subtle extended-session vector glyph beside ticker in Watchlist rows |
| `size.widgetSessionGlyph` | `9.5` | Compact extended-session vector glyph beside ticker in `2×2` widgets (`8.5dp`) and inline extended line in `2×4` / `4×4` widgets |
| `size.chartCaptionHeight` | `18` | Under-chart caption & session shading legend row below X-axis (`1D` only) |
| `size.widgetFooterCaptionHeight` | `15.5` | Always-visible tooltip-free session/close caption bar at bottom of `2×2`, `2×4`, and `4×4` widgets during extended sessions (`15dp` + `0.5dp` rule) |
| `size.widgetRowHeight2x2Overnight` | `33` | Dense `2×2` widget row height during extended/closed sessions (`32dp` on `H1 < 152dp`) |
| `size.widgetRowHeight2x2Regular` | `35` | Dense `2×2` widget row height during Regular hours (`32dp` on `H1 < 152dp`) |
| `size.widgetRowHeight2x4Overnight` | `33` | Dense `2×4` widget row height during extended/closed sessions (`32dp` on `H1 < 152dp`) |
| `size.widgetRowHeight2x4Regular` | `35` | Dense `2×4` widget row height during Regular hours (`32dp` on `H1 < 152dp`) |
| `size.widgetRowHeight4x4` | `37` | Dense `4×4` widget row height across both Regular and extended sessions |
| `size.widgetHeaderHeight4x4` | `25` | Compact `4×4` widget top header height (`+ 0.5dp` divider + `2dp` margin = `27.5dp`) |
| `size.editRowHeight` | `58` | Edit Watchlist row height (leading `−` circle + Ticker/Company + trailing `≡` handle) |
| `size.editRemoveCircleSize` | `22` | Visual diameter of red minus-circle remove icon (`48dp` touch target) |
| `size.editDragHandleWidth` | `20` | Visual width of trailing 3-bar `≡` reorder grip (`48dp` touch target) |
| `size.editDragHandleHeight` | `14` | Visual height of trailing 3-bar `≡` reorder grip (`3 × 2dp` bars, `5dp` pitch) |
| `size.editDragRowElevation` | `8` | Elevation applied to lifted watchlist row while actively dragging |
| `size.editDonePillHeight` | `34` | Visual height of top-right `"Done"` button pill in Edit mode (`48dp` touch target) |
| `size.editDonePillMinWidth` | `68` | Minimum width of top-right `"Done"` button pill (`16dp` horizontal padding) |
| `size.overflowMenuWidth` | `216` | Anchored `•••` overflow dropdown menu width |
| `size.twoPaneMinWidthOpen` | `600` | Minimum window width for unfolded foldable / medium tablet Two-Pane activation (when `height >= 480dp`) |
| `size.twoPaneExpandedWidth` | `840` | Expanded window width breakpoint where Two-Pane activates across wide windows/emulators/inner displays (`height >= 480dp`) |
| `size.twoPaneMinHeight` | `480` | Minimum window height guard preventing landscape phones / rotated cover screens from entering cramped Two-Pane |
| `size.sidebarWidthCompact` | `264` | Two-Pane left sidebar width at `600–699dp` window width (sparkline omitted) |
| `size.sidebarWidthMedium` | `304` | Two-Pane left sidebar width at `700–839dp` window width (`54dp` sparkline) |
| `size.sidebarWidthPortrait` | `324` | Two-Pane left sidebar width at `840–1023dp` inner portrait reference (`60dp` sparkline) |
| `size.sidebarWidthLandscape` | `360` | Two-Pane left sidebar width at `>= 1024dp` inner landscape & tablet (`72dp` sparkline) |
| `size.paneDividerWidth` | `1` | Full-height vertical divider thickness separating left sidebar and right Detail pane |
| `size.sidebarRowHeight` | `66` | Standard Watchlist sidebar row height in Two-Pane mode (expands to `74dp` for active extended-hours sub-line) |
| `size.sidebarNewsDockHeight` | `72` | Compact frosted `"Business News"` dock anchored at bottom of left sidebar in Two-Pane mode |
| `size.sidebarSelectedAccentWidth` | `3` | Width of leading interactive-accent bar on selected sidebar row (`height = 28dp`, `radius = 1.5dp`) |
| `size.detailContentMaxWidth` | `760` | Maximum centered content width inside right Detail pane on ultra-wide (`> 1200dp`) displays |
| `size.detailChartTotalHeightPortraitTwoPane` | `296` | Responsive rule output (`clamp(160, 0.30 × 1048, 296)`) in unfolded inner portrait (`840 × 1100 dp`) |
| `size.detailChartTotalHeightLandscapeTwoPane` | `236` | Responsive rule output (`clamp(160, 0.30 × 788, 296)`) in reference unfolded inner landscape (`1100 × 840 dp`; `194–176dp` on physical Z Fold 8 `2448×1848px @ 420–460dpi`) so `KEY STATISTICS` + rows fit above fold |
| `size.modalSearchMaxWidth` | `560` | Maximum width of centered Search & Add Ticker modal overlay in Two-Pane mode |
| `size.modalSettingsMaxWidth` | `540` | Maximum width of centered Settings modal overlay in Two-Pane mode |
| `size.modalNewsMaxWidth` | `600` | Maximum width of expanded Business News modal sheet overlay in Two-Pane mode |

### 3.3 Corner Radii

| Token | Value (`dp`) | Usage |
|---|---|---|
| `radius.candleBody` | `1` | Candlestick body subtle corner rounding (`0.5dp` when body width `< 4dp`) |
| `radius.widgetCapsuleCompact` | `4` | Compact percent badge inside `2×2` home-screen widget |
| `radius.widgetCapsule` | `4.5` | Compact percent badge inside `2×4` and `4×4` home-screen widgets |
| `radius.capsule` | `6` | Percent change capsule (`-1.49%`), ticker tag chips in news |
| `radius.chip` | `8` | Stock Detail range selector chip (`1D`..`5Y`), extended-hours tag |
| `radius.input` | `10` | Search bar input field, news thumbnail image |
| `radius.editRowDragged` | `12` | Corner radius on lifted watchlist row while mid-drag |
| `radius.sidebarSelection` | `12` | Corner radius on selected ticker highlight card in Two-Pane left sidebar |
| `radius.card` | `14` | Grouped Settings containers, modal cards, `•••` dropdown menu, unavailable-chart panel |
| `radius.watchlistPill` | `16` | Stock Detail top-right watchlist pill (`height / 2`) |
| `radius.editDonePill` | `17` | Edit Watchlist top-right `"Done"` pill (`height / 2`) |
| `radius.pill` | `18` | Top-right `•••` + Search action pill (full stadium `height / 2`) |
| `radius.modalOverlay` | `20` | Corner radius on centered Search & Settings modal overlays in Two-Pane mode |
| `radius.widget` | `22` | Home-screen widget container (harmonizes with Android 12+ system widget radius and One UI `22–24dp` rounding) |
| `radius.sheet` | `24` | Top corners of Business News frosted bottom sheet |

---

## 4. Sparkline & Chart Styling

| Token | Value | Specification |
|---|---|---|
| `sparkline.strokeWidth` | `1.5dp` (App) / `1.3dp` (Widget) | Smooth anti-aliased `Path`, `StrokeCap.Round`, `StrokeJoin.Round` |
| `sparkline.gradientAlphaTop` | `0.26` (Dark) / `0.20` (Light) | Vertical linear gradient starting directly at the series top bound |
| `sparkline.gradientAlphaBottom` | `0.00` | Fully transparent at the bottom of the sparkline canvas |
| `sparkline.baseline.strokeWidth` | `1.0dp` | Previous close horizontal reference line |
| `sparkline.baseline.dashLength` | `1.5dp` | Dotted segment length (`PathEffect.dashPathEffect(floatArrayOf(1.5dp, 2.5dp))`) |
| `sparkline.baseline.gapLength` | `2.5dp` | Gap between dots |
| `sparkline.baseline.colorDark` | `#59FFFFFF` (`rgba(255,255,255,0.35)`) | Subtle dotted line over pure black |
| `sparkline.baseline.colorLight` | `#40000000` (`rgba(0,0,0,0.25)`) | Subtle dotted line over pure white |
| `sparkline.baseline.visibilityRule` | Conditional | Render only when `previousClose` is non-null and lies inside `[minSeriesPrice, maxSeriesPrice]` (with `4%` padding). When intraday range is completely above or below `previousClose` without crossing, omit or clamp—matching iOS Stocks where some rows show the dotted baseline and others do not. |
| `sparkline.unavailable.dashLength` | `3.0dp` | Centered horizontal dashed placeholder when quote/series is missing (`SPCX`) |
| `sparkline.unavailable.gapLength` | `3.0dp` | Gap for unavailable placeholder line |
| `sparkline.paddingVertical` | `3dp` | Prevents `1.5dp` stroke peaks/troughs from clipping at canvas bounds |
| `candlestick.bodyWidth` | `clamp(slotW × 0.64, 2.0dp, 10.0dp)` | Solid body width scaled to candle count; guarantees `>= 1.0dp` gap between bodies |
| `candlestick.dojiMinBodyHeight` | `1.5dp` | Minimum body height when `open == close` so flat candles never disappear |
| `candlestick.wickStrokeWidth` | `1.2dp` (`1.0dp` if body `< 3dp`) | Centered high-to-low wick with `StrokeCap.Round` |
| `candlestick.gridStrokeWidth` | `0.5dp` | 4 horizontal solid lines + 3–4 vertical dashed lines (`2dp` dash / `3dp` gap) |
| `candlestick.baseline` | `1.0dp` (`2dp` dash / `3dp` gap) | Previous-close dotted reference line on `1D` when within Y bounds |
| `candlestick.volumeAlpha` | `0.28` (Dark) / `0.24` (Light) | Subtle semantic-colored volume bars aligned with candle bodies |
| `candlestick.maxCandlesBeforeRollup` | `80` | Client-side OHLC roll-up threshold (e.g., 3-bar `15m` merge on extended `1D`) |
| `candlestick.sessionOverlay.zoneDivider` | `0.75dp` (`2.5dp` dash / `2.5dp` gap) | Vertical dashed boundary separating Pre-Market, Regular, After Hours, Pause, and Overnight zones |
| `candlestick.sessionOverlay.pauseHatch` | `45°`, `1.0dp` stroke, `6.0dp` spacing | Diagonal hatch fill inside the `8:00–9:00 PM ET` daily pause band (`color.session.paused.hatchBg` + `hatchStroke`) |
| `candlestick.sessionOverlay.extendedCandleAlpha` | `0.88` | Subtle opacity attenuation on Pre-Market & After Hours candles so Regular session remains visually dominant |
| `candlestick.sessionOverlay.pauseEdgeStripWidthDp` | `8dp` | Right-edge `45°` hatched termination strip flush along `8:00 PM` during active `PAUSED` (`8–9 PM` Mon–Thu; never embedded inside `1D`) |
| `candlestick.sessionOverlay.overnightLine` | `1.5dp` stroke, `2.5dp` point radius | Real Nasdaq last-sale polyline/dots plotted inside `OVERNIGHT` (`9 PM D-1 → 3:55/4 AM D`); gaps `> 5 min` stay unbridged |
| `candlestick.sessionOverlay.staleFeedThresholdMin` | `10 min` (`600 s`) | Threshold at which the under-chart Nasdaq last-sale caption turns amber SemiBold (`color.chart.staleText`) when lagging the header overnight quote |
| `candlestick.sessionOverlay.us235SessionWidthRatios` | `0.304 / 0.239 / 0.283 / 0.174` | Proportional left-to-right `1D` timeline ratios for `OVERNIGHT` (`7h`), `PRE` (`5.5h`), `REGULAR` (`6.5h`), `POST` (`4h`) across 23h |

---

## 5. Frosted Material & Elevation

| Token | Dark Theme | Light Theme | Implementation Notes |
|---|---|---|---|
| `material.frostedSheet.blurRadius` | `24dp` | `24dp` | Android 12+ (API 31+): Compose `Modifier.blur` / `RenderEffect` on backdrop capture or Haze library; API 26–30: fall back gracefully to `color.bg.sheetFallback` without runtime crashes |
| `material.frostedSheet.shadow` | `0dp` (top specular `0.5dp` border `#24FFFFFF`) | `elevation = 12dp`, ambient `rgba(0,0,0,0.10)` + top hairline `#14000000` | Keeps dark OLED edges crisp while separating white-on-white light sheets |
| `motion.sheetExpandMs` | `280ms` | `280ms` | Spring (`dampingRatio = 0.85f, stiffness = 380f`), fully interruptible via drag gesture |
| `motion.rowSwipeSnapMs` | `220ms` | `220ms` | Fast ease-out; respects system `AnimatorDurationScale == 0` (reduced motion disables springs/shimmer sweep) |
| `motion.rangeSwitchCrossfadeMs` | `150ms` | `150ms` | Crisp crossfade when switching `1D`..`5Y` candlestick ranges; instant when reduced motion is on |
| `motion.chartDataFadeInMs` | `160ms` | `160ms` | Fast `FastOutSlowInEasing` fade-in (`0 → 1`) when live chart replaces loading skeleton (`skeleton` exits in `100ms`; `0ms` on reduced motion; zero staggered bar draw) |
| `motion.chartSkeletonSweepMs` | `1200ms` | `1200ms` | Soft horizontal sheen clipped to ghost-candle skeleton bars during cold-cache loading only (static when reduced motion is on) |
