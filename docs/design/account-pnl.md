# Accounts and P&L

- The first account is **Personal** (个人投资), a taxable account. A missing account ID on a stored lot resolves to `default`. Opening P&L does not rewrite existing v2 lots. Older v1 positions use the existing conversion.
- The selected account persists across launches. P&L, Edit Positions and the stock detail card use its lots. The watchlist, quote cache and split feed are shared.
- On a phone, use the account strip. On the inner screen, use the account list on the left. Tap **+** to create an account. The gear edits its name and tax inputs. The type is fixed at creation.
- Tap a holding to review individual purchases. Deleting a lot removes that record only. Undo restores it to its account. Edit opens the lot editor.
- The eye hides account identities, tax inputs, symbols and balances. Editors and lot details are protected from screen capture.

## Estimate assumptions

Each account models a separate scenario. Summing estimates across accounts may give a different result from a joint calculation. Only priced USD holdings participate. Missing inputs or unsupported tax years leave estimates unavailable.

- **Taxable** assumes a sale at current marks. Enter AGI before this sale, treated as ordinary income. The model applies the basic standard deduction. It nets losses within the account and allocates short- and long-term taxes to profitable lots by gain. Holding for more than one year qualifies as long term. See [IRS Topic 409](https://www.irs.gov/taxtopics/tc409).
- **Traditional IRA** assumes pre-tax funds. Enter age at withdrawal, planned distribution and taxable income before the distribution. The estimate caps the distribution at priced value, allocates it by market value and includes a possible early withdrawal tax. See [IRS Topic 557](https://www.irs.gov/taxtopics/tc557).
- **Roth / Tax Free** assumes qualified tax-free withdrawals.

The model uses US federal single and married filing jointly schedules for [2026](https://www.irs.gov/irb/2025-45_IRB) and [2027](https://www.irs.gov/pub/irs-drop/rp-26-35.pdf). It excludes state tax, NIIT, credits, other capital gains, loss carryovers and tax savings on a net loss.
