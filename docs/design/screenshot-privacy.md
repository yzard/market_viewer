# Android screenshot privacy

Android [reports a screenshot after capture](https://developer.android.com/about/versions/14/features/screenshot-detection). The callback misses some capture methods and cannot rewrite a screenshot. The normal Market Viewer window sets FLAG_SECURE before rendering its first frame. Android can reject a capture or blank the protected surface, including during screen recording.

Tap the open eye to hide positions. This updates the existing Compose tree in MainActivity. The eye changes in place, with no activity transition, back-stack entry or banner. The selected ticker, chart range and scroll states remain in the current screen. Watchlist rows reserve the same height and sidebar space in either mode. The masked portfolio has its own scroll state so that four placeholder rows cannot reset the real table’s scroll anchor.

Keep FLAG_SECURE while applying the masked model. After the next hardware frame is submitted, allow capture. On Android 8 and 9 use frame metrics for the new draw. When revealing positions, set FLAG_SECURE first and keep rendering dots through another frame before showing any private fields. Cancel outdated requests when taps reverse direction. The app never reads or rewrites gallery images.

| Surface | Safe screenshot behavior |
| --- | --- |
| Watchlist and foldable sidebar | Use only watchlist quotes. Use four dots for each private value on every row, including the extended-session share badge. |
| Detail from list or search | Keep the public ticker, market chart, statistics and news. Use the same placeholder whether held or not. |
| P&L and Edit Positions | Keep headings and show four fixed rows of dots. Mask ticker symbols, dates, totals and individual values. Omit gain colors, drafts and position-specific messages. |
| Lot sheet, date picker, split history and discard dialogs | Private dialogs use protected windows. Keep the draft state but omit the editor cells while hidden. |
| Watchlist removal | Use the generic message without confirming a retained position. |
| Launcher widgets | Show the watchlist and public quotes. They run in the launcher and cannot inherit the activity flag. Keep personal positions out of widget layouts. |

Hidden mode builds a new MarketState for each update. Its placeholder has fixed content independent of the holdings. No original position pixels, text, blur or underlying editable layer are included. Public watchlist membership, selected quotes and user-entered search text remain visible. This does not protect existing screenshots, external cameras, compromised devices or third-party keyboards.

For device checks, use synthetic positions on an isolated installation. Try a normal capture, then tap the open eye, capture again, open P&L and Edit Positions, and inspect detail. Repeat on narrow and wide displays. Verify that the normal window remains protected after showing positions again and that the same positions are still present. Screenshot automation that previously captured the main window through the system will now see a blank surface or a denied capture.
