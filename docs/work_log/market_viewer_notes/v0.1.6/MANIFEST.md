# Market Viewer 0.1.6 captures

All capture times use Eastern Standard Time on December 7, 2026. The current captures use a Pixel 6 API 35 emulator at 420 dpi. The app and widget examples use replay data for December 6 at 10:48 PM. The two realtime screenshots use live data.

The widget host binds actual AppWidget providers, loads their RemoteViews service and measures the displayed rows. These images show the provider card. The emulator uses resized windows for the two-pane examples.

| File | Capture ET | Method | Content |
| --- | --- | --- | --- |
| [settings-en-dark.png](shots/settings-en-dark.png) | 03:02:03 | App UI with replay | English settings with the language choices and widget interval. |
| [settings-widget-interval-menu-en-dark.png](shots/settings-widget-interval-menu-en-dark.png) | 03:02:04 | App UI with replay | The open widget interval menu in English. |
| [settings-zh-dark.png](shots/settings-zh-dark.png) | 03:02:05 | App UI with replay | Chinese settings with Simplified Chinese selected. |
| [settings-language-menu-zh-dark.png](shots/settings-language-menu-zh-dark.png) | 03:02:05 | App UI with replay | The Chinese language choices. Detail crop of the inline selector. |
| [list-zh-dark.png](shots/list-zh-dark.png) | 03:02:06 | App UI with replay | Chinese watchlist, session header and overnight prices. |
| [detail-zh-dark.png](shots/detail-zh-dark.png) | 03:02:07 | App UI with replay | Chinese stock detail, chart labels and key statistics. |
| [realtime-1-dark.png](shots/realtime-1-dark.png) | 02:48:53 | Live app UI | First live overnight watchlist sample. |
| [realtime-2-dark.png](shots/realtime-2-dark.png) | 02:49:17 | Live app UI | Same live watchlist after all three overnight prices changed. |
| [position-entry-dark.png](shots/position-entry-dark.png) | 03:02:09 | App UI with replay | NVDA position form with shares, average cost and entry date. |
| [detail-position-dark.png](shots/detail-position-dark.png) | 03:02:09 | App UI with replay | Dark position card with day and unrealized returns. |
| [detail-position-light.png](shots/detail-position-light.png) | 03:02:09 | App UI with replay | Light position card with day and unrealized returns. |
| [detail-position-zh-dark.png](shots/detail-position-zh-dark.png) | 03:02:10 | App UI with replay | Chinese position card with both returns. |
| [split-adjusted-dark.png](shots/split-adjusted-dark.png) | 03:02:10 | App UI with replay | NVDA position after the 10-for-1 split fixture. |
| [two-pane-landscape-position-dark.png](shots/two-pane-landscape-position-dark.png) | 03:02:11 | App UI with replay | Unscrolled landscape detail for a holding. Key Statistics is visible. |
| [landscape-footer-dark.png](shots/landscape-footer-dark.png) | 03:02:12 | App UI with replay | Landscape detail scrolled to the Yahoo attribution. |
| [two-pane-header-solid-dark.png](shots/two-pane-header-solid-dark.png) | 03:02:13 | App UI with replay | Scrolled portrait sidebar beneath the opaque Stocks header. |
| [snackbar-undo-dark.png](shots/snackbar-undo-dark.png) | 03:02:15 | App UI with replay | The Undo action after removing NVDA. |
| [widget-4x4-zh-dark.png](shots/widget-4x4-zh-dark.png) | 03:02:27 | Hosted RemoteViews | Chinese 4×4 widget with extended-session prices on each quoted row. |
| [widget-2x2-before-overnight-line-dark.png](shots/widget-2x2-before-overnight-line-dark.png) | 01:06:16 | Archived launcher | Archived 0.1.5 launcher. The small widget used an inline moon beside each ticker. |
| [widget-2x2-corners-before-dark.png](shots/widget-2x2-corners-before-dark.png) | 01:06:16 | Archived launcher with mask | Archived small widget cropped to its card with a simulated 28 dp corner mask. |
| [widget-2x2-corners-after-dark.png](shots/widget-2x2-corners-after-dark.png) | 03:02:20 | Hosted RemoteViews with mask | Current small widget with the same simulated 28 dp corner mask. |
| [widget-restored-dark.png](shots/widget-restored-dark.png) | 03:02:21 | Hosted RemoteViews | Small widget after removing NVDA and restoring it through the production quote request. |
| [widget-2x2-compact-dark.png](shots/widget-2x2-compact-dark.png) | 03:02:20 | Hosted RemoteViews | 2x2, dark theme. Four whole rows and a shared overnight caption. |
| [widget-2x2-compact-light.png](shots/widget-2x2-compact-light.png) | 03:02:22 | Hosted RemoteViews | 2x2, light theme. Four whole rows and a shared overnight caption. |
| [widget-2x2-whole-rows-dark.png](shots/widget-2x2-whole-rows-dark.png) | 03:02:21 | Hosted RemoteViews | 2x2 whole-row alignment above the session caption. |
| [widget-2x4-compact-dark.png](shots/widget-2x4-compact-dark.png) | 03:02:24 | Hosted RemoteViews | 2x4, dark theme. Four whole rows and a shared overnight caption. |
| [widget-2x4-compact-light.png](shots/widget-2x4-compact-light.png) | 03:02:25 | Hosted RemoteViews | 2x4, light theme. Four whole rows and a shared overnight caption. |
| [widget-2x4-whole-rows-dark.png](shots/widget-2x4-whole-rows-dark.png) | 03:02:24 | Hosted RemoteViews | 2x4 whole-row alignment above the session caption. |

## Live screenshots

| Ticker | 02:48:53 ET | 02:49:17 ET |
| --- | ---: | ---: |
| VOO | $668.56 | $668.49 |
| QQQ | $652.44 | $651.98 |
| NVDA | $136.80 | $136.53 |

The watchlist displays the regular close above the overnight price. The overnight prices changed during the observation.

## Row measurements

Both the 168 × 162 dp and 336 × 162 dp cards show four whole rows overnight and four during regular hours. The body height depends on the corner radius. At 28 dp, it is 32 dp overnight and 36 dp during regular hours. At 24 dp, it is 32.5 and 36.5 dp. Android rounds the body and dividers to whole pixels.

At 420 dpi, the hosted overnight list measured 339 px. The four rows ended at 85, 170, 255 and 339 px in both compact sizes. The fourth row ended at the bottom of the list.

At 160 dpi, the instrumented test measured overnight rows of 31–33 px including dividers. Regular rows measured 36–37 px. At 480 dpi, they measured 95–98 px and 108–110 px. At a 140 dp card height, both compact sizes fit three whole rows in both sessions. Large widgets retain the extended-session line.

## Capture details

The 0.1.5 image comes from the previous release archive. Its host write time was 01:06:16 ET. Its replay clock showed December 6 at 22:48:11. The prior small layout showed an inline moon. The full launcher image uses half resolution and a 256-color palette.

The corner comparison applies a 28 dp mask at 420 dpi to each native-resolution card crop. The archived launcher and the current host allocated different card heights. Samsung One UI and a physical Z Fold 8 were outside this run.

The language selector uses the same inline choices as Theme. The language detail image crops that group. Key Statistics appears above the position card in landscape. The footer image shows the lower part of the same detail.
