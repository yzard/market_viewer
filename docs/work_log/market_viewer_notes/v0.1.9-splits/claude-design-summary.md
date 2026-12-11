# Round 8i design summary — split handling (Claude Code, designer)

Spec: `/home/zyin/dev/market_viewer/docs/design/round8i-split-handling.md` (uncommitted; no app source or tests touched).
Base `52f9dfd`, v0.1.9 / versionCode 10 unchanged.

## Core change
- New persisted field `Lot.basisDate: String?` (ISO, JSON key `"basisDate"`, default `null`; LotBook version stays 2).
  Meaning: venue trade date on which the user last typed this lot's shares/cost.
- Split rule in `Lot.adjust`: apply iff `max(lot.date, basisDate ?: lot.date) < ex-date <= today` and not already in `history`.
  The lot date stays a lower bound. Ratio math, `totalCost` kept, and history are unchanged. Reverse splits use the same path.
- Same-day: a split whose ex-date equals `basisDate` is NOT applied (typed numbers are treated as post-split). Default pending confirmation.
- One shared `splitTradeDate(state, symbol, clock)` (the same expression `checkSplits` uses today) produces both the stamp and "today".

## Which actions set basisDate
- Set to today's split trade date: new lot via draft commit and via the fixed entry row; inline cost edit; inline shares edit; on-dispose flush (each only when a value actually changed).
- Changing 持仓日期: keeps an existing basis. It stamps today only when the basis is null (legacy lots), so moving the date earlier never rescales.
- Never changed by: the automatic adjustment, checkedDate stamping, dismissing the banner, reorder, delete/undo, migration. The compat shim keeps it for single-lot symbols.

## Other changes
- Remove the 3 immediate `checkSplits()` calls in LotTable (after the 2 new-lot paths and after a date change). The foreground poll trigger stays, so later splits are still applied and persisted, and they catch up whenever the app is next opened.
- `checkSplits` selects due lots and the fetch start by `splitCutoff`. A lot saved today is not fetched.

## Migration
M1 (default pending confirmation): a null basis behaves exactly like today (cutoff = lot date). Nothing is written at upgrade.
Already-adjusted lots are not reverted (open question).

## UI text
`pos_field_entry_date_helper` is not shown. Round 8g deleted it, and it no longer exists in src. No string changes. Only stale docs are fixed (data-sources.md, language.md, 8g checklist item 4).
Optional new caption wording if Zhuo wants one:
- zh 「按输入的数量与成本保存；之后发生的拆股或合股会自动调整。」
- en "Saved exactly as entered. Later splits and reverse splits adjust shares and cost automatically."

## Caveat
Quotes and charts are post-split. A backdated lot typed with pre-split numbers is now stored verbatim, and its market value is off by the split ratio. Example: NVDA 10 @ 1,184 at a mark of 140 shows 1,400 instead of 14,000.

## Tests and evidence
- Unit: T1–T15 (cutoff, typed stays, later split adjusts with total kept, same-day, reverse, idempotent, per-lot, entered/redated helpers, JSON old/new, checkSplits skip and across-days, migration, shim).
- Instrumented: I1–I4 in LotTableDeviceTest. One existing test must change: PositionFlowTest now needs `basisDate = "2024-06-05"` in its store update.
- How a split "after saving" is simulated: fake `MarketData.splits` returns a fictional ex-date 2026-12-08 event. The test clock is fixed on 2026-12-07 for the save, then `app.useReplay("2026-12-09T12:00")` moves it forward, then `checkSplits()` runs.
- Screenshots: `lots-r8i-typed-*`, `lots-r8i-split-before-*`, `lots-r8i-split-after-*` (cover/inner × zh/en), plus optional `lots-r8i-split-history-*`. Output to `~/market_viewer_notes/v0.1.9-splits/` and `docs/screenshots/v0.1.9-splits/`.

## Open questions for Zhuo (spec §11)
- Q1: should users type post-split or pre-split numbers for backdated lots?
- Q2: migration default M1.
- Q3: revert lots that were already auto-adjusted?
- Q4: ex-date same-day rule.
- Q5: should moving the date later undo an applied split?
- Q6: helper caption?
- Q7: a single-field edit while a split is pending drops that split.
- Q8: foreground-only adjustment.
