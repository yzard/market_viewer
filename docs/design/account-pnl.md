# Portfolio

- The first account is **Personal** (个人投资), a taxable account. A missing account ID on a stored lot resolves to `default`. Opening Portfolio does not rewrite existing v2 lots. Older v1 positions use the existing conversion.
- The selected account persists across launches. The watchlist uses the active account. Stock detail shows a card for each account holding the symbol. Tapping a card opens Portfolio with that account selected. The watchlist, quote cache and split feed are shared.
- On a phone, use the account strip. On the inner screen, use the account list on the left. The arrow at its bottom collapses or restores the list. Tap **+** to create an account. The bottom-left close button returns to the previous screen even when the account list is collapsed. Every account can be renamed, including Personal. Lot ownership uses stable IDs. The type is fixed at creation.
- Open **Portfolio** (持仓) from the watchlist menu. The pencil opens the selected account’s editor. Use **Account settings** for the name and tax inputs, and **Edit Columns** beside the Holdings heading in P&L or estimated tax for table preferences. **Done** and Back return to the same account and scroll position. Incomplete purchases require confirmation before discard.
- P&L, taxable estimates and retirement estimates save column order, visibility, widths and sorting separately. Both estimate tables start with Symbol, Shares, Avg Cost, Since open P&L and Since open %. The symbol stays pinned. Each expanded lot shows its recorded unit cost. A symbol’s average uses total cost basis divided by total shares.
- The chevron at the right edge of the symbol column expands individual lots in Portfolio and Edit Positions. Expanded lots stay with their stock during sorting and switching between P&L and estimated tax. Account totals count only the parent rows.
- In P&L, estimated tax and Edit Positions, summary rows use the canvas color. Expanded purchases use a grouped gray background, indigo numbered labels and inset separators. The gain and loss colors still reflect the selected market convention.
- Tap a holding to review individual purchases. Deleting a lot removes that record only. Undo restores it to its account. Edit opens the lot editor.
- The eye hides account identities, tax inputs, symbols and balances. Editors and lot details are protected from screen capture.

## Schwab and Fidelity tax lots

- In the account editor, tap a stock to manage its purchases. Use the right chevron to expand numbered lots in place. The single-stock editor shows the ticker once in its title. **All lots** keeps tickers visible when purchases from multiple stocks are mixed.
- Use the upload arrow in Edit Positions or its single-symbol editor. Android opens the system file picker. The app reads one UTF-8 CSV locally. Only the ticker goes to the normal quote service.
- The Schwab title supplies the symbol and reporting date. Required columns are Open Date, Quantity, Cost/Share and Cost Basis. The Total row must reconcile both shares and cost. The file limit is 1 MiB and 5,000 purchases.
- Fidelity Tax Lots uses the symbol from the title, the download date from the footer and the Acquired, Quantity, Average cost basis and Cost basis total columns.
- A new symbol imports immediately. For an existing holding, review the account, date, shares, cost and batch counts before appending. All existing purchases and manual edits stay intact. A matching purchase date, share count and total cost trigger a warning. Confirming adds every row, including matches. Cancel preserves every record. The app rejects a different symbol in a single-stock editor, stale confirmations and incomplete files.
- Each purchase keeps its acquisition date, even if other lots share it. The report date sets the split adjustment baseline. The importer ignores Price and Market Value. The app uses its own quotes for valuation, gains and estimated taxes. The taxable account uses each lot’s cost basis and holding period. **Total Tax** adds the allocated short-term and long-term amounts for the stock.

## Estimate assumptions

Each account models a separate scenario. Summing estimates across accounts may give a different result from a joint calculation. Only priced USD holdings participate. Missing inputs or unsupported tax years leave estimates unavailable.

- **Taxable** assumes a sale at current marks. Enter AGI before this sale, treated as ordinary income. The model applies the basic standard deduction. It nets losses within the account and allocates short- and long-term taxes to profitable lots by gain. Holding for more than one year qualifies as long term. See [IRS Topic 409](https://www.irs.gov/taxtopics/tc409).
- **Traditional IRA and 401(k)** assume pre-tax funds. Enter age at withdrawal, planned distribution and taxable income before the distribution. The estimate caps the distribution at priced value, allocates it by market value and includes a possible early withdrawal tax. The estimate uses the same simplified withdrawal model for both. Check the exception option if a plan-specific exception applies. See [IRS Topic 557](https://www.irs.gov/taxtopics/tc557) and [Topic 558](https://www.irs.gov/taxtopics/tc558).
- **Roth / Tax Free** assumes qualified tax-free withdrawals.

The model uses US federal single and married filing jointly schedules for [2026](https://www.irs.gov/irb/2025-45_IRB) and [2027](https://www.irs.gov/pub/irs-drop/rp-26-35.pdf). It excludes state tax, NIIT, credits, other capital gains, loss carryovers and tax savings on a net loss.
