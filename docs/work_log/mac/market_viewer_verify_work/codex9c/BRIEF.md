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
App may be open on the 编辑持仓 · AAPL form (keyboard possibly up). Press BACK to dismiss without saving, return to main list.

## REMAINING WORK
A. Item 8 idle CPU/frames: with app foreground, untouched, run ~60 s windows on (1) main list (two-pane list+detail), (2) detail chart view of NVDA, (3) P&L page (更多 → 盈亏). For each: `dumpsys gfxinfo <pkg> reset`, wait 60 s untouched, read Total frames rendered + janky; /proc/<pid>/stat utime+stime delta / CLK_TCK / seconds -> % of one core. Save idle_list.txt, idle_detail.txt, idle_pnl.txt + gfxinfo dumps, and one shot each (70-, 71-, 72-).
B. Item 2 exact alarm: `appops get info.zhuoyin.marketviewer SCHEDULE_EXACT_ALARM`; `dumpsys alarm | grep -A8 marketviewer` (record type, window, whenElapsed/maxWhenElapsed); `dumpsys alarm` history lines for `info.zhuoyin.marketviewer.ALARM`. Then, with screen on and app in background on the home screen, watch `logcat` for ~6 min for `updateAppWidgetView`/`AppWidget` lines for id 54 and alarm deliveries, and record scheduled vs actual fire times (ET). Save exact_alarm_followup.txt.
C. Item 4 banner: just confirm no yellow offline/stale banner on a normal open (force-stop + launch, shot 73-). Do NOT turn on airplane mode.
D. Item 3 news: search the detail pane / menus once more for a news panel or article list (新闻/News). If found, tap one article, confirm default browser opens and `logcat -d | grep FATAL` has nothing for the package; BACK to app. If not found, say "news not present in UI".
E. Cleanup: remove the AAPL throwaway POSITION only (shot 74- of 编辑持仓 showing only IBKR+NVDA). Settings (更多 → 设置): Theme = 跟随系统 / Follow System, Language = 跟随系统 / Follow System, Invert (颜色反转) off, widget refresh interval 15 分钟. Shot 75- of settings. Verify watchlist order is still exactly the list above (scroll list, read content-desc "TICKER, name, price, %").
F. Restore screen settings as above, reset device_state, confirm `settings get` values and `dumpsys device_state` has mOverrideState=Optional.empty. Pull base.apk and confirm sha256.
G. Write /Users/zyin/dev/market_viewer_verify_0.1.9b_shots/CODEX_REPORT.md with: per-task results + numbers, exact-alarm findings, idle fps/CPU numbers, final watchlist order, final positions list, final settings values, sha256, any bugs, and the list of files you created. Be factual; every claim must cite a file in the folder.
