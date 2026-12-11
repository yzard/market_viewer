You are the DESIGNER for /home/zyin/dev/market_viewer. Prefer your installed skills. DESIGN ONLY in docs/design/: no code, build, commit, or push. Round 4 already covers denser widget rows and Edit Watchlist reorder (round4-conformance.md, list-edit-* mockups, updated widgets.md). Keep those. Now ADD the unfolded two-pane layout for foldables / wide windows.

Product (Zhuo on Z Fold 8, both orientations when unfolded):
- When the foldable is OPEN (inner display), whether portrait or landscape, use a TWO-PANE layout: watchlist fixed on the LEFT as a sidebar; tapping a ticker shows that ticker's DETAIL on the RIGHT (chart, stats, usual detail).
- Do NOT fall back to a single stacked page just because the inner screen is portrait.
- On the COVER / folded outer screen, keep the current single-pane flow: list → full-screen detail with Back.
- If no ticker is selected yet on the inner screen, default to the first watchlist item or the last-opened ticker so the right pane is never blank.
- Search, Settings, and Reorder (Edit Watchlist) must work: Settings/Search can be a full-pane or overlay; after closing them the two-pane layout returns. Reordering in the left sidebar keeps the current detail visible unless that ticker was removed.
- Follow existing iOS Stocks visual style. Use window size / fold posture (width class or hinge), NOT a phone-model hardcode, so a wide emulator or tablet also gets two-pane.
- Suggested breakpoint: two-pane when the window is at least ~840dp wide OR when the fold posture is flat/open with the inner screen; cover (< ~600dp or folded) stays single-pane. Document the exact rule.

Deliverables:
- docs/design/two-pane.md with layout measurements (sidebar width dp in portrait/landscape, divider, selection highlight, default selection, search/settings/edit presentation, fold/unfold state preservation).
- Update design-spec.md, tokens if needed, round4-conformance.md (append Two-Pane section), README.md.
- HTML+PNG mockups (both themes, both orientations):
  - two-pane-inner-portrait-dark.html/png, two-pane-inner-portrait-light.html/png (Z Fold inner ~181×217 mm-ish; use ~840×1100 dp or similar realistic inner portrait)
  - two-pane-inner-landscape-dark.html/png, two-pane-inner-landscape-light.html/png
  - cover-single-pane-dark.html/png (folded cover, current flow, for contrast)
  Optionally two-pane-edit-dark.html showing Edit/reorder in the left sidebar with detail still visible on the right.
Render PNGs with headless Chrome. Print a concise summary of the breakpoint rule, sidebar widths, and files, then exit.
