# Round 8g design summary — P&L 开仓日期 column (v0.1.9, base f497711)

Spec: `/home/zyin/dev/market_viewer/docs/design/round8g-pnl-open-date.md`

Mockups: `docs/design/mockups/round8g-*.html` + `mockups/png/round8g-*.png`. There are 8: default cover zh/en, default inner zh/en, edit sheet cover zh/en, sorted cover zh (scrolled, 代码 frozen), sorted inner en.

Design only. No app source or tests were changed, nothing was committed, and nothing was pushed.

## Decisions
1. **Single line:** the symbol cell shows only the ticker (16sp Bold). The "2/10 开仓" / "今日开仓" line is deleted, along with the strings `pnl_tag_opened_today` and `pnl_tag_opened_on` (en + zh).
2. **Compact rows:** data row min height goes from 56 to **48 dp**, with 4 dp vertical cell padding. The header stays **44 dp**, and horizontal padding and fonts do not change. 48 dp keeps the full-row tap target at the Android minimum, and 44 dp was rejected. With 6 holdings this saves 48 dp; with 20 it saves 160 dp. Cover and inner widths behave the same.
3. **New column `open_date`:**
   - Enum `OPEN_DATE` sits between `AVG_COST` and `PRICE`, which gives the default order 代码|持股数量|均价|开仓日期|价格|…
   - Label: `pnl_col_open_date` = 开仓日期 / Opened, one resource for all surfaces.
   - Widths: 96/64/140 dp, sized from Roboto measurements.
   - Format: zh `2026/02/10`, en `Feb 10, 2026`. Compact fallbacks are `26/02/10` and `2/10/26`.
   - Today shows `今日`/`Today` (new string `pnl_open_date_today`). Invalid or missing dates show `—` in tertiary.
   - Style: right-aligned, 13sp Medium tnum, secondary gray. TalkBack speaks the full long date.
   - Data: `Holding.openDate` is a body property parsed strictly from `position.entryDate`.
   - Sort key is the epoch day. Ascending means oldest first, nulls are always last, and ties break by symbol A→Z. This reuses the existing comparator.
   - The 编辑列 sheet needs no code change.
4. **Migration:**
   - Schema `version` goes from 1 to 2. The key name stays `pnlTable.v1`.
   - **Important catch:** 8f's codec has `encodeDefaults = false`, so every existing payload has **no** `"version"` key. A missing version must decode as 1. New writes use `encodeDefaults = true`.
   - For legacy payloads whose raw order lacks open_date, it is inserted right after avg_cost, wherever avg_cost is. It is forced visible with no width override, and hidden columns, widths and sort are kept. If avg_cost is absent, it is re-appended first and open_date goes after it.
   - For v2 payloads it is never re-inserted. A v2 payload missing it gets it appended at the end.
   - The migration is idempotent. Corrupt data falls back to defaults. Future versions are treated as current.
   - The spec includes 18 migration test cases (M1–M18).

## Existing tests the implementer must update
- `PnlTableTest`: the expected order now includes open_date, expected version is 2, and the sort arrays need "ABCZ" inserted at index 3.
- `PnlTableDeviceTest`: change `repeat(2)` to `repeat(3)` for `pnlColUp_price`, and the drag deltas from -270/-440 to -366/-536.
- Shot output moves to `round8g/` with the prefix `pnl-r8g-*` (16 shots).

## Watch-outs
- On the cover (345 dp), 价格 drops to a 21 dp peek, because of the requested column order.
- `IdleRedrawTest` may need a 4th swipe to reach "Since open %", since the table is 96 dp wider.
