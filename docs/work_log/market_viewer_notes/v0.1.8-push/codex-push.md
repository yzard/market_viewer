Git remote and push only. No feature work, no history rewrite, no force push, no amend, no SSH config changes, never print keys/secrets/tokens.

Repo: /home/zyin/dev/market_viewer

1. Confirm HEAD is f2eecf9 (full SHA should be f2eecf939a5a077d54145eadf62d993f0fcfc655, v0.1.8) and the working tree is clean. If not, stop and report without pushing.
2. Record the current branch name and `git remote -v`.
3. If there is no origin, add `origin git@github.com:yzard/market_viewer.git`. If origin exists and points elsewhere, `git remote set-url origin git@github.com:yzard/market_viewer.git` and record the old URL in your final message.
4. Push the current tip to origin main: if already on main, `git push -u origin main`. Otherwise `git push -u origin <localbranch>:main`. Do not force push, rewrite history, or amend.
5. If SSH auth or the push fails, stop and report the exact error. Do not retry with another auth method and do not change SSH config.

Final message: whether origin was added or updated (and the old URL if any), remote URL, local and remote branch, full pushed SHA, and any errors. Do not print secrets.
