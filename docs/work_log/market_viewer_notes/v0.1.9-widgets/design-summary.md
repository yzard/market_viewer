# v0.1.9 widgets — round 8b design summary (Design notes; agy OAuth failed)

Repo `/home/zyin/dev/market_viewer` @ `8144017` (0.1.9 / versionCode 10). The changes are docs only, under `docs/design/**`. **All files are left uncommitted. Nothing was pushed, and no remotes were touched.**

## Files
- NEW `docs/design/round8b-widget-columns.md`: the full spec (ladder, column widths, per-device sizes, the 132 dp cover proof, implementation notes, tests).
- EDIT `docs/design/round8-v019.md`: an amendment in §0 row 1, mockup rows in §0.1, and a new **§1.7** summary.
- EDIT `docs/design/widgets.md`: the v0.1.9 note, §3.6.2 sparkline and company rows, §3.6.3 ladder replaced, new **§3.6.6**, and §3.6.5 supersession.
- EDIT `docs/design/README.md`: an index row and 6 mockup rows.
- NEW mockups (HTML + `@2x` PNG, 103–153 KB each, headless Chrome, 8-bit palette):
  `widget-2x2-sparkline-sessioncol-overnight-{dark,light}`, `widget-2x2-cover-sparkline-overnight-dark`,
  `widget-2x4-sessioncol-overnight-{dark,light}`, `widget-4x4-sessioncol-overnight-dark`.
  Pre-market and post-market variants were skipped; only the glyph and tint differ.
- Generator and fit calculator (outside the repo): `tools/gen.py`, `tools/fit2.py` in this notes folder.

## Change 1 — sparkline never dropped
- The old L2/L3 (sparkline hidden) and L4 (stacked) levels are deleted. The new ladder is: L0 full → L1 drop `%` → L2 drop glyph (price tinted) → L3+ smaller fonts and gaps → the sparkline narrows only at the last level(s).
- Sparkline floors: 2×2 `20×14`, 2×4/4×4 `40dp`.
- 2×2 per device (Overnight, default watchlist, widest symbol AMZN):
  | Device | Level | Symbol / session / price sp | Spark | Session col | Price col |
  |---|---|---|---|---|---|
  | Pixel ref 168×162 | L4 | 12 / 9.5 / 12 | 28×16 | 30 | 40 |
  | Fold inner portrait 168×200 | L4 | 12 / 9.5 / 12 | 28×16 | 30 | 40 |
  | Fold inner landscape 196×156 | L2 | 14 / 10.5 / 13 | 28×16 | 33 | 48 |
  | Fold cover 152×180 | L5 | 11 / 9 / 11 | **24×15** | 29 | 35 |
  | Fold cover 132×140 | L6 | 10.5 / 9.5 (compact `668`) / 10.5 | **20×14** | 17 | 33 |
- During regular hours (no session column) fonts go back up: ref L0 at `14sp`.
- **132 dp cover:** a full-precision session price on one line needs symbol `9sp`, session `8sp`, price `9.5sp`, capsule `7.5sp`, sparkline `16dp`. The decision is L6 with a compact session price (≥100 → whole dollars; 10–100 → 1 decimal; <10 → 2 decimals). **This needs Zhuo's sign-off**, because it drops cents, not just `%` or glyph. The fallback if cents are required: the session price goes under the sparkline (not under the symbol).
- Trade-off to flag: keeping the sparkline costs the 2×2 ref symbol `14 → 12sp` while an extended session is active.

## Change 2 — right-aligned session column
- Row: `[symbol 0dp/weight 1][g1 + sessionCol, gravity end][g2][spark][g3][priceCol]`. Everything right of the symbol has a fixed width for the whole widget.
- `sessionCol` is the worst-case `tnum` digit-count template at the level: 2×2 L4 30 dp; 2×4/4×4 L0 88 dp, L1 48 dp.
- Rows without a print keep the column empty, so the sparkline does not shift. If no row has a print, the column is `GONE` widget-wide.
- 4×4 keeps the company on line 2, spanning the symbol slot and the session column. No conflict.
- 2×4/4×4 levels: L0 everywhere except the 268 dp cover (L1).

## Tests updated (spec only, round8b §9)
- `WidgetSessionLineTest`: L0 `☾ 101.25 +1.25%`, L1 `☾ 101.25`, L2–L5 `101.25`, L6 `101`.
- `WidgetFitLadderTest`: the new level and sparkline table. The chart is always VISIBLE, with width ≥ floor. The session view width is equal on every row. Rows without a print have `""` at the same width.
- `HostedWidgetTest`: the chart left edge and the session right edge are equal across rows.

## Caveats
- Bold widths were estimated as Roboto Medium × 1.03 (Roboto Bold is not installed). The 2×2 ref has a 1.4 dp margin at L4, so it may resolve to L5 (sparkline 24) on some devices. Runtime TextPaint measurement decides.
- Mockups render Bold with Chrome's synthesized bold.
