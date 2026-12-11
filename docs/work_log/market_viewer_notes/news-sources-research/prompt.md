你是调研员。任务：只做调研，不改任何代码。严禁修改、构建、提交或 push ~/dev/market_viewer 里的任何文件；可以只读查看该仓库，了解目前新闻是怎么获取和显示的（例如 src/android/app/src/main/java/info/zhuoyin/marketviewer/BusinessNews.kt 及相关代码）。不要读取或输出任何凭据、token、真实持仓数据。

背景：market_viewer 是 Zhuo 的 Android 股票应用（package info.zhuoyin.marketviewer），新闻目前来自 Yahoo Finance，Zhuo 觉得质量不好。Zhuo 原话：「这个新闻从yahoo finance拿过来的质量不太好, 有没有x的还有polymarket的新闻, 或者ground news的, 而且是免费的」。

请用网络搜索/抓取公开网页来核实（如果无法联网，直接说明，不要编造）。用中文写一份完整报告，回答：
1. X、Polymarket、Ground News 各自能不能作为新闻来源？是否免费？写清具体额度、价格和访问方式（官方 API、RSS、抓取）。说明放进 Android 应用的可行性，以及 ToS（服务条款）风险。
2. 去 Reddit 看看别人在股票应用或个人看板里怎么用新闻源，包括替换 Yahoo Finance 新闻的讨论，以及他们对这三个来源的评价。附上帖子链接。
3. 用哪个好？给出明确推荐。
4. 各来源的社区评价如何。
5. 能不能索引到 ticker 上：是原生支持按 ticker 过滤，还是要靠公司名或关键词匹配？准确度如何？
6. 简要列出其他免费、质量更高、能按 ticker 取新闻的选项（例如 Finnhub 免费档、SEC EDGAR、RSS、Alpha Vantage、Marketaux、Tiingo、NewsAPI 等）。
7. 最后给出一个具体的落地方案：(a) 推荐哪个或哪几个来源；(b) 如何按 ticker 获取新闻；(c) 如何接入 market_viewer（说明当前新闻代码路径：数据来源、解析、存储/缓存、UI 展示、署名/attribution），包括缓存策略和署名要求；(d) 局限性。只写方案，不实现。

要求：每个结论附来源链接；明确区分「已核实的事实」和「不确定/未核实的内容」；注明调研日期 2026-12-11。把最终报告完整输出到 stdout（最后一条消息就是完整报告）。
