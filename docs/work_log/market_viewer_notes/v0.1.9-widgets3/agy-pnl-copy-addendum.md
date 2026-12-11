Copy change (Zhuo via 幕僚长, 2:56 AM ET): in zh, rename the P&L table column "开仓以来盈亏" to "开仓盈亏" everywhere it appears (table header, column-edit sheet, sort indicators, etc.). Do NOT change "年初至今盈亏" yet (Zhuo is choosing a shorter name) — specify that it lives in a single string resource so it is easy to change later. Include this in the round8f spec.

FINAL labels (Zhuo via 幕僚长, 2:56 AM ET) — supersede the previous copy note:
zh: "年初至今盈亏" -> "YTD盈亏"; its % column -> "YTD%". "开仓以来盈亏" -> "开仓盈亏"; its % column -> "开仓%".
en: YTD dollar column "YTD P&L"; since-open dollar column "Since open"; % columns short labels like "YTD %" and "Since open %", consistent with existing en style.
Apply everywhere: table headers, column-edit sheet, summary cards that use these labels. Keep each label in a single string resource.
