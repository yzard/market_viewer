# Portfolio

- The first account is **Personal** (个人投资), a taxable account. A missing account ID on a stored lot resolves to `default`. Opening Portfolio does not rewrite existing v2 lots. Older v1 positions use the existing conversion.
- The selected account persists across launches. The watchlist uses the active account. Stock detail shows a card for each account holding the symbol. Tapping a card opens Portfolio with that account selected. The watchlist, quote cache and split feed are shared.
- On a phone, use the account strip. On the inner screen, use the account list on the left. The arrow at its bottom collapses or restores the list. Tap **+** to create an account. The bottom-left close button returns to the previous screen even when the account list is collapsed. Every account can be renamed, including Personal. Lot ownership uses stable IDs. The type is fixed at creation.
- Open **Portfolio** (持仓) from the watchlist menu. The pencil opens the selected account’s editor. Use **Account settings** for the name and tax inputs, and **Edit Columns** beside the Holdings heading in P&L or estimated tax for table preferences. **Done** and Back return to the same account and scroll position. Incomplete purchases require confirmation before discard.
- P&L, taxable estimates and retirement estimates save column order, visibility, widths and sorting separately. Both estimate tables start with Symbol, Shares, Avg Cost, Since open P&L and Since open %. Edit Columns can also show open date, price and market value. The symbol stays pinned. Each expanded lot shows its recorded unit cost. A symbol’s average uses total cost basis divided by total shares.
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

The model uses US federal single and married filing jointly schedules for [2026](https://www.irs.gov/irb/2025-45_IRB) and [2027](https://www.irs.gov/pub/irs-drop/rp-26-35.pdf). It excludes NIIT, most credits, other capital gains, loss carryovers and tax savings on a net loss.

### Retirement settings

- Both 401(k) types default to a withdrawal age of 59½. The 55 shortcut changes age only. Confirm eligibility separately for the [separation from service exception](https://www.irs.gov/retirement-plans/retirement-topics-significant-ages-for-retirement-plan-participants).
- A [Roth 401(k)](https://www.irs.gov/retirement-plans/plan-participant-employee/retirement-topics-designated-roth-account) shows a qualified withdrawal at 59½ or later with five tax years confirmed. Earlier or unconfirmed withdrawals have no estimate. Death, disability and rollover timing require separate review.

### Resident tax on traditional withdrawals

Choose residence separately for each traditional IRA or 401(k). Existing accounts keep federal-only estimates. State and city tax are allocated by market value with the federal estimate. ETA Tax and net proceeds include all three. The change in exclusion is a change in income excluded, measured in dollars of income. A negative change means previous relief was lost.

- Enter state income before the new withdrawal. A blank uses federal taxable income plus the basic federal standard deduction, or zero for zero taxable income. This approximation can miss income thresholds. Use actual amounts when possible. NYC credits and California phaseouts use the federal proxy.
- [NY and NYC](https://www.tax.ny.gov/forms/current-forms/it/it201i.htm) share a $20,000 annual pension exclusion per person from age 59½. Enter NY AGI after earlier exclusions and record your own used amount across plans. Confirm periodic payments for a private 401(k). Eligible IRA lump sums qualify. The model assumes pre-retirement contributions and excludes special government pension treatment.
- [NJ](https://www.nj.gov/treasury/taxation/njit7.shtml) uses total income before exclusions, filing status, eligibility at year-end and other qualifying taxable pensions. Enter the [already-taxed part](https://nj.gov/treasury/taxation/pdf/pubs/tgi-ee/git2.pdf) of this distribution separately. Use [Worksheet D](https://www.nj.gov/treasury/taxation/pdf/current/1040i.pdf) to identify eligible other income. Estimates recalculate relief on both sides of $100,000, $125,000 and $150,000. The model assumes the owner's eligibility applies to entered pension income, omits the special exclusion for people never eligible for Social Security, and counts the owner's age-65 exemption only.
- California generally taxes pre-tax distributions. Confirm any [early distribution exception](https://www.ftb.ca.gov/forms/2026/2026-3805p-instructions.html) separately from federal relief. Florida has no individual income tax.
- [Qualified Roth IRA distributions](https://www.irs.gov/publications/p590b) are exempt in the supported jurisdictions. The Roth / Tax Free account assumes qualification. Partial basis, early Roth conversions and nonqualified earnings need a separate calculation.

### Full-year resident estimates

Taxable accounts default to federal only. Choose a residence in Account settings. Override the federal AGI proxy with pre-sale state AGI or NJ gross income where available. A change of residence clears the override. The incremental tax is the difference between tax before and after adding net gains. Allocate each local amount across profitable lots by gain, including both holding periods. Total Tax includes both federal components, state and city even when columns are hidden.

- [New York](https://www.tax.ny.gov/pdf/2026/inc/it2105i_2026.pdf) uses the standard deduction, progressive rates and high-income recapture. [New York City](https://www.tax.ny.gov/forms/html-instructions/2026/it/it201i-2026.htm) adds resident tax and school tax credits, using federal AGI as a proxy for income on line 69.
- [New Jersey](https://www.nj.gov/treasury/taxation/pdf/current/1040i.pdf) applies gross income thresholds, personal exemptions and progressive rates.
- [California](https://www.ftb.ca.gov/about-ftb/newsroom/tax-news/2026/10.html) uses standard deductions, progressive rates, [personal credit phaseout](https://spidell.com/spidellweb/public/editorial/cat/1026-tax-rates-2026.pdf) and the [1% surcharge](https://www.ftb.ca.gov/forms/2026/2026-540-es-instructions.pdf) on taxable income above $1 million.
- [Florida](https://floridarevenue.com/faq/Pages/FAQDetails.aspx?faqid=1466) has no individual income tax.

2027 projections retain 2026 local assumptions with [updated lower NY rates](https://www.tax.ny.gov/forms/publications/2027/wt/nys50-t-nys-127.htm). Estimates omit part-year residency, cross-state credits, local basis differences, dependents and itemized deductions.
