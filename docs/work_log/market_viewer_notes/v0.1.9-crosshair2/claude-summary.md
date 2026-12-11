# Round 8h design summary (Claude Code, designer)

Base 53aba5d, version 0.1.9 / 10 unchanged. Design only: no app source or tests changed, nothing committed or pushed.

## Files
- `docs/design/round8h-crosshair-axis-overlap.md`: the spec.
- `docs/design/mockups/round8h/compose_merged_evidence.py`: composition script for the evidence image.
- `docs/design/mockups/round8h/lots-r8h-merged-evidence-{cover,inner}-{zh,en}.png`: reference outputs made from the 8g shots (51–64 KB each).

## 1. Crosshair vs. right-axis ticks
- Root cause confirmed. 8g hid only the reference tag and `Now`. DayChart draws the tick labels inside the cached backdrop `Picture` (DayChart.kt:249-254), which is re-recorded only when the size changes. CandleChart draws its ticks every frame (132-137) but never checks them against its chip (169-184).
- Decision: **hide any tick whose font-metrics text box, inflated by 2 dp, intersects a visible gutter tag box.** The chip box is `[gutterLeft, right] × centerY ± 8dp`, using the clamped centerY. The chip stays at its true price; moving it was rejected because the axis must not lie and a moving chip jitters. The same rule replaces the old 19sp/16dp reference special cases and also fixes an idle `Now`-vs-tick overlap.
- Rendering: tick labels move out of the backdrop into the live pass. Grid lines stay in the backdrop. Visibility is computed in composition by a pure `axisTicks()` function and exposed through a new `AxisTicksKey`. `GutterTag` gains `bounds`. Drawing reads the same list, so semantics and pixels match. Idle frames stay at 0.
- There is no 1-minute chart in the app. 1D is always DayChart (5m/15m bars plus Nasdaq points), and 1W–5Y use CandleChart. The scope is exactly these two charts.
- Tests:
  - Unit tests U1–U8: sweeps at, near, and between each tick and at the clamped top/bottom, for both charts, plus a random sweep.
  - Instrumented test: holds the crosshair and sweeps 40 x positions at 345/1100 dp, zh/en, on today, history, and 1M, checking semantics for overlap at each step.
- Shots: 24 full + 24 3× nearest-neighbour zoom crops. The after build runs first and records the "near a tick" x position. The before build (53aba5d worktree) then reuses that same x.

## 2. Merged-lots evidence image
- Cover is stacked (lots → calculation → merged row). Inner is side by side, with the calculation card below.
- The doc lists exact crop and highlight boxes, amber #FFB340 highlights, and the zh/en text. Output stays under 300 KB using a 256-colour PNG.
- The numbers match the 8g shots and the fixture: 160 shares, $123.88 (123.875 rounded HALF_UP by `%.2f`), 2024/06/03. The implementer must re-check them against the actual captures and report any difference.

## 3. Date formats
Out of scope and unchanged (round8g-lots-edit-table.md §6.2).
