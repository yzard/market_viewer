You are the implementer for /home/zyin/dev/market_viewer (local git main, tip 68c8e28, v0.1.4 -> bump to 0.1.5; NEVER push/add remote; never print secrets). Prefer installed skills (general-coding, project-structure, add-modify-codebase, code-formatting, naming-conventions, docker-build). Build via ./build_android.sh (Docker, Pixel 6 API 35 + fold/resizable postures if available; /dev/kvm; America/New_York).

Design source of truth (agy, already in the working tree — commit these too):
- docs/design/round4-conformance.md (§1 denser rows, §2 Edit/reorder, §3 Two-Pane)
- docs/design/widgets.md (v0.1.5 denser rows: 2x2/2x4 overnight 33dp / regular 35dp → 4 visible; compact H1 32dp; 4x4 unified 37dp → 7+peek/8; Fold cover 4x4 keeps ≥6)
- docs/design/two-pane.md, design-spec.md, tokens.*, mockups (list-edit-*, widget-*- denser, two-pane-inner-*, cover-single-pane-*, two-pane-edit-dark)

## A. BEFORE shots (v0.1.4 APK, do not rebuild it)
Capture from the current 0.1.4 debug APK to /home/zyin/market_viewer_notes/v0.1.5/before/:
- widget-2x2-dark.png, widget-2x4-dark.png, widget-4x4-dark.png (pinned Pixel launcher, showing looser rows)
- list-dark.png (no edit/reorder affordance beyond existing menu if any)
Use the existing screenshot harness. Note ET times.

## B. Implement
1) **Denser widget rows** for Small/Medium/Large per round4 §1 / widgets.md. Update Cell.rowHeight / visibleRows / caption/header paddings so reference canvases show ~4 / 4 / 7–8 rows without clipping ticker, overnight line, price, or capsule. Keep vertical scrolling and the FrameLayout scroll pill. Report actual measured row heights (dp and px at mdpi/xxhdpi if easy) and visible counts on Pixel emulator cells and inferred Fold cover/inner budgets. Unit tests for rowHeight/visibleRows at reference and compact sizes.

2) **Watchlist reorder** per round4 §2 / list-edit mockups:
   - Enter Edit via ••• → "Edit Watchlist" (and optional long-press).
   - Edit mode: red minus remove, drag handles, Done pill; live-commit drops/removes; Done returns to viewing.
   - Long-press drag and/or handle drag; reorder persists in DataStore as the ordered symbol list (already the source of truth).
   - Same order drives app list AND all widgets (broadcast update after reorder).
   - Swipe-to-delete in viewing mode remains; Search appends to end.
   - Tests: reorder A↔B persists across process recreate; remove+undo; add appends at end; widget factory/order matches DataStore order after reorder.

3) **Unfolded two-pane layout** per two-pane.md / round4 §3:
   - Two-pane when window is wide enough OR fold posture is open/flat (document exact breakpoint from design, e.g. width ≥ ~840dp or WindowWidthSizeClass.Expanded / hinge flat). Cover/folded/compact stays single-pane list → full-screen detail with Back.
   - Left: fixed watchlist sidebar. Right: detail for the selected ticker. Both orientations when unfolded/wide — do NOT stack just because inner is portrait.
   - Default selection: last-opened ticker (persist) or first watchlist item; right pane never blank.
   - Search/Settings: full-pane or overlay; closing returns to two-pane. Edit/reorder in left sidebar keeps current detail unless that ticker was removed (then select neighbor/first).
   - Preserve selected ticker and list scroll position across fold/unfold and rotation.
   - Use WindowSizeClass / WindowLayoutInfo (androidx.compose.material3.windowsizeclass / androidx.window) — no phone-model hardcode.
   - Tests: width-class unit/instrumented logic; Fold-class or resizable emulator postures for inner portrait, inner landscape, cover; fold/unfold while detail open keeps selection. Prefer a Fold-class AVD if one exists on this host (check SDK/system-images, momento/longlivehealth emulator images, or adb emu); otherwise use a resizable emulator with fold postures or manually resize to Fold-like dimensions (e.g. 884×2200 cover, 1768×2200 / 2200×1768 inner). Document which method you used.

## C. AFTER shots → /home/zyin/market_viewer_notes/v0.1.5/after/
- Widgets: widget-2x2-dark.png, widget-2x4-dark.png, widget-4x4-dark.png (and light if feasible) showing denser rows; note visible row counts in filenames or MANIFEST.
- Reorder: list-edit-dark.png, list-edit-menu-dark.png, list-after-reorder-dark.png (after swapping e.g. VOO↔NVDA), widget-4x4-reordered-dark.png reflecting new order.
- Two-pane: two-pane-inner-portrait-dark.png, two-pane-inner-landscape-dark.png (and light if feasible), cover-single-pane-dark.png, two-pane-edit-dark.png if possible, and a fold-unfold continuity shot if feasible.
Also /home/zyin/market_viewer_notes/v0.1.5/compare/ before|after for the three widgets, and design|after for two-pane portrait/landscape and list-edit. MANIFEST.md with methods, ET times, measured row heights and visible counts.

## D. Build / tests / commit
./build_android.sh verify, assemble-debug, instrumented-test — all must pass. Commit logically (design first, then denser widgets, then reorder, then two-pane, then shots/version). Shut emulator/containers; no leftover processes.

Final report: commit SHAs, JVM/lint/instrumented counts, APK path/size/sha256, new row heights (dp + measured px) and visible counts per size (Pixel + inferred Fold), how reorder works and is persisted, two-pane breakpoint rule and how fold postures were tested, shot paths, anything not done.
