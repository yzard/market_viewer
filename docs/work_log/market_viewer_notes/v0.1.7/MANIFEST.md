# Market Viewer 0.1.7 captures

All capture times are Eastern Standard Time on December 7, 2026. The archived images retain their v0.1.6 capture times and original bytes.

The Pixel 6 API 35 emulator ran in America/New_York at 420 dpi. The widget host bound the actual provider and its collection service. The captures used generated quotes and an injected market clock. Overnight replay used December 6 at 10:48 PM. Pre-market, regular, and after-hours replay used December 7 at 8:15 AM, noon, and 5:15 PM, respectively. Settings used the overnight replay. Market times differ from capture times.

The screenshot tool cropped widgets to the provider card and scaled wide images to 760 pixels. It scaled Settings screens to 720 pixels wide.

| File | Capture ET | Method | Fixture and clock | What it shows |
| --- | --- | --- | --- | --- |
| [widget-2x2-before-overnight-dark.png](shots/widget-2x2-before-overnight-dark.png) | 03:02:20 | Archive copy of widget-2x2-compact-dark.png | Overnight replay | v0.1.6 2x2, dark. Four rows show company names. |
| [widget-2x2-before-overnight-light.png](shots/widget-2x2-before-overnight-light.png) | 03:02:22 | Archive copy of widget-2x2-compact-light.png | Overnight replay | v0.1.6 2x2, light. Four rows show company names. |
| [widget-2x4-before-overnight-dark.png](shots/widget-2x4-before-overnight-dark.png) | 03:02:24 | Archive copy of widget-2x4-compact-dark.png | Overnight replay | v0.1.6 2x4, dark. Four rows show company names. |
| [widget-2x4-before-overnight-light.png](shots/widget-2x4-before-overnight-light.png) | 03:02:25 | Archive copy of widget-2x4-compact-light.png | Overnight replay | v0.1.6 2x4, light. Four rows show company names. |
| [settings-before-dark.png](shots/settings-before-dark.png) | 03:02:03 | Archive copy of settings-en-dark.png | Overnight replay | v0.1.6 Settings with inline Theme and Language choices. |
| [settings-dropdowns-dark.png](shots/settings-dropdowns-dark.png) | 03:54:48 | App screen capture | Overnight replay | Closed dropdowns with Dark and Follow System selected. |
| [settings-theme-menu-dark.png](shots/settings-theme-menu-dark.png) | 03:54:49 | App screen capture | Overnight replay | Dark Theme menu with Dark selected. |
| [settings-dropdowns-light.png](shots/settings-dropdowns-light.png) | 03:54:49 | App screen capture | Overnight replay | Closed dropdowns with Light and Follow System selected. |
| [widget-2x2-overnight-dark.png](shots/widget-2x2-overnight-dark.png) | 03:54:54 | Hosted Android widget, card crop | Overnight replay | 2x2, dark. Current overnight prices. IBKR has no overnight print. |
| [widget-2x2-corners-dark.png](shots/widget-2x2-corners-dark.png) | 03:54:55 | Hosted Android widget, card crop | Overnight replay | 2x2, dark. 28 dp outline mask on the scrolled card. SPCX has no quote. |
| [widget-2x2-overnight-light.png](shots/widget-2x2-overnight-light.png) | 03:54:56 | Hosted Android widget, card crop | Overnight replay | 2x2, light. Current overnight prices. IBKR has no overnight print. |
| [widget-2x4-overnight-dark.png](shots/widget-2x4-overnight-dark.png) | 03:54:58 | Hosted Android widget, card crop | Overnight replay | 2x4, dark. Current overnight prices. IBKR has no overnight print. |
| [widget-2x4-overnight-light.png](shots/widget-2x4-overnight-light.png) | 03:54:59 | Hosted Android widget, card crop | Overnight replay | 2x4, light. Current overnight prices. IBKR has no overnight print. |
| [widget-2x2-regular-dark.png](shots/widget-2x2-regular-dark.png) | 03:55:04 | Hosted Android widget, card crop | Regular replay | 2x2, dark. Regular trading. Each ticker occupies a single centered line. |
| [widget-2x4-regular-dark.png](shots/widget-2x4-regular-dark.png) | 03:55:06 | Hosted Android widget, card crop | Regular replay | 2x4, dark. Regular trading. Each ticker occupies a single centered line. |
| [widget-2x2-pre-dark.png](shots/widget-2x2-pre-dark.png) | 03:55:11 | Hosted Android widget, card crop | Pre-market replay | 2x2, dark. Pre-market prices under all four tickers. |
| [widget-2x4-post-dark.png](shots/widget-2x4-post-dark.png) | 03:55:17 | Hosted Android widget, card crop | After-hours replay | 2x4, dark. After-hours prices and signed percentages. |

## Measured rows

The host allocated 168 × 162 dp for 2×2 and 336 × 162 dp for 2×4. The system reported a 28 dp corner radius. The corners image also applies a 28 dp outline to the scrolled card.

| Session | Body height in both widgets | Full rows per widget | Row ends in pixels | List height |
| --- | --- | ---: | --- | --- |
| Overnight | 32 dp (84 px) | 4 | 85, 170, 255, 339 | 339 px |
| Regular | 36 dp nominal (alternating 95 and 94 px) | 4 | 96, 191, 287, 381 | 381 px |

The first three rows have a one-pixel divider. The last row meets the list boundary in both sessions. The pre-market 2×2 and after-hours 2×4 captures matched the overnight measurements.

The 24 dp design reference gives four rows of 32.5 dp overnight and 36.5 dp during regular hours. These Fold estimates use the sizing formula with a 28 dp radius. Each entry gives the full row count and nominal body height for both widget sizes.

| Fold grid | Widths (2×2 / 2×4) × height, dp | Overnight | Regular |
| --- | --- | --- | --- |
| Cover 5×6 | 132 / 268 × 140 | 3 × 35.5 dp | 3 × 40 dp |
| Cover 4×5 | 152 / 312 × 180 | 4 × 36.5 dp | 5 × 32 dp |
| Inner portrait | 168 / 344 × 200 | 5 × 33 dp | 5 × 36 dp |
| Inner landscape | 196 / 396 × 156 | 3 × 40 dp | 4 × 34.5 dp |

This run used the Pixel emulator.

Subtitle height uses the design's 11.5 dp (2×2) and 12 dp (2×4) as minima so Android can fit the session glyph's font metrics. Row heights stay fixed.
