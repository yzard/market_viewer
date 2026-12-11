# Market Viewer 0.1.9 — Round 8l Business News Sheet Per-Stock News Manifest

Implementation commit `4599fdf` follows round 8l design `a18a0f5` (`docs/design/round8l-news-sheet-symbol-news.md`) on base `a9cb935` (round 8k). Version remains `0.1.9` (`versionCode = 10`).

All captures were produced on the API 35 Pixel 6 Docker emulator (`America/New_York`, 420 dpi, Dark theme, airplane mode, deterministic fixture via `FixtureApplication.testSource` — never touching real holdings or real app data). `before` shots were captured from a throwaway `git worktree` at `a9cb935` (removed afterwards); `after` shots were captured from `4599fdf`.

- **Total screenshots in repo:** `36` PNGs (`14` before + `22` after).
- **Side-by-side NVDA comparisons (in `~/market_viewer_notes/v0.1.9-news-sheet/shots/`):** `6` PNGs (`news-sheet-compare-{cover,inner-portrait,inner-landscape}-{zh,en}.png`, each `< 300 KB`).
- **Note on `loading` shots:** Captures run with `animator_duration_scale = 0`, where pre-existing `LoadingBar` renders its static base tone (`0xff1c1c1e`) matching dark `p.surface`; with animators enabled on a real device, the shimmer sweep (`0xff2c2c2e`) animates over `p.surface`.

## Screenshots (36 PNGs — one line per shot)

| # | File | Bytes | Pixels | Phase | Viewport (dp) | View | Lang | Notes |
|---:|---|---:|---|---|---|---|---|---|
| 1 | [news-sheet-after-cover-all-en.png](news-sheet-after-cover-all-en.png) | 141,322 | 720x1752 | after | `cover` (345x840) | `all` | en | All market headlines (unchanged) |
| 2 | [news-sheet-after-cover-all-zh.png](news-sheet-after-cover-all-zh.png) | 137,561 | 720x1752 | after | `cover` (345x840) | `all` | zh | All market headlines (unchanged) |
| 3 | [news-sheet-after-cover-amd-rss-en.png](news-sheet-after-cover-amd-rss-en.png) | 158,918 | 720x1752 | after | `cover` (345x840) | `amd-rss` | en | AMD selected (untagged Yahoo Finance RSS fallback rows, chip absent before) |
| 4 | [news-sheet-after-cover-amd-rss-zh.png](news-sheet-after-cover-amd-rss-zh.png) | 154,648 | 720x1752 | after | `cover` (345x840) | `amd-rss` | zh | AMD selected (untagged Yahoo Finance RSS fallback rows, chip absent before) |
| 5 | [news-sheet-after-cover-empty-en.png](news-sheet-after-cover-empty-en.png) | 75,222 | 720x1752 | after | `cover` (345x840) | `empty` | en | QQQ selected (empty per-symbol list: detail_news_empty) |
| 6 | [news-sheet-after-cover-empty-zh.png](news-sheet-after-cover-empty-zh.png) | 71,724 | 720x1752 | after | `cover` (345x840) | `empty` | zh | QQQ selected (empty per-symbol list: detail_news_empty) |
| 7 | [news-sheet-after-cover-failed-en.png](news-sheet-after-cover-failed-en.png) | 78,643 | 720x1752 | after | `cover` (345x840) | `failed` | en | VOO selected on IOException (failure banner: news_unable_load + Retry) |
| 8 | [news-sheet-after-cover-failed-zh.png](news-sheet-after-cover-failed-zh.png) | 73,575 | 720x1752 | after | `cover` (345x840) | `failed` | zh | VOO selected on IOException (failure banner: news_unable_load + Retry) |
| 9 | [news-sheet-after-cover-loading-en.png](news-sheet-after-cover-loading-en.png) | 68,156 | 720x1752 | after | `cover` (345x840) | `loading` | en | MSFT selected while gated (in-flight loading skeleton state) |
| 10 | [news-sheet-after-cover-loading-zh.png](news-sheet-after-cover-loading-zh.png) | 64,083 | 720x1752 | after | `cover` (345x840) | `loading` | zh | MSFT selected while gated (in-flight loading skeleton state) |
| 11 | [news-sheet-after-cover-nvda-en.png](news-sheet-after-cover-nvda-en.png) | 207,424 | 720x1752 | after | `cover` (345x840) | `nvda` | en | NVDA selected (1 filtered market item before; 8 per-symbol items after) |
| 12 | [news-sheet-after-cover-nvda-zh.png](news-sheet-after-cover-nvda-zh.png) | 204,116 | 720x1752 | after | `cover` (345x840) | `nvda` | zh | NVDA selected (1 filtered market item before; 8 per-symbol items after) |
| 13 | [news-sheet-after-inner-landscape-all-en.png](news-sheet-after-inner-landscape-all-en.png) | 120,557 | 1280x977 | after | `inner-landscape` (1100x840) | `all` | en | All market headlines (unchanged) |
| 14 | [news-sheet-after-inner-landscape-all-zh.png](news-sheet-after-inner-landscape-all-zh.png) | 117,953 | 1280x977 | after | `inner-landscape` (1100x840) | `all` | zh | All market headlines (unchanged) |
| 15 | [news-sheet-after-inner-landscape-nvda-en.png](news-sheet-after-inner-landscape-nvda-en.png) | 160,371 | 1280x977 | after | `inner-landscape` (1100x840) | `nvda` | en | NVDA selected (1 filtered market item before; 8 per-symbol items after) |
| 16 | [news-sheet-after-inner-landscape-nvda-zh.png](news-sheet-after-inner-landscape-nvda-zh.png) | 158,267 | 1280x977 | after | `inner-landscape` (1100x840) | `nvda` | zh | NVDA selected (1 filtered market item before; 8 per-symbol items after) |
| 17 | [news-sheet-after-inner-portrait-all-en.png](news-sheet-after-inner-portrait-all-en.png) | 104,743 | 960x1257 | after | `inner-portrait` (840x1100) | `all` | en | All market headlines (unchanged) |
| 18 | [news-sheet-after-inner-portrait-all-zh.png](news-sheet-after-inner-portrait-all-zh.png) | 101,932 | 960x1257 | after | `inner-portrait` (840x1100) | `all` | zh | All market headlines (unchanged) |
| 19 | [news-sheet-after-inner-portrait-amd-rss-en.png](news-sheet-after-inner-portrait-amd-rss-en.png) | 112,771 | 960x1257 | after | `inner-portrait` (840x1100) | `amd-rss` | en | AMD selected (untagged Yahoo Finance RSS fallback rows, chip absent before) |
| 20 | [news-sheet-after-inner-portrait-amd-rss-zh.png](news-sheet-after-inner-portrait-amd-rss-zh.png) | 110,024 | 960x1257 | after | `inner-portrait` (840x1100) | `amd-rss` | zh | AMD selected (untagged Yahoo Finance RSS fallback rows, chip absent before) |
| 21 | [news-sheet-after-inner-portrait-nvda-en.png](news-sheet-after-inner-portrait-nvda-en.png) | 168,502 | 960x1257 | after | `inner-portrait` (840x1100) | `nvda` | en | NVDA selected (1 filtered market item before; 8 per-symbol items after) |
| 22 | [news-sheet-after-inner-portrait-nvda-zh.png](news-sheet-after-inner-portrait-nvda-zh.png) | 166,163 | 960x1257 | after | `inner-portrait` (840x1100) | `nvda` | zh | NVDA selected (1 filtered market item before; 8 per-symbol items after) |
| 23 | [news-sheet-before-cover-all-en.png](news-sheet-before-cover-all-en.png) | 136,422 | 720x1752 | before | `cover` (345x840) | `all` | en | All market headlines (unchanged) |
| 24 | [news-sheet-before-cover-all-zh.png](news-sheet-before-cover-all-zh.png) | 132,939 | 720x1752 | before | `cover` (345x840) | `all` | zh | All market headlines (unchanged) |
| 25 | [news-sheet-before-cover-chips-en.png](news-sheet-before-cover-chips-en.png) | 136,422 | 720x1752 | before | `cover` (345x840) | `chips` | en | Before-only chip row (only All, NVDA, VOO present; AMD, QQQ, MSFT missing) |
| 26 | [news-sheet-before-cover-chips-zh.png](news-sheet-before-cover-chips-zh.png) | 132,939 | 720x1752 | before | `cover` (345x840) | `chips` | zh | Before-only chip row (only All, NVDA, VOO present; AMD, QQQ, MSFT missing) |
| 27 | [news-sheet-before-cover-nvda-en.png](news-sheet-before-cover-nvda-en.png) | 81,205 | 720x1752 | before | `cover` (345x840) | `nvda` | en | NVDA selected (1 filtered market item before; 8 per-symbol items after) |
| 28 | [news-sheet-before-cover-nvda-zh.png](news-sheet-before-cover-nvda-zh.png) | 77,751 | 720x1752 | before | `cover` (345x840) | `nvda` | zh | NVDA selected (1 filtered market item before; 8 per-symbol items after) |
| 29 | [news-sheet-before-inner-landscape-all-en.png](news-sheet-before-inner-landscape-all-en.png) | 117,723 | 1280x977 | before | `inner-landscape` (1100x840) | `all` | en | All market headlines (unchanged) |
| 30 | [news-sheet-before-inner-landscape-all-zh.png](news-sheet-before-inner-landscape-all-zh.png) | 115,038 | 1280x977 | before | `inner-landscape` (1100x840) | `all` | zh | All market headlines (unchanged) |
| 31 | [news-sheet-before-inner-landscape-nvda-en.png](news-sheet-before-inner-landscape-nvda-en.png) | 95,534 | 1280x977 | before | `inner-landscape` (1100x840) | `nvda` | en | NVDA selected (1 filtered market item before; 8 per-symbol items after) |
| 32 | [news-sheet-before-inner-landscape-nvda-zh.png](news-sheet-before-inner-landscape-nvda-zh.png) | 93,177 | 1280x977 | before | `inner-landscape` (1100x840) | `nvda` | zh | NVDA selected (1 filtered market item before; 8 per-symbol items after) |
| 33 | [news-sheet-before-inner-portrait-all-en.png](news-sheet-before-inner-portrait-all-en.png) | 102,189 | 960x1257 | before | `inner-portrait` (840x1100) | `all` | en | All market headlines (unchanged) |
| 34 | [news-sheet-before-inner-portrait-all-zh.png](news-sheet-before-inner-portrait-all-zh.png) | 99,423 | 960x1257 | before | `inner-portrait` (840x1100) | `all` | zh | All market headlines (unchanged) |
| 35 | [news-sheet-before-inner-portrait-nvda-en.png](news-sheet-before-inner-portrait-nvda-en.png) | 81,144 | 960x1257 | before | `inner-portrait` (840x1100) | `nvda` | en | NVDA selected (1 filtered market item before; 8 per-symbol items after) |
| 36 | [news-sheet-before-inner-portrait-nvda-zh.png](news-sheet-before-inner-portrait-nvda-zh.png) | 78,589 | 960x1257 | before | `inner-portrait` (840x1100) | `nvda` | zh | NVDA selected (1 filtered market item before; 8 per-symbol items after) |

## Side-by-side NVDA comparisons (notes directory only, 6 PNGs)

| # | File | Bytes | Pixels |
|---:|---|---:|---|
| 1 | `news-sheet-compare-cover-en.png` | 227,941 | 1452x1796 |
| 2 | `news-sheet-compare-cover-zh.png` | 224,250 | 1452x1796 |
| 3 | `news-sheet-compare-inner-landscape-en.png` | 179,156 | 2572x1021 |
| 4 | `news-sheet-compare-inner-landscape-zh.png` | 177,142 | 2572x1021 |
| 5 | `news-sheet-compare-inner-portrait-en.png` | 186,266 | 1932x1301 |
| 6 | `news-sheet-compare-inner-portrait-zh.png` | 184,521 | 1932x1301 |
