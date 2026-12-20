# Market Viewer

Track stocks, ETFs, and portfolio returns on Android phones and foldables.

**[Download the latest APK](https://github.com/yzard/market_viewer/releases/latest/download/market-viewer.apk)** · [All releases](https://github.com/yzard/market_viewer/releases) · Android 8.0+

- Follow regular and extended trading sessions.
- Hold and drag across a chart to inspect price and volume.
- Long-press a watchlist row to reorder. Swipe left to remove it.
- Tap the eye to hide holdings before taking a screenshot.
- Switch between English and Simplified Chinese.

## Portfolio

- Open **Account overview** to compare value, cost, returns and estimated taxes by account or symbol. Expand a row for details.
- Open **Portfolio** from the watchlist menu or tap a position on a stock’s detail page.
- Switch between **P&L** and **Est. tax**. Expand a symbol to see each lot. Use **Edit Columns** to customize each view.
- Tap the pencil, then the upload arrow. Select one or more **Charles Schwab** or **Fidelity** CSVs. Use **Auto-detect** for mixed reports and review the batch before appending.
- In **Account settings**, choose the owner and enter planned retirement withdrawals.

## Household taxes

- Tap the gear beside **Portfolio** to open **Tax Settings**. Set the tax year, filing status, residence and income before planned sales and withdrawals.
- Enter each person’s age or birth date and any retirement exclusions used outside the app.
- Joint estimates combine both spouses’ taxable gains, losses and traditional IRA and 401(k) withdrawals. New York’s $20,000 exclusion stays separate for each eligible spouse.
- Review federal, state and NYC estimates for the household, each account and each lot. Supported states include NY, NJ, CA and FL.
- Upgrading keeps your accounts and lots. Review conflicting income or residency settings before saving.

[How estimates work and what they exclude](docs/design/account-pnl.md#household-tax-estimates)

## Foldable layout

Keep the watchlist open while exploring a stock.

![Unfolded screen with the watchlist beside AMD candlesticks and volume](docs/screenshots/readme/fold-month.png)

## Phone

| Watchlist | Price and volume | Portfolio |
| --- | --- | --- |
| ![Watchlist with after-hours quotes](docs/screenshots/readme/watchlist.png) | ![AMD one-month chart](docs/screenshots/readme/month.png) | ![Example holdings and returns](docs/screenshots/readme/portfolio.png) |

## Home screen widgets

| 2×2 | 2×4 | 4×4 |
| --- | --- | --- |
| <img src="docs/screenshots/readme/widget-small.png" width="180" alt="Compact quotes"> | <img src="docs/screenshots/readme/widget-medium.png" width="320" alt="Quotes and intraday charts"> | <img src="docs/screenshots/readme/widget-large.png" width="320" alt="Full watchlist with company names"> |

Screenshots use Yahoo Finance data from December 15, 2026. Holdings are illustrative.

[Data sources](docs/data-sources.md) · [Market hours](docs/market-schedule.md) · [Screenshot privacy](docs/design/screenshot-privacy.md)

## License

[MITNC-1.0 License](LICENSE)
