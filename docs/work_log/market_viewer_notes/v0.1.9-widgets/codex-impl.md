Implement the market_viewer widget follow-up in /home/zyin/dev/market_viewer on local tip 8144017.

CRITICAL: NEVER git push. Do not add or change remotes. Never print secrets. Prefer installed skills. Use ./build_android.sh verify | assemble-debug | instrumented-test | screenshots and the Pixel 6 API 35 Docker emulator (America/New_York). Shut down emulators/containers you start.

VERSION: `git tag` is empty, so continue as 0.1.9 (versionCode 10). Do not bump to 0.1.10. Do not create a tag unless already the project habit — do not tag.

FIRST: commit design docs only if uncommitted (docs/design/**) as "Record widget sparkline and session-column design". Do not push.

Implement the design doc written for this follow-up (docs/design/round8b-widget-columns.md and/or updated round8-v019.md / widgets.md). Requirements win on conflict; note conflicts.

1. Sparkline never dropped.
- 2×2 must keep its sparkline at every size, including 168 dp reference and cover.
- Remove ladder steps that hide the sparkline (old L2/L3/L4) for 2×2 and all sizes.
- If space is tight, shrink fonts or spacing. Smaller sparkline width only as last resort — report if used and the width.
- Symbol, session quote, sparkline, and regular price block all stay visible.
- Keep fonts as large as possible, whole rows, corner-safe.
- Update ladder tests.

2. Right-align the session quote on 2×2, 2×4, and 4×4.
- Session quotes (glyph + session price + % where shown) form one right-aligned column ending at the same right edge on every row, just before the sparkline.
- Rows without an extended print leave that column empty and must not shift the sparkline.
- Order: symbol (left), session quote, sparkline, regular price block (price top, change % below).
- 4×4 keeps company name on line 2 unless it conflicts; report if so.

TESTS:
- Sparkline present on 2×2 at reference and cover sizes.
- Session-quote right edges equal across rows (including a row with no extended print if present in fixture, or reserve space so sparkline x is equal).
- Keep idle frames at 0.
- verify, assemble-debug, instrumented-test green; lint 0 errors.
- Cover overnight and if easy pre/post; dark and light; zh and en.

SHOTS to /home/zyin/market_viewer_notes/v0.1.9-widgets/shots/ and docs/screenshots/v0.1.9-widgets/ (PNG < 300 KB) + MANIFEST.md:
- before (from 0.1.9 8144017 captures already in ~/market_viewer_notes/v0.1.9/shots/ or docs/screenshots/v0.1.9/) and after for 2x2/2x4/4x4, including 2x2 cover and inner.
- dark/light, zh/en where practical.

FINAL MESSAGE: tip, commits, version name and code, APK path/size/SHA-256 (dist/android/debug/market-viewer-0.1.9-debug.apk or actual name), test counts, lint, idle frames, font/spacing changes used to keep sparkline on 2x2, how session-quote column is aligned, shot list, caveats, `git status -sb`, confirmation no push, processes stopped.


DESIGN SOURCE: agy failed Google OAuth twice. the designer wrote docs/design/round8b-widget-columns.md (and updated round8-v019.md §1.7, widgets.md). Follow round8b, with this override:

OVERRIDE — do not drop cents from the session price. the design's L6 for the 132 dp cover compacts the session price (≥100 → whole dollars). Zhuo did not authorize losing cents. Prefer full-precision session price by shrinking fonts (the design's own numbers: symbol 9sp, session 8sp, price 9.5sp, capsule 7.5sp, sparkline 16dp) and/or a narrower sparkline, down to a readable floor. Only if full precision cannot fit with a visible sparkline, use the design's fallback (session price under the sparkline) rather than dropping cents — and report which you shipped. Session % and session glyph may still be dropped per the ladder before shrinking below readable sizes, but never the sparkline and never cents of the session price.

Add tests: sparkline present (VISIBLE and non-zero width) on 2×2 at reference and cover; session-quote right edges equal across rows.
