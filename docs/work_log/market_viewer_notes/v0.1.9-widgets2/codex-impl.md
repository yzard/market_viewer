Implement the market_viewer widget revision in /home/zyin/dev/market_viewer on local tip b770ead.

CRITICAL: NEVER git push. Do not add or change remotes. Do not create tags. Never print secrets. Prefer installed skills. Version stays 0.1.9, versionCode 10. Use ./build_android.sh verify | assemble-debug | instrumented-test | screenshots and Pixel 6 API 35 Docker emulator America/New_York. Shut down emulators/containers you start. Leave the pre-existing interactive agy pid 215925 alone.

FIRST commits:
1. Commit the already-uncommitted previous agy design-doc edits if they are still uncommitted, as their own commit: docs/design/README.md, round8-v019.md, round8b-widget-columns.md, widgets.md, and the cover mockup HTML/PNG. Message: "Record agy review of widget sparkline and session-column design".
2. Then commit the new round8c design (docs/design/round8c-widget-footer-icons.md and new mockups, plus later widgets/README updates from agy) as "Record widget footer removal and session-icon design".
If they are mixed, one design commit is acceptable if separation is messy — say which. Do not push.

Then implement docs/design/round8c-widget-footer-icons.md. Requirements win on conflict.

1. Remove footer on 2×2 and 2×4 only.
- Remove caption bar and scrollable list footer on 2×2 and 2×4.
- Use freed height for one more WHOLE ticker row. No half rows. Corner-safe.
- Leave 4×4 header and footer unchanged.
- Refresh/click: follow agy. Tapping a row opens the app (foreground refresh). Periodic and screen-on refresh continue. 4×4 keeps header refresh button. Document if 2×2/2×4 lose an in-widget manual refresh control.

2. Session icon on every extended row of all three sizes, left of the extended-hours price.
- Overnight moon: R.drawable.session_overnight
- Pre-market: R.drawable.session_pre_market
- After hours: twilight half-disc, agy refines session_after_hours to be shape-distinct from pre-market
- Icon is part of the right-aligned session column, ending at the same edge before the sparkline.
- No ladder level drops the icon, including 2×2 cover.
- Rows without extended print: empty cell, sparkline does not shift.
- Regular hours: no session column.

3. Slightly smaller fonts overall. Keep 2×2 sparkline at every size. Keep full-precision cents. Keep whole rows. Report font sizes and whole-row counts per size/window.

TESTS:
- no footer on 2×2/2×4; 4×4 footer remains
- session icon present per session (overnight, pre, post) on 2×2 reference and cover, and on 2×4/4×4
- sparkline present
- session column same right edge across rows
- extra row is whole
- idle frames 0
- verify, assemble-debug, instrumented green; lint 0 errors

SHOTS to ~/market_viewer_notes/v0.1.9-widgets2/shots/ and docs/screenshots/v0.1.9-widgets2/ PNG < 300 KB + MANIFEST.md.
Before = b770ead captures (from ~/market_viewer_notes/v0.1.9-widgets/shots/ or docs/screenshots/v0.1.9-widgets/). After for all three sizes (2×2 reference, cover, inner; 2×4; 4×4) across dark/light, zh/en, overnight/pre/post as practical.

FINAL: tip, commits, version, APK path/size/SHA-256, tests, lint, idle, icons, font sizes and row counts, footer/refresh decision, shot list, caveats, git status -sb, no push, processes you started stopped.
