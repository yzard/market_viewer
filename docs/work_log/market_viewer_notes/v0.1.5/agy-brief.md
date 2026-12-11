You are the DESIGNER for /home/zyin/dev/market_viewer (iOS Stocks / Finance visual language; docs/design/ widgets.md, design-spec.md, sessions.md, tokens.*, round3-conformance.md). Prefer your installed skills (high-end-visual-design, minimalist-ui, design-taste-frontend, redesign-existing-projects). DESIGN ONLY in docs/design/: no Kotlin/XML, no build, no commit, no push.

Zhuo on Z Fold 8 (v0.1.4) wants two changes for v0.1.5:

1) **Tighter widget rows.** Current design/implementation targets ~3 / 3 / 6 visible rows with row heights around 42–49dp depending on size (2x2 ~42dp, 2x4 ~42.5dp, 4x4 ~46.5–49dp). Fold One UI cells already feel more compact than Pixel, but he still finds rows too loose. Tighten vertical spacing / row height on ALL three sizes so more tickers are visible and the list looks denser, still iOS Finance style. Constraints:
   - Do NOT clip ticker, company name (or overnight line 2), price, or % capsule.
   - Keep vertical scrolling.
   - Prefer keeping 3 / 3 / 6 as the *minimum* fully-visible rows; if tightening frees a full extra row at the reference canvas, allow 4 / 4 / 7 (or 3+peek) — pick what still looks like iOS Finance, not a cramped spreadsheet. Document both reference canvas and Fold cover/inner cell budgets with exact new row heights (dp), paddings, type sizes if reduced, and expected visible counts.
   - Re-render widget mockups HTML+PNG (dark + light) for 2x2, 2x4, 4x4 overnight (and regular if you touch those) showing the denser rows.

2) **Watchlist reorder.** Order cannot be changed today. Design an iOS Stocks–style reorder:
   - Preferred: Edit mode entered from the "•••" more menu or an "Edit" affordance, showing drag handles on the right (or left) of each row; long-press and drag also OK (or both).
   - Swipe-to-delete / remove remains available; add still via search.
   - Same order drives the app list AND all widgets.
   - Done / Cancel (or just Done that commits) in the top bar while editing.
   - Persist across restarts (DataStore already holds the ordered watchlist — design should say "ordered list of symbols").
   Deliver: update design-spec.md with Edit Watchlist / Reorder screen; tokens if needed; HTML+PNG mockups dark+light: list-edit-dark.html/png, list-edit-light.html/png (drag handles visible, one row slightly elevated mid-drag if you can), and optionally list-edit-menu.html showing how Edit is entered from •••. Append a Round 4 section to round3-conformance.md or new round4-conformance.md with exact dp for handle size, row height in edit mode, and Done button.

Also update widgets.md with the new denser measurements and a short "v0.1.5 denser rows" note; update README.md index. Print the chosen row heights / visible counts and the reorder interaction summary, then exit.
