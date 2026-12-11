# Codex brief: market_viewer 0.1.9b device verification, Round 9c REMAINDER (Galaxy Z Fold 8)

You drive adb yourself. adb = `/opt/homebrew/bin/adb -s RFGL80ME0WA`. Helpers in ~/dev/market_viewer_verify_work/: `a.sh` (adb wrapper), `shot.sh NAME` (screencap of active display -> PNG+JPG in shots folder), `ui.sh` (uiautomator dump, prints `[bounds] 'text' 'desc'`), `idle.sh` (NOTE: it writes to the 0.1.8 folder; copy it and change D= to the 0.1.9b folder before use).
Shots/logs folder: /Users/zyin/dev/market_viewer_verify_0.1.9b_shots/  (already contains shots 01–62 from earlier work; do NOT delete them; number your new files 70+).
Inner display id 4630947004648141459 (2448x1848), cover 4630947123231501204. Package info.zhuoyin.marketviewer. Report times in America/New_York (phone clock is UTC+8; use `TZ=America/New_York date`).

## Installed build (already done, do not reinstall)
APK ~/dev/market_viewer_verify_work/market-viewer-0.1.9b-debug.apk, 12,867,193 bytes, sha256 0cfbf05a83e6fb42b1612de86f9ef3d9b651eaed82f22d618aa8fc837ced1772. Installed; pulled base.apk matched. Just re-confirm with `pm path` + pull + shasum at the end.

## HARD RULES
- NEVER enter the phone PIN. If the keyguard/PIN pad appears, stop device work, restore settings you can, and report "locked".
- No repo changes, no git push. Don't touch any eBay/Amazon folder. Don't contact anyone.
- Zhuo's REAL data: watchlist order must stay exactly `QQQ,IBKR,NVDA,SPCX,TSLA,BTC-USD,AMD,GOOG,AAPL,AMZN,META,VOO,ANT`. Positions IBKR 16744 sh (avg $11.58) and NVDA 6400 sh (avg $5.29) must NOT be edited or removed. Do not remove/reorder any watchlist ticker.
- The ONLY throwaway data is an AAPL position of 1 share @ $350 (added by the previous tester). You must remove that position at the end (menu 更多 → 编辑持仓 → tap AAPL row → 移除). Keep AAPL in the watchlist (it was there before).
- Keep screen awake during testing: `svc power stayon true`. At the end restore: `settings put system screen_off_timeout 30000`, `svc power stayon false` then `settings put global stay_on_while_plugged_in 2`, `settings put system accelerometer_rotation 0`, `cmd device_state state reset` (no override left).
- Text input: the Gboard IME may be in Pinyin; if `input text` produces Chinese, long-press spacebar and pick English (US). Do not change system IME settings permanently beyond that.

## Current state when you start
The previous Codex run finished A (idle metrics) and most of B (alarms); see CODEX_REPORT.md in the shots folder. Do NOT redo A or B. adb disconnected at ~02:05 ET; it is back now. First check the keyguard: if PIN pad shows, stop and report "locked".

## REMAINING WORK (do only these)
C. Banner: force-stop + launch the app; confirm no yellow offline/stale banner (shot 80-). Do NOT use airplane mode.
D. News: look once for a news panel/article list (新闻/News) in the detail pane and menus. If present, tap one article, confirm default browser opens and `logcat -d | grep -i FATAL` shows nothing for the package, BACK. If absent, record "news not present in UI" (shot 81-).
E. Cleanup: remove ONLY the AAPL position (更多 → 编辑持仓 → tap AAPL row → 移除); shot 82- showing only IBKR 16744 + NVDA 6400. Keep AAPL in the watchlist. Settings (更多 → 设置): Theme 跟随系统, Language 跟随系统, Invert off, widget refresh 15 分钟 (shot 83-). Verify full watchlist order equals the list in HARD RULES (scroll and read content-desc); save final_watchlist_order.txt.
F. Restore screen settings, `cmd device_state state reset`, confirm values (save final_settings.txt). Pull base.apk (`pm path info.zhuoyin.marketviewer`) and shasum -a 256 it; save final_apk_sha.txt.
G. Append a section "## Cleanup run" to CODEX_REPORT.md with factual results citing files.
