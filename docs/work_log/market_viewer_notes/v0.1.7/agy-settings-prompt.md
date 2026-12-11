Continue the market_viewer v0.1.7 design pass in /home/zyin/dev/market_viewer. You already finished the 2x2/2x4 session-subtitle work (round6-v017.md, widgets.md, mockups). Do NOT rewrite those sections. Docs only, no Kotlin, no git push/remotes, leave uncommitted. Prefer installed skills.

ADD-ON for the same v0.1.7 design pass (do not start a new version; do not rewrite the widget-subtitle work). If you have already written widget docs, APPEND this as a new section in docs/design/round6-v017.md and a short settings note.

SETTINGS: every pick-one option becomes a single row with a dropdown on the right, same pattern as the v0.1.6 "Widget refresh interval" row (ExposedDropdown / menu). That includes:
- Theme (Light / Dark / Follow System)
- Language (Follow System / English / 简体中文)
- and any other pick-one setting you find (list them). Leave toggles (e.g. invert colors) as toggles.

Keep the iOS-style grouped inset lists. When the menu is closed, the selected value is visible on the right of the same row (e.g. "Theme          Dark ▾" or the same typography as Widget refresh: label left, current value + chevron right). Opening the row shows the option menu; choosing one applies immediately and dismisses. Exact dp, type, menu width, and bilingual strings. Confirm this is the same control as widget refresh (reuse that component).

Mockups (both themes if easy; at least dark + one light):
- settings-dropdowns-dark, settings-dropdowns-light (closed rows showing Theme, Language, Widget refresh interval each as a single row with the current value on the right)
- settings-theme-menu-dark (Theme menu open)

Update language.md / design-spec if the Theme and Language rows were previously radio groups. Append 4–6 lines to ~/market_viewer_notes/v0.1.7/agy-summary.md.
