Design the next market_viewer widget revision. Repo /home/zyin/dev/market_viewer, local tip b770ead, version stays 0.1.9 (versionCode 10).

CRITICAL: NEVER git push. Do not change remotes. Docs and mockups only under docs/design/**. Do not edit Kotlin/XML source. Leave uncommitted. Prefer installed skills. Write /home/zyin/market_viewer_notes/v0.1.9-widgets2/agy-summary.md when done.

There are uncommitted design-doc edits from your previous review (docs/design/README.md, round8-v019.md, round8b-widget-columns.md, widgets.md, cover mockup HTML/PNG). Build on them; do not revert them.

Read docs/design/round8b-widget-columns.md and widgets.md. Look at widget.xml, widget_footer.xml, widget_row.xml and StockWidget.kt for the footer and session glyphs (drawable session_overnight, session_pre_market, session_after_hours).

## 1. Remove footer on 2×2 and 2×4 only
Remove the footer row on 2×2 and 2×4 (e.g. "☾夜盘 … 收盘 12/4 周五" or "☾ Overnight · Close · Fri Dec 4"). Use the freed height for one more WHOLE ticker row. No half rows. Keep corner-safe insets.
Leave the 4×4 header and footer unchanged.
Check refresh and click affordances that lived in the footer (footer click sets refresh=true; ↻ glyph). Decide where they go if removed: e.g. tapping the widget body still opens the app, and periodic/screen-on refresh continues. Document the decision. Do not remove refresh capability silently.

## 2. Session icon on every extended row of 2×2, 2×4 and 4×4
Put a session icon to the LEFT of the extended-hours price:
- moon for overnight
- distinct pre-market icon (app already has session_pre_market / ☀)
- distinct post-market icon (session_after_hours / ◐)
Pick icons consistent with the app. Because the 2×2/2×4 footer is gone, the icon must identify the session. Restore the glyph on 2×2 overnight rows, including cover.
The session column stays right-aligned and ends at the same edge before the sparkline. The icon is part of that column.
Rows without an extended print leave the cell empty and do not shift the sparkline.
Regular hours: no session column, unchanged.

## 3. Slightly smaller fonts overall on all sizes
Keep the 2×2 sparkline at every size. Keep full-precision prices with cents. Keep whole rows. Report new font sizes per window and new whole-row counts per size (2×2/2×4/4×4 × reference/cover/inner), overnight and regular.

Mockups PNG < 300 KB, both themes where useful:
- 2×2 and 2×4 without footer, overnight, with session icon, reference + cover
- 4×4 with icon, footer unchanged
- pre and post icon examples

Update round8b or add docs/design/round8c-widget-footer-icons.md, widgets.md, README.
