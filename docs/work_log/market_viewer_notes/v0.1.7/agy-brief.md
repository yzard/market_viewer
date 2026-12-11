You are the designer for market_viewer v0.1.7 (Android, Kotlin/Compose, package info.zhuoyin.marketviewer, repo /home/zyin/dev/market_viewer, tip ae8c49d / v0.1.6). Read docs/design/widgets.md (especially the v0.1.6 §3.5 compact + whole-row + corner-safe rules), docs/design/design-spec.md, tokens.*, language.md (bilingual strings), sessions.md, and the widget layouts under src/android/app/src/main/res/layout/widget*.xml plus StockWidget.kt. Do NOT change Kotlin or XML source; write only docs/design/** (update widgets.md, a short docs/design/round6-v017.md, README.md index, and HTML+PNG mockups). Prefer installed skills (high-end-visual-design, minimalist-ui, design-taste-frontend, redesign-existing-projects). No git push, no remotes; leave files uncommitted. Write a short summary to /home/zyin/market_viewer_notes/v0.1.7/agy-summary.md when done.

SCOPE — 2×2 and 2×4 widgets ONLY. 4×4 stays exactly as v0.1.6 (company name + overnight/extended line). App watchlist is unchanged unless you decide a one-line subtitle tweak is needed for consistency — if so, say so explicitly and specify it; otherwise state "app watchlist unchanged".

Goal (Zhuo, after seeing 0.1.6 widget shots):
- Restore each ticker's Overnight / extended-hours price info on 2×2 and 2×4.
- Remove the gray company-name subtitle under each ticker (e.g. "NVIDIA Corporation", "Vanguard S&P 500 ETF") on these sizes. Never put the company name back on 2×2/2×4.
- Put the session price in that subtitle spot: overnight price during overnight, pre-market price during pre, post-market (after-hours) price during after-hours. Include the session change (% and/or amount) if it fits without wrapping or clipping. You decide the exact format and the session marker (moon / sun / label) per size, and what 2×2's narrow width allows.
- During regular hours the subtitle is empty/omitted (the main price is already the regular last). Decide sensibly for closed / paused / holiday / weekend and for unavailable quotes.
- Must NOT regress to a cramped two-line row PLUS a company name. Keep whole rows (no half-cut last row) at the 0.1.6 sizes and keep the 0.1.6 corner-safe 2×2 insets (system_app_widget_background_radius, 24 dp fallback, 4 dp ticker↔sparkline gap, 28×16 dp sparkline, hInset/vInset formulas in §3.5). Check and report visible full-row counts in both regular and extended sessions for Pixel ref (168×162 / 336×162) and Fold cover/inner estimates.
- If replacing company name with a session subtitle needs a slightly taller row than 0.1.6's regular-hours compact row, only grow within the whole-row formula so 4 full rows still fit at 162 dp (or document honestly if they don't and propose the next-best whole-row count). Prefer keeping 0.1.6 rowHeightDp (32–40 dp, 32 overnight / 36 regular at 162 dp with R=28) if the session subtitle typography can fit in the existing company-name slot (currently ~9.5 sp, 1 line).

Deliver exact, implementable specs:
- Subtitle typography: font size, weight, color tokens (price, +change, −change, session marker), maxLines=1, ellipsize rule, max width so it never wraps or clips the sparkline/price column.
- Exact format strings, English and 简体中文, for each session and size. Examples for 2×2 and 2×4, overnight / pre / after-hours. E.g. decide among:
  - "☾ 136.53  −0.20%" vs "136.53 −0.20%" with a tiny moon glyph vs "Ov 136.53 −0.20%" vs amount+percent vs percent only on 2×2.
  Justify what 2×2's narrow ticker column (weight(1f), ~56 dp on 168 dp, tighter on Fold cover) can actually hold at 9.5 sp without ellipsizing the price itself.
- Regular hours: subtitle gone (View.GONE, row does not keep a blank 9.5 sp gap — confirm whether the ticker then vertically centers, and whether rowHeight stays 36 dp regular / 32 dp if you had been using the company slot; if the company slot is already present in both sessions in 0.1.6, replacing it only in extended hours may make regular and extended row heights match, which is good).
- Closed / paused / holiday / weekend: if a last extended print from the current trade date still exists, show it or not? Pick one rule and write it clearly. Unavailable / missing session print: omit subtitle (do not show "—" or "N/A" under the ticker). Footer session label ("Overnight" / "Close · Fri Dec 4") stays as in 0.1.6.
- Color: session price uses color.text.secondary or a session tint; change uses the existing gain/loss tokens (honor invertGainLoss). Marker color per sessions.md if any.
- Confirm 4×4 unchanged, including its overnight second line AND company name.
- Bilingual footer/session marker strings already in language.md — reuse; add any new keys.

Mockups, both themes, headless Chrome @2x (393 or widget stage like existing 368×378), PNG < 300 KB (pngquant/oxipng ok):
- widget-2x2-session-overnight-{dark,light}
- widget-2x4-session-overnight-{dark,light}
- widget-2x2-session-regular-dark (subtitle omitted)
- widget-2x4-session-regular-dark
- widget-2x2-session-pre-dark and/or widget-2x4-session-post-dark (at least one non-overnight extended example)
- optionally widget-2x2-session-corners-dark showing 28 dp corner overlay still clear of ticker and price

Update widgets.md (add a v0.1.7 supersession note at the top, keep §3.5 insets/whole-row math, replace the compact-row typography that assumed a company subtitle). Update docs/design/README.md.
