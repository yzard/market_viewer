# Portfolio

- The first account is **Personal** (个人投资), a taxable account. A missing account ID on a stored lot resolves to `default`. Opening Portfolio does not rewrite existing v2 lots. Older v1 positions use the existing conversion.
- The selected account persists across launches. The watchlist uses the active account. Stock detail shows a card for each account holding the symbol. Tapping a card opens Portfolio with that account selected. The watchlist, quote cache and split feed are shared.
- **Account overview** (账户总览) opens from the first button in either account list. Compare accounts or group by symbol. The allocation bar shows each share of priced USD holdings. Expand a row on the cover screen for cost and tax. **Holdings details** opens the combined P&L and tax tables. Close the overview to return to the prior account. It combines lots by symbol, weights average cost by shares and sums allocated tax once per lot. Missing estimates leave a dash and a partial-total warning. Expand a symbol for account rows and tap one to open its account. This read-only view leaves the watchlist selection unchanged.
- On a phone, use the account strip. On the inner screen, use the account list on the left. The arrow at its bottom collapses or restores the list. Tap **+** below the last account or at the end of the phone strip to create an account. The **×** in the Portfolio header returns to the previous screen. When the list is collapsed, **×** stays at the top of the rail. Every account can be renamed, including Personal. Lot ownership uses stable IDs. The type is fixed at creation.
- Open **Portfolio** (持仓) from the watchlist menu. The pencil opens the selected account’s editor. Use **Tax Settings** beside the Portfolio title for family and individual inputs, **Account settings** for ownership and plan details, and **Edit Columns** beside the Holdings heading in P&L or estimated tax for table preferences. **Done** and Back return to the same account and scroll position. Incomplete purchases require confirmation before discard.
- P&L, taxable estimates and retirement estimates save column order, visibility, widths and sorting separately. Both estimate tables start with Symbol, Shares, Avg Cost, Since open P&L and Since open %. Edit Columns can also show open date, price and market value. The symbol stays pinned. Each expanded lot shows its recorded unit cost. A symbol’s average uses total cost basis divided by total shares.
- The chevron at the right edge of the symbol column expands individual lots in Portfolio and Edit Positions. Expanded lots stay with their stock during sorting and switching between P&L and estimated tax. Account totals count only the parent rows.
- In P&L, estimated tax and Edit Positions, summary rows use the canvas color. Expanded purchases use a grouped gray background, indigo numbered labels and inset separators. The gain and loss colors still reflect the selected market convention.
- Tap a holding to review individual purchases. Deleting a lot removes that record only. Undo restores it to its account. Edit opens the lot editor.
- The eye hides account identities, tax inputs, symbols and balances. Editors and lot details are protected from screen capture.

## Schwab and Fidelity tax lots

- In the account editor, tap a stock to manage its purchases. Use the right chevron to expand numbered lots in place. The single-stock editor shows the ticker once in its title. **All lots** keeps tickers visible when purchases from multiple stocks are mixed.
- Use the upload arrow in Edit Positions or its single-symbol editor. Choose **Charles Schwab** (Lot Details), **Fidelity** (Tax Lots) or **Auto-detect** to mix both formats. Select one or more UTF-8 CSVs in Android. Files are parsed locally. The app refreshes quotes after import.
- The Schwab title supplies the symbol and reporting date. Required columns are Open Date, Quantity, Cost/Share and Cost Basis. The Total row must reconcile both shares and cost. The file limit is 1 MiB and 5,000 purchases.
- Fidelity Tax Lots uses the symbol from the title, the download date from the footer and the Acquired, Quantity, Average cost basis and Cost basis total columns.
- Multi-file imports always require confirmation. Review each symbol, report date, lot count, shares and cost. Matches against current lots or earlier files in the same selection trigger a warning. A malformed file, mismatched brokerage or symbol, changed account or stale holding cancels the entire append. The single-stock editor only accepts reports for that symbol.
- A single CSV for a new symbol imports immediately. For an existing holding, review the account, date, shares, cost and batch counts before appending. All existing purchases and manual edits stay intact. A matching purchase date, share count and total cost trigger a warning. Confirming adds every row, including matches. Cancel preserves every record. The app rejects a different symbol in a single-stock editor, stale confirmations and incomplete files.
- Each purchase keeps its acquisition date, even if other lots share it. The report date sets the split adjustment baseline. The importer ignores Price and Market Value. The app uses its own quotes for valuation, gains and estimated taxes. The taxable account uses each lot’s cost basis and holding period. **Total Tax** adds the allocated short-term and long-term amounts for the stock.

## Household tax estimates

- **Household**. Open the gear in Portfolio. Choose a year, single or [married filing jointly](https://www.irs.gov/publications/p501), the residence and estimated annual AGI before all modeled sales and withdrawals. Enter the income baseline once. The year controls the rate schedule. Prices and lot holding periods reflect the current market session.
- **Taxpayer**. Each person has an optional date of birth, default age at withdrawal and external retirement amounts. An explicit account age takes precedence, followed by the personal default and age at the end of the tax year. Enter the age at distribution for a midyear eligibility change. External figures apply to one year. Switching the year resets the external amounts.
- **Account**. Select Me or Spouse, or Joint for jointly owned taxable investments. Select the withdrawal amount and relevant exceptions for each plan. Each withdrawal is capped at priced USD holdings. Single filing excludes joint and spouse accounts. An existing Separate account remains independent until reassigned. Qualified Roth withdrawals are exempt.
- **Migration**. The optional household profile lives alongside original account fields. A read never rewrites lots, owners, IDs or account settings. The editor lists original income and residency values before the first save. It seeds AGI from an existing AGI, or approximates it from positive retirement taxable income plus the basic deduction. Zero taxable income defaults to zero AGI. Check this estimate before saving. Conflicts and ambiguous legacy amounts require review. Only include amounts outside the modeled accounts.
- **Privacy**. Hidden positions remove the settings action and estimates. The settings dialog blocks screen capture. Changes remain local until Save. Cancel or Back offers to discard an edited draft.

### From household to lot

1. Simulate sales across all included taxable accounts. Classify each lot using its purchase anniversary and offset short- and long-term losses across accounts. See [IRS Topic 409](https://www.irs.gov/taxtopics/tc409).
2. Apply the standard deduction once. Combine net short gains and traditional distributions as ordinary income. Stack net long gains on top. Compute the increase over the baseline tax.
3. Allocate the ordinary increase by withdrawal and net short gain weights. Allocate each capital gain component to profitable lots in that category. Attribute any [IRA](https://www.irs.gov/taxtopics/tc557) or [401(k)](https://www.irs.gov/taxtopics/tc558) early distribution tax to the plan that triggered it.
4. Compute incremental resident taxes across both account types. Weight allocations by positive net gains and withdrawals after NY exclusions or NJ basis, then by profitable lots or retirement market value. These allocations are estimates for comparing accounts. Cumulative rounding keeps the cents aligned with the household total.
5. The tax footer and settings preview show the household result. Incomplete input or unavailable USD quotes can make the result partial.

The model uses US federal single and married filing jointly schedules for [2026](https://www.irs.gov/irb/2025-45_IRB) and [2027](https://www.irs.gov/pub/irs-drop/rp-26-35.pdf). It excludes NIIT, most credits, other capital gains, loss carryovers and tax savings on a net loss.

### Retirement settings

- Both 401(k) types default to a withdrawal age of 59½. The 55 shortcut changes age only. Confirm eligibility separately for the [separation from service exception](https://www.irs.gov/retirement-plans/retirement-topics-significant-ages-for-retirement-plan-participants).
- A [Roth 401(k)](https://www.irs.gov/retirement-plans/plan-participant-employee/retirement-topics-designated-roth-account) shows a qualified withdrawal at 59½ or later with five tax years confirmed. Earlier or unconfirmed withdrawals have no estimate. Death, disability and rollover timing require separate review.

### Resident tax on traditional withdrawals

Use the pre-sale, pre-withdrawal state income override if federal AGI differs from NY or California AGI or NJ gross income. The app defaults to federal AGI for a shared residence. NYC credits and California phaseouts use the federal baseline.

- [NY and NYC](https://www.tax.ny.gov/forms/current-forms/it/it201i.htm) share a $20,000 annual pension exclusion per person from age 59½. Enter NY AGI after earlier exclusions and record only your own exclusion already used outside the linked plans. Confirm periodic payments for a private 401(k). Eligible IRA lump sums qualify. The model assumes pre-retirement contributions and excludes special government pension treatment.
- [NJ](https://www.nj.gov/treasury/taxation/njit7.shtml) uses total income before exclusions, filing status, eligibility at year-end and other qualifying taxable pensions. Enter the [already-taxed part](https://nj.gov/treasury/taxation/pdf/pubs/tgi-ee/git2.pdf) of this distribution separately. Use [Worksheet D](https://www.nj.gov/treasury/taxation/pdf/current/1040i.pdf) to identify eligible other income. Estimates recalculate relief on both sides of $100,000, $125,000 and $150,000. The model assumes the owner's eligibility applies to entered pension income, omits the special exclusion for people never eligible for Social Security, and counts age-65 exemptions per eligible person.
- California generally taxes pre-tax distributions. Confirm any [early distribution exception](https://www.ftb.ca.gov/forms/2026/2026-3805p-instructions.html) separately from federal relief. Florida has no individual income tax.
- [Qualified Roth IRA distributions](https://www.irs.gov/publications/p590b) are exempt in the supported jurisdictions. The Roth / Tax Free account assumes qualification. Partial basis, early Roth conversions and nonqualified earnings need a separate calculation.

### Full-year resident estimates

The default is federal only. A common residence uses one local estimate. For different residences the federal estimate remains joint. Local projections use separate single brackets and individual state income baselines, assigning half of jointly owned gains to each person. This approximation omits cross-state credits, part-year moves and special filing elections.

- [New York](https://www.tax.ny.gov/pdf/2026/inc/it2105i_2026.pdf) uses the standard deduction, progressive rates and high-income recapture. [New York City](https://www.tax.ny.gov/forms/html-instructions/2026/it/it201i-2026.htm) adds resident tax and school tax credits, using federal AGI as a proxy for income on line 69.
- [New Jersey](https://www.nj.gov/treasury/taxation/pdf/current/1040i.pdf) applies gross income thresholds, personal exemptions and progressive rates.
- [California](https://www.ftb.ca.gov/about-ftb/newsroom/tax-news/2026/10.html) uses standard deductions, progressive rates, [personal credit phaseout](https://spidell.com/spidellweb/public/editorial/cat/1026-tax-rates-2026.pdf) and the [1% surcharge](https://www.ftb.ca.gov/forms/2026/2026-540-es-instructions.pdf) on taxable income above $1 million.
- [Florida](https://floridarevenue.com/faq/Pages/FAQDetails.aspx?faqid=1466) has no individual income tax.

2027 projections retain 2026 local assumptions with [updated lower NY rates](https://www.tax.ny.gov/forms/publications/2027/wt/nys50-t-nys-127.htm). Estimates omit part-year residency, cross-state credits, local basis differences, dependents and itemized deductions.
