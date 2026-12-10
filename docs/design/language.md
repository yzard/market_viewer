# Language & Localization Specification — `market_viewer` v0.1.6

Authoritative UI, locale resolution, date/time formatting, widget sync, and complete bilingual (`en-US` / `zh-CN`) string specification for **`info.zhuoyin.marketviewer`** (Android, Kotlin + Jetpack Compose + Android App Widgets).

> **Supersedes Round 3c `en-US` Hard Rule**: In v0.1.3–v0.1.5, [sessions.md](sessions.md) §7 mandated `Locale.US` everywhere to prevent mixed Chinese/English headers (such as `"十二月 6"` next to `"Overnight"`). Starting in **v0.1.6**, `market_viewer` adds first-class **English** and **简体中文** localization controlled by an explicit **Language / 语言** setting (`Follow System / 跟随系统` default). Every string and every date/time format now resolves deterministically from a single resolved `AppLocale` (`EN` or `ZH_CN`)—never mixing languages on the same surface.

Reference mockups (`1 CSS px = 1 dp`, `@2x` PNGs under `mockups/png/`):
- **v0.1.7 Unified Settings dropdown rows** (English Dark / Light & Theme menu open): [settings-dropdowns-dark.html](mockups/settings-dropdowns-dark.html) · [settings-dropdowns-light.html](mockups/settings-dropdowns-light.html) · [settings-theme-menu-dark.html](mockups/settings-theme-menu-dark.html)
- v0.1.6 Settings reference (English Dark / Light & 简体中文 Dark): [settings-language-dark.html](mockups/settings-language-dark.html) · [settings-language-light.html](mockups/settings-language-light.html) · [settings-language-zh-dark.html](mockups/settings-language-zh-dark.html)
- Stock List in 简体中文 (Dark): [list-zh-dark.html](mockups/list-zh-dark.html)
- Stock Detail `1D` Overnight in 简体中文 (Dark): [detail-zh-dark.html](mockups/detail-zh-dark.html)
- `4×4` Home-Screen Widget in 简体中文 (Dark): [widget-4x4-zh-dark.html](mockups/widget-4x4-zh-dark.html)

---

## 1. Settings UI: `Language / 语言` Dropdown Row (Updated in v0.1.7)

> **v0.1.7 Update**: Supersedes the v0.1.6 3-row radio card. Starting in **v0.1.7** ([round6-v017.md](round6-v017.md) §7), **`Theme`** and **`Language`** share a single 2-row iOS-style grouped inset card under **`DISPLAY & LANGUAGE` / `显示与语言`** and reuse the exact same single-row dropdown control (`SettingsDropdownRow`) introduced for `Widget refresh interval` in v0.1.6.

### 1.1 Placement & Pattern
Place the **`Language` (`语言`)** row inside the **`DISPLAY & LANGUAGE` (`显示与语言`)** grouped inset card in `SettingsScreen` (`Overlays.kt`) immediately below **`Theme` (`外观主题`)**, separated by a `0.5dp` hairline divider inset `16dp` from the start edge:

- **Section Header**: `"DISPLAY & LANGUAGE"` (`en`) / `"显示与语言"` (`zh-CN`), `12sp` SemiBold (`600`), LH `16sp`, LS `+0.4sp` (`0sp` for CJK), `color.text.secondary`, `paddingStart = 12dp`, `paddingTop = 20dp`, `paddingBottom = 8dp`.
- **Card Container**: `color.bg.surface` (`#1C1C1E` Dark / `#FFFFFF` Light), `14dp` corner radius (`radius.card`), `0.5dp` border (`#0FFFFFFF` Dark / `#0A000000` Light).
- **Closed Trigger Row** (`minHeight = 56dp`, `paddingHorizontal = 16dp`, full-row clickable, `Role.DropdownList`, `stateDescription = selectedLabel`):
  - Left label: **`Language`** (`en`) / **`语言`** (`zh-CN`), `16sp` Regular, `color.text.primary`, `weight(1f)`.
  - Right value + chevron: current selection (`Follow System` / `跟随系统`, `English`, or `简体中文`), `15sp` Regular, `color.text.secondary` (shifts to `color.accent.interactive` while open), `6dp` gap, `12 × 14 dp` up/down double chevron (`1.6dp` stroke).
- **Dropdown Menu** (`220dp` width, `minWidth = 200dp`, `14dp` radius, anchored `BottomEnd` `4dp` below row, `minHeight = 46dp` per item, `0.5dp` `14dp`-inset dividers, selected item shows `10%` `color.accent.interactive` tint + trailing `18dp` checkmark):

| Order | Enum Value | Display Label (EN UI) | Display Label (ZH UI) | Checkmark (in Menu) |
|---|---|---|---|---|
| 1 | `Language.System` *(Default)* | `Follow System` | `跟随系统` | `18dp` `Icons.Default.Check`, `color.accent.interactive` (`#0A84FF` D / `#007AFF` L) |
| 2 | `Language.English` | `English` | `English` | Same |
| 3 | `Language.Chinese` | `简体中文` | `简体中文` | Same |

> **Autonym rule**: Always display `English` as **`English`** (even when UI is in Chinese) and Simplified Chinese as **`简体中文`** (even when UI is in English) — both in the closed row's right-hand value and inside the dropdown menu — so a user who switches languages accidentally can always recognize and switch back without reading the foreign language. Only **`Follow System` / `跟随系统`** translates with the active UI language.

### 1.2 Immediate Application Contract
- Persist `language: Language = Language.System` inside the `Settings` DataStore JSON payload (`ignoreUnknownKeys = true` preserves backwards compatibility with v0.1.5 installs, defaulting seamlessly to `Language.System`).
- Selecting any row updates DataStore immediately and recomposes the entire Compose tree in place—**zero activity recreation flicker, zero lost scroll offset, zero lost Detail state, and zero network refetch**.
- Provide `LocalAppStrings` and `LocalAppLocale` via `CompositionLocalProvider` in `MainActivity` (computed from `model.settings.language` + `LocalConfiguration.current`).
- **Home-Screen Widgets**:
  - `MarketApplication` observes `store.state` and triggers `StockWidget.updateAll(this, state)` whenever `settings.language` changes AND inside `onConfigurationChanged(newConfig)` when `settings.language == Language.System` and the OS locale changes.
  - Append `/${resolvedLang.tag}` (`en` or `zh`) to the `RemoteViewsService` adapter intent URI:
    ```
    marketviewer://widget/$id/${cell.width}/${cell.height}/$dark/${state.settings.invert}/${resolvedLang.tag}
    ```
    This forces Android's launcher to rebind the `RemoteViewsFactory` and re-render every widget row in the new language immediately.

---

## 2. Locale Resolution & Preservation Rules

### 2.1 Resolution Matrix

| `Settings.language` | System Locale (`Configuration.locales[0]`) | Resolved `AppLocale` | String Bundle | Date/Time `java.util.Locale` |
|---|---|---|---|---|
| `Language.System` | `zh`, `zh-CN`, `zh-Hans`, `zh-SG`, `zh-TW`, `zh-HK`, `zh-Hant` (`locale.language == "zh"`) | `AppLocale.ZH_CN` | `zh-CN` (简体中文) | `Locale.SIMPLIFIED_CHINESE` (`zh-CN`) |
| `Language.System` | Any non-`zh` locale (`en-US`, `en-GB`, `ja-JP`, `de-DE`, etc.) | `AppLocale.EN` | `en` (English) | `Locale.US` (`en-US`) |
| `Language.English` | Any | `AppLocale.EN` | `en` (English) | `Locale.US` (`en-US`) |
| `Language.Chinese` | Any | `AppLocale.ZH_CN` | `zh-CN` (简体中文) | `Locale.SIMPLIFIED_CHINESE` (`zh-CN`) |

### 2.2 Non-Translated & Preserved Elements (Hard Invariants)
1. **Ticker Symbols**: Never translate or alter (`VOO`, `QQQ`, `NVDA`, `IBKR`, `SPCX`, `BRK-B`, `BTC-USD`).
2. **Company Names**: Keep exactly as delivered by Yahoo Finance / default list (`NVIDIA Corporation`, `Apple Inc.`, `Vanguard S&P 500 ETF`). Do not maintain hand-translated company dictionaries that go stale or diverge from Yahoo search results.
3. **Numbers, Signs & Currencies**:
   - Always use ASCII Arabic digits (`0-9`) with `fontFeatureSettings = "tnum"`.
   - Always use `.` for decimal point and `,` for thousands grouping (e.g., `13,881.00`, `138.81`).
   - Always keep `+` / `-` sign prefixes and `%` suffix (`+2.76%`, `-0.53%`, `+$2,041.00`).
   - Volume suffixes in `zh-CN`: **Decision** — use **`亿` / `万`** for Chinese volume readability OR keep **`B` / `M` / `K`**? Keep **`B` / `M` / `K`**? Wait: in Chinese US-stock apps (moomoo/Futu, Tiger, Xueqiu), `68.4M` or `6840万` are both used, while `B`/`M`/`K` stays ultra-compact inside `13sp` Key Statistics cells without overflowing narrow `345dp` Fold Cover or 2-column landscape columns. **Rule**: Use **`亿` (`>= 1e8`) / `万` (`>= 1e4`)** in `zh-CN` (`6840.0万` → **`6840万`**, **`1.23亿`**) because `1.23亿` (5 chars) and `6840万` (5 chars) are just as compact as `68.4M` (5 chars) and instantly natural to Chinese equity investors! Format `>= 100_000_000` as `"%.2f亿"`, `>= 10_000` as `"%.1f万"` (drop `.0` if `>= 1000万`), `< 10_000` as raw integer.
4. **Exchange Codes & Currency Codes**: Keep `NASDAQ`, `NYSE`, `NYSE ARCA`, `TSX`, `HKEX`, `LSE`, `CCC`, `USD`, `CAD`, `HKD`, `GBP` unchanged.
5. **Gain / Loss Color Convention (`invertGainLoss`)**:
   - **NEVER auto-invert colors** when switching to `简体中文`!
   - `invertGainLoss` remains an independent user toggle (`false` = green up / red down; `true` = red up / green down). Users who prefer Chinese red-up / green-down toggle **`涨跌颜色反转`** explicitly.
6. **Brand Marks**: `yahoo! finance` lockup stays as the official brand wordmark; surrounding copy translates (`来自 Yahoo Finance` / `From Yahoo Finance`).

---

## 3. Date & Time Formatting Rules (`en-US` vs. `zh-CN`)

### 3.1 Clock Format Decision for `zh-CN`: **24-Hour (`HH:mm`)**
- **`en` (`Locale.US`)**: Keeps the exact existing **12-hour (`h:mm a`)** patterns established in Round 3c (`Sun 10:48 PM EST`, `9:00 PM tonight`, `9 PM`, `4 AM`, `9:30`, `4 PM`, `8 PM`).
- **`zh-CN` (`Locale.SIMPLIFIED_CHINESE`)**: Uses **24-hour (`HH:mm` / `H:mm`)** consistently across all prose, headers, charts, and widgets (`周日 22:48 EST`, `今晚 21:00`, `21:00`, `04:00`, `09:30`, `16:00`, `20:00`).
  - **Why 24-hour in `zh-CN`**: (1) Standard across Chinese US-stock platforms (Futu/moomoo, Tiger, Xueqiu, iOS zh-CN Stocks); (2) eliminates ambiguous Chinese period words across US overnight hours (`晚上9:00` vs `下午9:00` vs `凌晨3:55`); (3) saves `2–3` full-width CJK characters on tight `< 360dp` Fold Cover headers and `2×2` / `2×4` / `4×4` widget captions, preventing truncation!
- **Timezone label (Updated in v0.1.8 — see [round7-v018.md](round7-v018.md) §3)**: All US market times stay in **`America/New_York`**. In `en`, show `EST` / `EDT` (full headers & `As of` captions) or `ET` (chart axis & compact early-close widgets). In `zh-CN`, **never** rely on `java.time` pattern `z` for named market zones (which renders `GMT-05:00` / `GMT-04:00` under ICU `zh-CN`): map **`America/New_York`** and **`America/Toronto`** (both EST `-05:00` and EDT `-04:00`) to **`美东时间`** in full headers, Detail Line 3/4, List strips, and closed `LiveStatus` (`周日 22:48 美东时间`, `截至 周五 20:00 美东时间`), and **`美东`** in compact contexts (`1D` chart axis at all widths, scrub readout `成交 · 21:02 美东`, early-close widgets, TSX schedule). Map other built-in zones in `zh-CN` as `America/Chicago` → `美中时间` / `美中`, `Europe/London` → `伦敦时间` / `伦敦`, `Asia/Hong_Kong` → `香港时间` / `港时`, and `UTC` → `UTC`.

### 3.2 Complete Date & Time Format Matrix

| Context | `en` (`Locale.US`) Pattern & Example | `zh-CN` (`Locale.SIMPLIFIED_CHINESE`) Pattern & Example |
|---|---|---|
| **Stock List editorial date** *(local device date)* | `MMMM d` → **`December 6`** | `M月d日` → **`12月6日`** |
| **`4×4` Widget header date** *(active trade date)* | `MMM d` → **`Dec 7`** | `M月d日` → **`12月7日`** |
| **Trade date (full)** | `EEE MMM d` → **`Mon Dec 7`** | `M月d日 E` → **`12月7日 周一`** |
| **Wall-clock (full, Detail & List)** | `EEE h:mm a z` → **`Sun 10:48 PM EST`** | `E HH:mm` + `zoneLabel(full)` → **`周日 22:48 美东时间`** *(both EST `-05:00` & EDT `-04:00`; never `GMT-05:00`)* |
| **Wall-clock (compact & Widgets)** | `EEE h:mm a` → **`Sun 10:48 PM`** | `E HH:mm` → **`周日 22:48`** |
| **Time only (prose)** | `h:mm a` → **`9:00 PM`**, **`1:00 PM`** | `HH:mm` → **`21:00`**, **`13:00`** |
| **Live refresh timestamp (seconds)** | `h:mm:ss a` → **`9:41:05 PM`** | `HH:mm:ss` → **`21:41:05`** |
| **At close context (Detail)** | `At close · Fri Dec 4` | `收盘 · 12月4日 周五` |
| **Regular-close baseline (List & Widgets `4×4`/`2×4`/`2×2` W2)** | `Close · Fri Dec 4` *(W1 `< 155dp`: `Fri Dec 4`)* | `收盘 · 12月4日 周五` *(W1 `< 155dp`: `12/4 周五`)* |
| **Key Statistics session header** | `Regular session · Fri Dec 4` | `常规时段 · 12月4日 周五` |
| **Active extended trade-date + wall-clock (Full)** | `Mon Dec 7 trading day · Sun 10:48 PM EST` | `12月7日 周一交易日 · 周日 22:48 美东时间` |
| **Active extended trade-date + wall-clock (Compact `< 360dp`)** | `Mon Dec 7 trading day · Sun 10:48 PM` *(v0.1.8 unified — never `Mon Dec 7 day`)* | `12/7 周一交易日 · 周日 22:48` |
| **Reopen — same evening (`D_open == today`)** | `Paused · Tue Dec 8 trading day starts 9:00 PM tonight` | `休市暂停 · 12月8日 周二交易日 今晚 21:00 开盘` |
| **Reopen — later evening (`D_open > today`, Sun)** | `Mon Dec 7 trading day starts Sun 9:00 PM` | `12月7日 周一交易日 周日 21:00 开盘` |
| **Reopen — holiday weekend (full)** | `Holiday weekend · Tue Jan 19 trading day starts Mon Jan 18, 9:00 PM` | `节假日周末 · 1月19日 周二交易日 1月18日 周一 21:00 开盘` |
| **Reopen — compact (`< 360dp` / Widgets)** | `Starts 9 PM tonight` / `Starts Sun 9 PM` | `今晚 21:00 开盘` / `周日 21:00 开盘` |
| **Reopen — `2×2` ultra-compact** | `Paused · 9 PM` / `Closed · Sun 9p` | `暂停 · 21:00` / `休市 · 周日21:00` |
| **`1D` Chart X-Axis ticks (US 23/5)** | `9 PM`, `4 AM`, `9:30`, `4 PM`, `8 PM` + `ET` *(compact: `9p`, `4a`, `9:30`, `4p`, `8p`)* | `21:00`, `04:00`, `09:30`, `16:00`, `20:00` + `美东` *(compact `< 345dp`: `21`, `4`, `9:30`, `16`, `20` + `美东`)* |
| **Multi-day Chart X-Axis (`1W` / `1M` / `3M` / `1Y` / `5Y`)** | `1W`: `EEE` (`Mon`) · `1M`/`3M`: `MMM d` (`Nov 12`) · `1Y`: `MMM` (`Dec`) · `5Y`: `yyyy` (`2024`) | `1W`: `E` (`周一`) · `1M`/`3M`: `M/d` (`11/12`) · `1Y`: `M月` (`12月`) · `5Y`: `yyyy` (`2024`) |
| **OHLC Scrub Readout** | `Candle · 2:35 PM` / `Candle · Nov 12 2:30 PM` / `Sale · 9:02 PM ET` | `K线 · 14:35` / `K线 · 11月12日 14:30` / `成交 · 21:02 美东` |
| **Under-chart overnight freshness** | `Nasdaq last sale · through 9:02 PM` | `Nasdaq 逐笔成交 · 截至 21:02` |
| **Position / Split Full Date** | `MMM d, yyyy` → **`Jun 10, 2024`** | `yyyy年M月d日` → **`2024年6月10日`** |
| **Relative age (`age()`)** | `just now` / `5m ago` / `2h ago` / `3d ago` | `刚刚` / `5分钟前` / `2小时前` / `3天前` |

---

## 4. Complete User-Visible String Table (`en` & `zh-CN`)

Every user-visible string across the entire application—audited from all 24 Kotlin source files, `res/values/strings.xml`, and new v0.1.6 features (Language, Widget Refresh, Live Polling, and Positions). Placeholders use `%1$s`, `%2$s`, `%1$d`.

### 4.1 App Identity & Widget Providers (`res/values/strings.xml` + `values-zh-rCN/strings.xml`)

| Key | `en` | `zh-CN` | Surface / Source |
|---|---|---|---|
| `app_name` | `Market Viewer` | `Market Viewer` | Launcher icon (brand name retained) |
| `stocks` | `Stocks` | `股市` | Stock List title, `4×4` widget header, Detail back label |
| `refresh` | `Refresh` | `刷新` | Widget refresh icon contentDescription |
| `widget_small` | `Stocks 2×2` | `股市 2×2` | Widget picker (`SmallWidget`) |
| `widget_medium` | `Stocks 2×4` | `股市 2×4` | Widget picker (`MediumWidget`) |
| `widget_large` | `Stocks 4×4` | `股市 4×4` | Widget picker (`LargeWidget`) |

### 4.2 Stock List, Navigation, Overflow Menu & Empty / Offline States (`StockList.kt`, `MainActivity.kt`)

| Key | `en` | `zh-CN` | Surface / Source |
|---|---|---|---|
| `nav_back` | `Back` | `返回` | ContentDescription (`Overlays.kt`) |
| `nav_back_to` | `Back to %1$s` | `返回%1$s` | ContentDescription (`StockDetail.kt`) |
| `action_more` | `More` | `更多` | Overflow button contentDescription |
| `action_search` | `Search` | `搜索` | Search button contentDescription, Detail back origin |
| `menu_edit_watchlist` | `Edit Watchlist` | `编辑自选股` | Overflow menu |
| `menu_refresh_now` | ~~`Refresh Now`~~ | ~~`立即刷新`~~ | **Retired in v0.1.9** (§4.10) |
| `menu_settings` | `Settings` | `设置` | Overflow menu & Settings top bar |
| `action_delete` | `Delete` | `删除` | Swipe-to-delete reveal |
| `action_retry` | `Retry` | `重试` | Offline banner, News error, Detail error |
| `action_undo` | `Undo` | `撤销` | Removal snackbar |
| `action_cancel` | `Cancel` | `取消` | Search bar, dialogs, sheets |
| `action_done` | `Done` | `完成` | Edit Watchlist top-right pill |
| `action_restore` | `Restore` | `恢复` | Restore defaults dialog confirm |
| `list_capsules_prefix` | `Capsules: %1$s` | `涨跌幅基准：%1$s` | Stock List session strip line 2 |
| `list_error_load` | `Couldn’t load market data` | `无法加载行情数据` | Stock List error banner |
| `list_offline_age` | ~~`Offline · Showing quotes from %1$s`~~ | ~~`离线 · 显示 %1$s 的行情`~~ | **Retired in v0.1.9** → `list_stale_age` (§4.10) |
| `list_quote_unavailable_snack` | `%1$s: Quote currently unavailable from Yahoo Finance` | `%1$s：Yahoo Finance 暂未提供该行情` | Unavailable capsule tap snackbar |
| `list_removed_snack` | `Removed %1$s` | `已移除 %1$s` | Watchlist removal snackbar |
| `empty_watchlist_title` | `Your watchlist is empty` | `自选股列表为空` | Empty Stock List & Two-Pane right pane |
| `empty_watchlist_body` | `Search to add stocks or restore the default list.` | `搜索添加股票，或恢复默认自选股列表。` | Empty Watchlist subtitle |
| `empty_search_cta` | `Search Stocks` | `搜索股票` | Empty Watchlist CTA |
| `empty_restore_cta` | `Restore Defaults` | `恢复默认列表` | Empty Watchlist CTA |
| `restore_dialog_title` | `Restore default 11 tickers?` | `恢复默认的 11 只股票？` | Restore confirmation dialog |
| `restore_dialog_body` | `Your current list order will be replaced.` | `您当前的自选股列表和排序将被替换。` | Restore confirmation dialog |
| `age_just_now` | `just now` | `刚刚` | `age()` |
| `age_minutes` | `%1$dm ago` | `%1$d分钟前` | `age()` |
| `age_hours` | `%1$dh ago` | `%1$d小时前` | `age()` |
| `age_days` | `%1$dd ago` | `%1$d天前` | `age()` |
| `a11y_stock_row_unavailable` | `quote unavailable` | `暂无行情` | TalkBack stock row |

### 4.3 Edit Watchlist (`EditWatchlist.kt`)

| Key | `en` | `zh-CN` | Surface / Source |
|---|---|---|---|
| `edit_title` | `Edit Watchlist` | `编辑自选股` | Edit mode top bar |
| `edit_subtitle` | `Drag to reorder · Tap − to remove` | `拖动调整顺序 · 点击 − 移除` | Edit mode top bar |
| `edit_restore_default` | `Restore Default List` | `恢复默认列表` | Edit mode footer button |
| `a11y_move_up` | `Move up` | `上移` | TalkBack custom action |
| `a11y_move_down` | `Move down` | `下移` | TalkBack custom action |
| `a11y_move_to_top` | `Move to top` | `移至顶部` | TalkBack custom action |
| `a11y_remove_symbol` | `Remove %1$s` | `移除 %1$s` | TalkBack remove button |
| `a11y_reorder_symbol` | `Reorder %1$s` | `调整 %1$s 顺序` | TalkBack drag handle |

### 4.4 Search & Add Ticker (`Overlays.kt`)

| Key | `en` | `zh-CN` | Surface / Source |
|---|---|---|---|
| `search_placeholder` | `Search symbols or companies` | `搜索代码或公司名称` | Search input placeholder & a11y |
| `search_clear` | `Clear search` | `清除搜索` | Clear `×` contentDescription |
| `search_section_yahoo` | `YAHOO FINANCE RESULTS` | `YAHOO FINANCE 搜索结果` | Search results header |
| `search_section_suggested_all` | `SUGGESTED TICKERS` | `热门标的` | Empty query header |
| `search_section_suggested` | `SUGGESTED` | `推荐标的` | Non-empty query header |
| `search_unavailable_retry` | `Search unavailable · Retry` | `搜索暂不可用 · 重试` | Search failure row |
| `search_no_matches` | `No matching symbols` | `未找到匹配的代码` | Empty search result |
| `search_add_anyway` | `Add "%1$s" anyway` | `仍然添加“%1$s”` | Manual custom symbol row |
| `search_manual_desc` | `No Yahoo Finance quote found — will display placeholder state` | `未找到 Yahoo Finance 行情，将以占位状态显示` | Manual custom symbol subtitle |
| `search_added_badge` | `Added` | `已添加` | Already-in-watchlist pill |
| `search_added_snack` | `Added %1$s to your watchlist` | `已将 %1$s 添加到自选股` | Add snackbar |
| `search_added_view` | `View` | `查看` | Add snackbar action |
| `search_unlisted_bold` | `Unlisted symbol?` | `未上市或未收录代码？` | Bottom info card bold prefix |
| `search_unlisted_body` | ` Type any ticker (e.g. %1$s) to add it manually—symbols without Yahoo quotes display a clean placeholder state.` | ` 输入任意代码（例如 %1$s）即可手动添加——暂无 Yahoo 行情的标的将以简洁占位状态展示。` | Bottom info card body |
| `a11y_add_symbol` | `Add %1$s to watchlist` | `将 %1$s 添加到自选股` | `+` button contentDescription |
| `a11y_remove_watchlist` | `Remove %1$s from watchlist` | `将 %1$s 移出自选股` | Watchlist pill contentDescription |

### 4.5 Settings — Widget Refresh, Colors, Theme & Language (`Overlays.kt`, `Models.kt`)

| Key | `en` | `zh-CN` | Surface / Source |
|---|---|---|---|
| `settings_section_widget_refresh` | `WIDGET REFRESH` | `小组件刷新` | Section header (replaces `REFRESH INTERVAL`) |
| `settings_widget_refresh_row` | `Widget refresh interval` | `小组件刷新频率` | Dropdown trigger row label |
| `interval_1m` | `1 minute` | `1 分钟` | Dropdown menu item |
| `interval_5m` | `5 minutes` | `5 分钟` | Dropdown menu item |
| `interval_15m` | `15 minutes` | `15 分钟` | Dropdown menu item |
| `interval_30m` | `30 minutes` | `30 分钟` | Dropdown menu item |
| `interval_1h` | `1 hour` | `1 小时` | Dropdown menu item |
| `interval_manual` | `Manual only` | `仅手动刷新` | Dropdown menu item |
| `interval_hint_scheduled` | `Active hours · 5m overnight` | `交易时段 · 夜盘 5 分钟` | Menu item hint (1m / 5m) |
| `interval_hint_default` | `Default` | `默认` | Menu item hint (15m) |
| `interval_hint_manual` | `Tap widget to refresh` | `点击小组件刷新` | Menu item hint (Manual) |
| `settings_widget_refresh_footer` | `In-app quotes update live while open. This interval controls home-screen widgets only. 1- and 5-minute alarms follow trading hours (5 min overnight) and may be deferred by Android Doze.` | `应用打开时行情将实时自动更新；此频率仅控制桌面小组件的后台刷新。1 分钟与 5 分钟闹钟仅在交易时段运行（夜盘为 5 分钟），并可能受 Android 省电模式延迟。` | Widget refresh footer |
| `settings_section_colors` | `COLORS` | `颜色` | Section header |
| `settings_invert_title` | `Invert Gain / Loss Colors` | `涨跌颜色反转` | Toggle row title |
| `settings_invert_subtitle` | `Show gains in red and losses in green` | `红涨绿跌显示` | Toggle row subtitle |
| `settings_section_display` | `DISPLAY & LANGUAGE` | `显示与语言` | Section header (v0.1.7 grouped card) |
| `settings_theme_row` | `Theme` | `外观主题` | Theme dropdown trigger row label (v0.1.7) |
| `settings_language_row` | `Language` | `语言` | Language dropdown trigger row label (v0.1.7) |
| `settings_section_theme` | `THEME` | `外观主题` | Legacy v0.1.6 section header (superseded by `settings_section_display`) |
| `theme_light` | `Light` | `浅色` | Theme dropdown option |
| `theme_dark` | `Dark` | `深色` | Theme dropdown option |
| `theme_system` | `Follow System` | `跟随系统` | Theme dropdown option |
| `settings_section_language` | `LANGUAGE` | `语言` | Legacy v0.1.6 section header (superseded by `settings_section_display`) |
| `lang_system` | `Follow System` | `跟随系统` | Language dropdown option (Default) |
| `lang_en` | `English` | `English` | Language dropdown option (autonym) |
| `lang_zh` | `简体中文` | `简体中文` | Language dropdown option (autonym) |
| `settings_global_footer` | `All settings apply immediately to both the app and your home-screen widgets.` | `所有设置将立即同步生效于应用与桌面小组件。` | Bottom centered footer |

### 4.6 Stock Detail, Charts, Live Indicator & Key Statistics (`StockDetail.kt`, `DayChart.kt`, `CandleChart.kt`, `ChartHistory.kt`)

| Key | `en` | `zh-CN` | Surface / Source |
|---|---|---|---|
| `detail_watchlist_pill` | `Watchlist` | `自选股` | Top-right pill (`+ Watchlist` / `✓ Watchlist`) |
| `detail_added_snack` | `Added %1$s to watchlist` | `已将 %1$s 添加到自选股` | Snackbar |
| `detail_removed_snack` | `Removed %1$s from watchlist` | `已将 %1$s 移出自选股` | Snackbar |
| `detail_schedule_prefix` | `Schedule: %1$s` | `交易时段：%1$s` | Header metadata line |
| `venue_us_235` | `US 23/5 · %1$s` | `美股 23/5 · %1$s` | Resolved US schedule (`Nasdaq` / `NYSE Arca`) |
| `venue_crypto` | `Crypto · 24/7` | `加密货币 · 7×24 小时` | Resolved crypto schedule |
| `venue_tsx` | `TSX · 9:30 AM–4:00 PM ET` | `TSX · 美东 09:30–16:00` | Resolved Toronto schedule |
| `venue_cme` | `CME Globex · equity index` | `CME Globex · 股指期货` | Resolved CME schedule |
| `venue_provider_suffix` | `%1$s · exchange periods` | `%1$s · 交易所时段` | Fallback schedule |
| `venue_exchange_generic` | `Exchange` | `交易所` | Fallback venue name |
| `detail_quote_unavailable` | `Quote unavailable` | `暂无行情` | Unavailable delta line |
| `range_1d` / `1w` / `1m` / `3m` / `1y` / `5y` | `1D` / `1W` / `1M` / `3M` / `1Y` / `5Y` | `1日` / `1周` / `1月` / `3月` / `1年` / `5年` | Range selector chips |
| `ctx_today` | `Today` | `今日` | `1D` regular-hours context |
| `ctx_at_close` | `At close · %1$s` | `收盘 · %1$s` | `1D` outside regular hours |
| `ctx_past_week` | `Past Week` | `近 1 周` | `1W` range context |
| `ctx_past_month` | `Past Month` | `近 1 月` | `1M` range context |
| `ctx_past_3m` | `Past 3 Months` | `近 3 个月` | `3M` range context |
| `ctx_past_year` | `Past Year` | `近 1 年` | `1Y` range context |
| `ctx_past_5y` | `Past 5 Years` | `近 5 年` | `5Y` range context |
| `chart_request_failed` | `Chart request failed · Retry` | `图表加载失败 · 重试` | Inline retry button |
| `chart_unavailable_title` | `Chart Data Unavailable` | `暂无图表数据` | Missing chart panel |
| `chart_unavailable_body` | `Yahoo Finance does not provide market quotes or candlestick history for %1$s.` | `Yahoo Finance 暂未提供 %1$s 的行情或 K 线历史数据。` | Missing chart body |
| `chart_error_title` | `Couldn’t load chart data` | `无法加载图表数据` | Failed chart panel |
| `chart_closed_title` | `Market closed` | `市场已休市` | Empty 1D panel |
| `chart_closed_body` | `No intraday candles yet. Switch to 1W or 1M to view recent sessions.` | `暂无当日分时 K 线。可切换至 1周 或 1月 查看近期走势。` | Empty 1D body |
| `chart_view_1w` | `View 1W` | `查看 1周` | Empty chart CTA |
| `chart_switch_1m` | `Switch to 1M` | `切换至 1月` | Empty chart CTA |
| `chart_no_data_range` | `No candlestick data for %1$s` | `暂无 %1$s K 线数据` | Empty multi-day chart |
| `chart_zone_overnight` | `OVERNIGHT` (`NIGHT` `< 58dp`) | `夜盘` | `1D` zone micro-label |
| `chart_zone_pre` | `PRE` | `盘前` | `1D` zone micro-label |
| `chart_zone_regular` | `REGULAR` | `盘中` | `1D` zone micro-label |
| `chart_zone_post` | `POST` | `盘后` | `1D` zone micro-label |
| `chart_legend_overnight` | `Overnight` (`Night` compact) | `夜盘` | Under-chart legend |
| `chart_legend_pre` | `Pre` | `盘前` | Under-chart legend |
| `chart_legend_post` | `Post` | `盘后` | Under-chart legend |
| `chart_vol` | `VOL` | `成交量` | Volume pane corner label |
| `chart_ohlc_fmt` | `O %1$s  H %2$s  L %3$s  C %4$s` | `开 %1$s  高 %2$s  低 %3$s  收 %4$s` | OHLC readout strip |
| `chart_last_sale` | `Last %1$s` | `成交 %1$s` | Overnight scrub readout |
| `chart_readout_candle` | `Candle · %1$s` | `K线 · %1$s` | Candle scrub timestamp |
| `chart_readout_sale` | `Sale · %1$s ET` | `成交 · %1$s 美东` | Overnight sale scrub |
| `chart_hint_no_prints_active` | `No chart prints yet` | `暂无逐笔成交` | Overnight empty corner hint |
| `chart_hint_no_prints_done` | `No overnight prints` | `无夜盘成交` | Completed day corner hint |
| `chart_cap_loading_overnight` | `Loading overnight prints…` | `正在加载夜盘成交…` | Under-chart caption |
| `chart_cap_nasdaq_through` | `Nasdaq last sale · through %1$s` | `Nasdaq 逐笔成交 · 截至 %1$s` | Under-chart caption |
| `chart_cap_no_overnight` | `No overnight chart data yet` | `暂无夜盘图表数据` | Under-chart caption |
| `chart_cap_pause` | `8–9 PM pause` | `20:00–21:00 休市暂停` | Under-chart caption |
| `chart_cap_holiday` | `%1$s · US markets closed` | `%1$s · 美股休市` | Under-chart caption |
| `chart_cap_weekend` | `Weekend · US markets closed` | `周末 · 美股休市` | Under-chart caption |
| `chart_cap_nasdaq_yahoo` | `Nasdaq overnight · Yahoo candles` | `Nasdaq 夜盘 · Yahoo K线` | Under-chart caption |
| `chart_cap_yahoo_no_nasdaq` | `Yahoo candles · No Nasdaq prints` | `Yahoo K线 · 无 Nasdaq 逐笔` | Under-chart caption |
| `chart_cap_yahoo_intraday` | `Yahoo intraday candles` | `Yahoo 日内 K线` | Under-chart caption |
| `stats_header` | `KEY STATISTICS` | `核心指标` | Key Statistics title |
| `stats_header_compact` | `STATS` | `核心指标` | Narrow `< 345dp` title |
| `stats_regular_session` | `Regular session · %1$s` | `常规时段 · %1$s` | Stats session subtitle |
| `stats_unavailable` | `Session stats unavailable` | `暂无时段统计` | Missing stats subtitle |
| `stats_first_bar_open` | `Open from first regular bar` | `开盘价取自首根常规 K 线` | Fallback open note |
| `stat_open` | `Open` | `今开` | Key Statistics |
| `stat_prev_close` | `Prev Close` | `昨收` | Key Statistics |
| `stat_day_high` | `Day High` | `最高` | Key Statistics |
| `stat_day_low` | `Day Low` | `最低` | Key Statistics |
| `stat_52w_high` | `52W High` | `52周最高` | Key Statistics |
| `stat_52w_low` | `52W Low` | `52周最低` | Key Statistics |
| `stat_volume` | `Volume` | `成交量` | Key Statistics |
| `stat_close` | `Close` | `收盘` | Key Statistics |
| `stat_exchange` | `Exchange` | `交易所` | Key Statistics |
| `a11y_stat_unavailable` | `%1$s unavailable` | `%1$s暂无数据` | Shimmer placeholder a11y |
| `detail_footer_pull` | `%1$s · Pull to refresh` | `%1$s · 下拉刷新` | Footer when closed/manual |
| `live_updated` | `Live · Updated %1$s` | `实时 · 更新于 %1$s` | Foreground live indicator |
| `live_updating` | `Updating…` | `更新中…` | Slow foreground poll (`> 1200ms`) |
| `live_as_of` | `As of %1$s` | `截至 %1$s` | Closed-market freshness (`%1$s` uses `美东时间` in `zh-CN`) |
| `live_delayed_retry` | `Delayed · Retrying` | `行情延迟 · 重试中` | Backoff / 429 indicator |

### 4.7 Sessions, Holidays & Widgets (`MarketSchedule.kt`, `TradingCalendar.kt`, `SessionDisplay.kt`, `StockWidget.kt`)

| Key | `en` | `zh-CN` | Surface / Source |
|---|---|---|---|
| `session_overnight` | `Overnight` | `夜盘` | Session chip, list sub-row, widget |
| `session_overnight_short` | `Night` | `夜盘` | Compact widget |
| `session_pre_market` | `Pre-Market` | `盘前` | Session chip, list sub-row |
| `session_pre_short` | `Pre` | `盘前` | Compact widget |
| `session_regular` | `Regular` | `盘中` | Session label |
| `session_after_hours` | `After Hours` | `盘后` | Session chip, list sub-row |
| `session_post_short` | `Post` | `盘后` | Compact widget |
| `session_paused` | `Paused` | `休市暂停` | Session chip / widget (`暂停` in `2×2`) |
| `session_closed` | `Market closed` | `已休市` | Detail & List chip |
| `session_closed_short` | `Closed` | `休市` | Widget tag & footer |
| `session_holiday` | `Holiday` | `节假日` | Closed reason / widget |
| `session_holiday_weekend` | `Holiday weekend` | `节假日周末` | Reopen prefix |
| `session_weekend` | `Weekend` | `周末` | Closed reason |
| `session_no_overnight_trades` | `No overnight trades yet` | `暂无夜盘成交` | Detail header |
| `session_awaiting_quote` | `Awaiting quote` | `等待报价` | Detail header, List Pre/Post waiting row, `2×4`/`4×4` `W4` waiting subtitle (v0.1.8) |
| `session_awaiting_short` | `Awaiting` | `等待报价` | Compact `2×4`/`4×4` `W3` (`240–289dp`) waiting subtitle (v0.1.8) |
| `tz_us_eastern_full` | *(uses `EST`/`EDT` via `z`)* | `美东时间` | `America/New_York` & `America/Toronto` full wall-clock label in `zh-CN` (v0.1.8) |
| `tz_us_eastern_short` | `ET` | `美东` | `1D` chart axis, scrub readout, compact early-close widgets (v0.1.8) |
| `tz_us_central_full` | *(uses `CST`/`CDT` via `z`)* | `美中时间` | `America/Chicago` full wall-clock label in `zh-CN` (v0.1.8) |
| `tz_us_central_short` | `CT` | `美中` | `America/Chicago` `1D` chart axis in `zh-CN` (v0.1.8) |
| `tz_uk_london_full` | *(uses `GMT`/`BST` via `z`)* | `伦敦时间` | `Europe/London` full wall-clock label in `zh-CN` (v0.1.8) |
| `tz_uk_london_short` | `GMT` / `BST` | `伦敦` | `Europe/London` `1D` chart axis in `zh-CN` (v0.1.8) |
| `tz_hk_full` | `HKT` | `香港时间` | `Asia/Hong_Kong` full wall-clock label in `zh-CN` (v0.1.8) |
| `tz_hk_short` | `HKT` | `港时` | `Asia/Hong_Kong` `1D` chart axis in `zh-CN` (v0.1.8) |
| `session_early_close` | `Early close %1$s` | `提前收盘 %1$s` | Early-close chip |
| `session_early_close_short` | `Early close` | `提前收盘` | `2×2` widget footer |
| `session_early_close_detail` | `Closes %1$s · Post ends %2$s` | `%1$s 收盘 · 盘后至 %2$s` | Detail early-close line |
| `session_early_close_widget_4x4` | `Early close · Regular ends %1$s` | `提前收盘 · 常规时段至 %1$s` | `4×4` widget footer |
| `session_ends` | `Ends %1$s` | `%1$s 结束` | After-hours early close suffix |
| `session_next_open_unavailable` | `Next open unavailable` | `下次开盘时间未知` | Fallback reopen string |
| `widget_footer_updated` | `Updated %1$s · Tap to refresh ↻` | `更新于 %1$s · 点击刷新 ↻` | `2×4` scrollable footer |
| `widget_footer_closed` | `Closed · %1$s ↻` | `已休市 · %1$s ↻` | Closed scrollable footer |
| `holiday_new_year` | `New Year's Day` | `元旦` | `TradingCalendar.kt` |
| `holiday_mlk` | `MLK Day` | `马丁·路德·金纪念日` | US holiday |
| `holiday_presidents` | `Presidents' Day` | `总统日` | US holiday |
| `holiday_good_friday` | `Good Friday` | `耶稣受难日` | US/CA/UK holiday |
| `holiday_memorial` | `Memorial Day` | `阵亡将士纪念日` | US holiday |
| `holiday_juneteenth` | `Juneteenth` | `六月节` | US holiday |
| `holiday_independence` | `Independence Day` | `美国独立日` | US holiday |
| `holiday_labor` | `Labor Day` | `美国劳工节` | US holiday |
| `holiday_thanksgiving` | `Thanksgiving` | `感恩节` | US/CA holiday |
| `holiday_christmas` | `Christmas` | `圣诞节` | US/CA/UK holiday |
| `holiday_boxing` | `Boxing Day` | `节礼日` | CA/UK holiday |
| `holiday_family` | `Family Day` | `家庭日` | CA holiday |
| `holiday_victoria` | `Victoria Day` | `维多利亚日` | CA holiday |
| `holiday_canada` | `Canada Day` | `加拿大国庆日` | CA holiday |
| `holiday_civic` | `Civic Holiday` | `公民假日` | CA holiday |
| `holiday_labour` | `Labour Day` | `劳工节` | CA holiday |
| `holiday_easter_monday` | `Easter Monday` | `复活节星期一` | UK holiday |
| `holiday_early_may` | `Early May bank holiday` | `五月初银行假日` | UK holiday |
| `holiday_spring_bank` | `Spring bank holiday` | `春季银行假日` | UK holiday |
| `holiday_summer_bank` | `Summer bank holiday` | `夏季银行假日` | UK holiday |
| `holiday_hk_public` | `Hong Kong public holiday` | `香港公众假期` | HKEX holiday |

### 4.8 Business News (`BusinessNews.kt`)

| Key | `en` | `zh-CN` | Surface / Source |
|---|---|---|---|
| `news_title` | `Business News` | `财经新闻` | Docked bar & expanded sheet title |
| `news_from_yahoo` | `From Yahoo Finance` | `来自 Yahoo Finance` | Subtitle |
| `news_filter_all` | `All` | `全部` | Filter chip |
| `news_close` | `Close news` | `关闭新闻` | Close button contentDescription |
| `news_unable_load` | `Unable to load Business News` | `无法加载财经新闻` | Empty error row |
| `news_showing_saved` | `Showing saved news` | `显示已缓存新闻` | Offline saved news row |
| `news_no_browser` | `No browser app found` | `未找到浏览器应用` | Snackbar |
| `news_copy_link` | `Copy Link` | `复制链接` | Snackbar action |
| `news_footer_hint` | `Tap any headline to open it in your browser` | `点击任意标题在浏览器中打开` | Sheet bottom footer (v0.1.9; News panel hidden, see [round8-v019.md](round8-v019.md) §3, §9) |

### 4.9 Positions & Split Adjustments (v0.1.6 — see [positions.md](positions.md))

| Key | `en` | `zh-CN` | Surface / Source |
|---|---|---|---|
| `pos_section_title` | `MY POSITION` | `我的持仓` | Detail position card header |
| `pos_add_cta` | `Add position` | `添加持仓` | Empty state row on Detail |
| `pos_add_subtitle` | `Track cost basis, day P&L, and unrealized return` | `记录持仓成本、当日盈亏与浮动盈亏` | Empty state helper |
| `pos_edit` | `Edit` | `编辑` | Position card header action |
| `pos_save` | `Save Position` | `保存持仓` | Entry sheet primary CTA |
| `pos_remove` | `Remove Position` | `清除持仓` | Edit sheet destructive action |
| `pos_sheet_add_title` | `Add Position · %1$s` | `添加持仓 · %1$s` | Modal sheet title |
| `pos_sheet_edit_title` | `Edit Position · %1$s` | `编辑持仓 · %1$s` | Modal sheet title |
| `pos_current_price` | `Current price: %1$s` | `当前价格：%1$s` | Sheet reference chip |
| `pos_field_shares` | `Shares` | `持仓数量（股）` | Input label |
| `pos_field_shares_hint` | `e.g. 100 or 12.5` | `例如 100 或 12.5` | Input placeholder |
| `pos_field_avg_cost` | `Average Cost` | `平均成本` | Input label |
| `pos_field_avg_cost_hint` | `Cost per share` | `每股成本价` | Input placeholder |
| `pos_field_total_cost` | `Total Cost` | `持仓总成本` | Derived read-only summary |
| `pos_field_entry_date` | `Acquired Date (Optional)` | `购入日期（选填）` | Date field label |
| `pos_field_entry_date_today` | `Today` | `今天` | Quick preset chip |
| `pos_field_entry_date_helper` | `Used to auto-adjust shares and cost for stock splits after this date.` | `用于自动按该日期之后的拆股或合股调整数量与成本。` | Helper caption (removed in 8g) |
| `pos_err_shares` | `Enter a quantity greater than 0` | `请输入大于 0 的持仓数量` | Validation error |
| `pos_err_avg_cost` | `Enter a valid cost of 0 or more` | `请输入大于或等于 0 的有效成本` | Validation error |
| `pos_err_future_date` | `Acquired date cannot be in the future` | `购入日期不能晚于今天` | Validation error |
| `pos_metric_market_value` | `Market Value` | `持仓市值` | Position card primary metric |
| `pos_metric_day_pnl` | `Day P&L` | `当日盈亏` | Position card left P&L |
| `pos_metric_unrealized_pnl` | `Unrealized P&L` | `浮动盈亏` | Position card right P&L |
| `pos_metric_shares_avg` | `%1$s shares · Avg %2$s` | `%1$s 股 · 均价 %2$s` | Position card subline |
| `pos_metric_cost_since` | `Cost %1$s · Since %2$s` | `成本 %1$s · %2$s 购入` | Position card meta |
| `pos_basis_extended` | `Incl. %1$s` | `含%1$s报价` | Extended-hours price basis badge |
| `pos_basis_today_entry` | `Day P&L vs. cost (opened today)` | `当日购入，按成本计算当日盈亏` | Same-day entry footnote |
| `pos_row_shares_short` | `%1$s sh` | `%1$s股` | Watchlist row position sub-line |
| `pos_split_forward` | `Adjusted for %1$s-for-%2$s split on %3$s` | `已按 %3$s %2$s拆%1$s 调整` | Split adjustment banner |
| `pos_split_reverse` | `Adjusted for %1$s-for-%2$s reverse split on %3$s` | `已按 %3$s %2$s合%1$s 调整` | Reverse split banner |
| `pos_split_history_title` | `Split adjustments` | `拆股调整记录` | Expanded banner / Edit sheet |
| `pos_split_history_item` | `%1$s (%2$s): %3$s @ %4$s → %5$s @ %6$s` | `%1$s（%2$s）：%3$s 股 @ %4$s → %5$s 股 @ %6$s` | Split history entry |
| `pos_split_dismiss` | `Dismiss` | `知道了` | Banner dismiss action |
| `pos_remove_dialog_title` | `Remove %1$s position?` | `清除 %1$s 持仓？` | Clear confirmation dialog |
| `pos_remove_dialog_body` | `Your saved shares and average cost for %1$s will be deleted. %1$s will stay in your watchlist.` | `将删除 %1$s 已保存的持仓数量与平均成本，%1$s 仍会保留在自选股列表中。` | Clear confirmation body |
| `pos_remove_confirm` | `Remove` | `清除` | Clear confirm button |
| `pos_saved_snack` | `Saved %1$s position` | `已保存 %1$s 持仓` | Snackbar |
| `pos_removed_snack` | `Removed %1$s position` | `已清除 %1$s 持仓` | Snackbar |

### 4.10 v0.1.9 Additions, Changes & Retirements (see [round8-v019.md](round8-v019.md) §10)

| Key | `en` | `zh-CN` | Surface / Source |
|---|---|---|---|
| `menu_edit_positions` | `Edit Positions` | `编辑持仓` | Overflow menu item 3 |
| `positions_title` | `Positions` | `持仓` | Positions page title |
| `positions_section_held` | `HELD · %1$d` | `持仓 · %1$d` | Section eyebrow |
| `positions_section_unheld` | `WATCHLIST · NO POSITION` | `自选股 · 无持仓` | Section eyebrow |
| `positions_row_summary` | `%1$s sh · Avg %2$s` | `%1$s 股 · 均价 %2$s` | Held row line 2 |
| `positions_row_cost` | `Cost %1$s` | `成本 %1$s` | Held row trailing |
| `positions_not_in_watchlist` | `Not in watchlist` | `未在自选股` | Pill |
| `positions_watch` | `+ Watch` | `+ 自选` | Add held symbol back to watchlist |
| `positions_add` | `+ Add` | `+ 添加` | Add position |
| `positions_empty` | `No positions yet` | `暂无持仓` | Empty state |
| `list_removed_kept_snack` | `Removed %1$s · position kept` | `已移除 %1$s · 持仓已保留` | Watchlist removal of a held ticker |
| `list_stale_age` | `Quotes may be out of date · Updated %1$s` | `行情可能已过时 · 更新于%1$s` | Yellow banner (age ≥ 2 h only) |
| `a11y_refresh` | `Refresh` | `刷新` | List header accessibility action |
| `pos_remove_short` | `Remove` | `移除` | Position form sticky footer |
| `chart_day_today` | `Today` | `今日` | 1D page indicator, page 0 |
| `chart_vs_close` | `vs %1$s close %2$s` | `较 %1$s 收盘 %2$s` | Prior-day readout |
| `chart_no_overnight` | `No overnight data` | `无夜盘数据` | Prior-day overnight band |
| `chart_now` | `Now` | `现价` | Prior-day current-price line label |
| `chart_page_earlier` | `Earlier trading day` | `更早交易日` | `‹` button / a11y action |
| `chart_page_later` | `Later trading day` | `较晚交易日` | `›` button / a11y action |
| `chart_page_a11y` | `%1$s, page %2$d of %3$d` | `%1$s，第 %2$d 页，共 %3$d 页` | Pager semantics |
| `widget_session_awaiting_inline` | `Awaiting` | `等待报价` | Widget L0 pre-market waiting |

Retired: `menu_refresh_now`, `list_offline_age`. P&L keys (`menu_pnl`, `pnl_*`) are in [pnl.md](pnl.md) §10.

**Narrow header zone line (N1)**: In compact headers (sidebar `< 360dp` or font scale `>= 1.2`), the wall clock moves to its own second line and always carries the zone: `Sun 10:48 PM EST` / `EDT` (en) and `周日 22:48 美东时间` (zh-CN). It falls back to `ET` / `美东` only if a measurement overflows. No new keys; it uses `timeLabel(…, "EEE h:mm a z")`.

---

## 5. CJK Typography & Layout Ergonomics

- **Font stack**: Use system `FontFamily.SansSerif` on Android (resolves cleanly to Noto Sans CJK SC on Pixel/Samsung One UI). Do **not** bundle heavy CJK font files in the APK.
- **Letter spacing**: Set `letterSpacing = 0.sp` on CJK section headers (`语言`, `颜色`, `核心指标`) where English uses `+0.4sp` uppercase tracking.
- **Line height & clipping safety**: CJK glyphs have fuller vertical ink boxes than Latin lowercase. Keep `lineHeight >= fontSize × 1.25` in Compose (`Label()`) and `includeFontPadding = false` with tested `dp` margins in `RemoteViews` widget rows (`33–37dp`).
- **Compact `2×2` & Fold Cover checks**: Verify `夜盘`, `盘前`, `盘后`, `收盘 · 12月4日 周五`, and `12/4 周五` never clip or wrap inside `132dp` (`W1`) widgets or `345dp` Fold Cover screens at `1.2×` font scale.

The app stores the language in the existing DataStore settings record. It creates a configuration context with the resolved locale for Compose and for each widget frame and row. The widget adapter URI includes the resolved language tag. Locale changes preserve the current activity and its navigation state.
