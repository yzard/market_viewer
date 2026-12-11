Continue market_viewer v0.1.6 design in /home/zyin/dev/market_viewer. Docs only under docs/design/** and update docs/refresh.md. No Kotlin, no git push/remotes, leave uncommitted.

Read docs/design/refresh-v016.md and docs/refresh.md. Append an "Incremental updates" section covering Zhuo's rules:

1. Default: on every foreground tick fetch ONLY the live quote batch (and optionally latest chart point / last-sale). Do NOT refetch full chart history, key statistics, 52W, or other static fields. Merge price/change/last-sale into the already-loaded snapshot.
2. UI: update only affected bits (list row price/change/sparkline, detail header quote, latest 1D point/last candle, position P&L). Never rebuild the watchlist, remount detail, or redraw the whole chart on a routine tick.
3. Unchanged quote → no-op (no state emit).
4. Clarification: do NOT skip a redraw when needed. If a new point would be clipped, mis-scaled, or misleading (sharp spike/drop outside current chart scale), rescale axes and redraw the visible path. Spec the trigger (e.g. new high/low outside the padded visible range by ≥1% or outside axis labels → rescale). Table: unchanged = no-op; small in-scale move = last-point merge; out-of-scale = rescale/redraw. Full history refetch stays on the slower cadence already in refresh-v016 (60–120s), not every tick.

Also add a short "Fetch vs reuse" table to docs/refresh.md. Append 4–6 lines to ~/market_viewer_notes/v0.1.6/agy-summary.md. Prefer installed skills. Done when both docs are updated.
