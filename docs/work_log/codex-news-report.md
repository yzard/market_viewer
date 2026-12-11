# market_viewer 免费股票新闻源调研

调研日期：2026-12-11。价格均为美元。调研只读取了 Android 新闻相关源码和公开网页，未修改、构建、提交或推送仓库，未读取凭据、token 或真实持仓。下文的股票代码均为公开示例。

给 Zhuo 的建议是：个人自用选 **Finnhub 公司新闻 + SEC EDGAR 公司披露**，给重点公司补上其投资者关系网站的 RSS。公开分发的免费 Android 版，则以 **SEC 披露 + 明确允许应用展示的发行方订阅源**为默认内容。X 适合做“去 X 看最新讨论”的外部入口。Polymarket 最值得加入的是独立的“相关预测市场”卡片。Ground News 适合在重大事件后比较各家报道，不适合作为免费个股数据接口。[Finnhub 公司新闻](https://finnhub.io/docs/api/company-news) · [Finnhub 使用条款](https://finnhub.io/terms-of-service) · [SEC 数据与复用说明](https://www.sec.gov/about/webmaster-frequently-asked-questions) · [Polymarket 市场数据](https://docs.polymarket.com/market-data/overview) · [Ground News 官方说明](https://ground.news/frequently-asked-questions)

## 一、X、Polymarket、Ground News 分别能提供什么

| 来源 | 能放进应用的内容 | 免费到什么程度 | 按股票代码定位 |
|---|---|---|---|
| X | 个人或机构发的帖子，以及 X 把相关帖子聚合成的新闻故事 | 外部链接不产生应用的 API 读取费。自动拉取帖子按量收费，未查到可长期依赖的免费新闻额度。[价格](https://docs.x.com/x-api/getting-started/pricing) · [新闻接口](https://docs.x.com/x-api/news/introduction) | 帖子原生支持 `$AAPL` 这类股票标签。新闻故事可以返回股票代码，但搜索参数没有单独的 `ticker=`。[帖子运算符](https://docs.x.com/x-api/posts/search/integrate/operators) · [新闻搜索参数](https://docs.x.com/x-api/news/search-news) |
| Polymarket | 事件问题、市场隐含概率、成交情况；另有免费的编辑通讯 *The Oracle* | 公开市场数据可以免密读取，有明确限流。通讯免费阅读。公开展示及再分发另受条款约束。[API 说明](https://docs.polymarket.com/getting-started/api) · [限流](https://docs.polymarket.com/api-reference/rate-limits) · [通讯](https://news.polymarket.com/about) · [条款](https://polymarket.com/tos) | 有 NVIDIA 财报等具体市场。通用搜索按文本和事件查找，未核实存在按交易所股票代码返回全部相关事件或文章的接口。[搜索文档](https://docs.polymarket.com/api-reference/search/search-markets-events-and-profiles) · [NVIDIA 财报市场示例](https://polymarket.com/predictions/nvidia-earnings) |
| Ground News | 同一事件的多家报道、报道盲点、媒体立场与所有权 | 消费者可以免费阅读部分内容。未找到给第三方 Android 应用使用的公开免费 API、调用额度或官方输出 RSS 授权。[FAQ](https://ground.news/frequently-asked-questions) · [订阅说明](https://help.ground.news/en/articles/648513) · [条款](https://about.ground.news/terms-and-conditions) | 官方自定义信息流按主题和来源设置。可用公司名找报道，未核实有证券代码过滤或稳定的股票标识。[自定义信息流](https://help.ground.news/en/articles/866177) |

### X：确实有新闻 API，帖子和新闻要分开算

已核实，`GET /2/tweets/search/recent` 查最近 7 天的帖子，每次最多 100 条。按量方案读取他人的公开帖子是每条 **$0.005**。例如，每天读取 1,000 条计费的新帖子，30 天约 **$150**，未计其他资源。官方列出的付费按量上限是每个账期 300 万条帖子读取。首次符合条件的购点可获 $20 赠额，首次自动充值最高另配 $50，均有购买条件。[帖子搜索](https://docs.x.com/x-api/posts/search/introduction) · [调用速率](https://docs.x.com/x-api/fundamentals/rate-limits) · [官方价格和赠额](https://docs.x.com/x-api/getting-started/pricing)

X 还有 `GET /2/news/search` 和 `GET /2/news/{id}`。搜索每次可取 1–100 个故事，默认回看 168 小时，最长 720 小时；搜索限流为每 15 分钟 200 次。结果可包含标题、Grok 摘要、相关帖子和股票标签。官方样例就返回了 `NBIS`。价格证据有一处差异：X 的公开主价目表没有单列新闻 GET；已合并到 Cursor 插件仓库的 X 接入指南列 **$0.005/故事**。可以据此估算预算，实际账单单价本次未核实。主表中同为 $0.005 的 `news.new` 是推送事件，不能拿它证明 GET 的单价。[新闻搜索](https://docs.x.com/x-api/news/search-news) · [含股票标签的官方样例](https://docs.x.com/x-api/news/introduction) · [限流表](https://docs.x.com/x-api/fundamentals/rate-limits) · [接入指南价格表](https://github.com/cursor/plugins/pull/231/files) · [X 主价目表](https://docs.x.com/x-api/getting-started/pricing)

就相关性而言，`$AAPL` 可精确匹配带这个标签的帖子，但会漏掉只写“Apple”的公司公告，也会收进同时罗列多个热门代码的推广帖。新闻故事可以先搜公司名，再核对返回的股票标签。以上是匹配方式的判断，没有实测准确率。Android 零预算版本可以直接打开 X 搜索或选定账号；官方也提供公开账号和列表的网页嵌入，但没有查到官方股票 RSS。若应用自行渲染帖子，需要保留作者身份、正文、时间、原帖链接及规定的交互或“View on X”，并同步删除或编辑。X 条款限制未经书面许可的抓取。[搜索运算符](https://docs.x.com/x-api/posts/search/integrate/operators) · [官方嵌入](https://help.x.com/en/using-x/embed-x-feed) · [展示要求](https://docs.x.com/developer-terms/display-requirements) · [开发者政策](https://docs.x.com/developer-terms/policy) · [X 条款](https://x.com/en/tos)

### Polymarket：事件概率和编辑报道都有，适合不同位置

Gamma 公开接口可用 `GET /public-search?q=公司名` 搜候选，再按事件 ID 或 slug（事件网址中的标识）读取详情。官方给出的每 IP、每 10 秒限额是：搜索 **350 次**、`/events` **500 次**、`/markets` **300 次**。这些是吞吐上限，官方未列按日免费篇数。以 NVIDIA 为例，“下次财报电话会会提到什么”是可跟踪的事件；市场价格表达交易者对结果的预期，不是公司已经作出该声明的证据。[公开访问](https://docs.polymarket.com/getting-started/api) · [搜索](https://docs.polymarket.com/api-reference/search/search-markets-events-and-profiles) · [按事件获取](https://docs.polymarket.com/market-data/discover-markets) · [限流](https://docs.polymarket.com/api-reference/rate-limits) · [实际事件](https://polymarket.com/event/what-will-nvidia-say-during-their-next-earnings-call)

如果 Zhuo 想读的是 Polymarket 写的文章，它确实有免费的 *The Oracle*。官方介绍的是市场动态汇总和单一事件深读，未公布逐股票覆盖或文章 API。Substack 支持出版物 `/feed` 订阅地址；本次抓取未能独立验证 *The Oracle* 的 XML 响应，因此不把它列为已测试的生产源。即使订阅成功，文章仍由作者或出版方持有权利。[The Oracle](https://news.polymarket.com/about) · [Substack RSS 说明](https://support.substack.com/hc/en-us/articles/360038239391-Is-there-an-RSS-feed-for-my-publication) · [Substack 条款](https://substack.com/tos)

Android 可以打开事件原页，网站也有官方嵌入组件。要自行显示概率，建议只收录已确认的“证券 → 事件 ID”，标出概率更新时间，并链接市场规则。不要直接把 Gamma 响应里同名的 `ticker` 字段认作交易所代码。条款禁止用爬虫抽取网页数据，对资本市场专业机构、金融科技公司、市场数据分发商的使用及向其再分发有明确的书面协议要求。个人免密查询不能替公开股票应用解决这个授权问题。[事件结构](https://docs.polymarket.com/api-reference/events/get-event-by-slug) · [官方嵌入](https://embed.polymarket.com/) · [服务条款](https://polymarket.com/tos) · [机构授权说明](https://institutional.polymarket.com/)

### Ground News：适合点开比较报道，抓取风险最明确

免费版可以比较同一事件的报道。美国 App Store 列出的读者价是：Pro **$0.99/月或 $9.99/年**；Premium **$3.99/月**，年价同时列有 **$29.99、$39.99、$44.99、$49.99**；Vantage **$9.99/月**，官网年付 **$99.99**，有 7 天试用。不能从商店列表判断哪个 Premium 年价适用于特定用户，也不能把美国 iOS 价格当成 Android 报价。关于免费阅读额度，12 月 7 日的外部核对列出最多关注 30 个主题或来源、每天 6 条 Blindspot；这是读者功能额度，本次未用账号复核。[美国商店价](https://apps.apple.com/us/app/ground-news/id1324203419) · [官网年价](https://ground.news/free-trial-landing) · [套餐功能](https://help.ground.news/en/articles/648513) · [免费额度的外部核对](https://mindgrow.io/blog/ground-news-review)

官方的 Custom Feeds 是站内功能。网上常见的 Ground News RSS 有第三方 Open RSS 生成的版本；其存在不能证明 Ground 授权第三方 App 再分发。Ground 条款第 6.1 节明确限制用机器人、蜘蛛或其他自动手段访问网站，第 3.2 节限制未经书面许可的非个人用途复制和存储。建议仅放普通外链；如要显示报道聚类、摘要或偏向图，先取得对应许可。其偏向评分针对整家媒体，用它筛选个股报道的准确性也不合适。[官方自定义信息流](https://help.ground.news/en/articles/866177) · [第三方 RSS 的来源](https://openrss.org/blog/ground-news-rss-feeds) · [Ground 条款](https://about.ground.news/terms-and-conditions) · [评分方法](https://ground.news/rating-system)

## 二、Reddit 上的人实际怎样用

这些是帖子作者或评论者的使用经验。它们能说明需求和缺点，不能证明平台整体准确率或传输速度。

| 讨论 | 原帖里值得借鉴的做法或评价 |
|---|---|
| 替换 Yahoo Finance | r/investing 的发帖人喜欢 Yahoo 的公司资料和组合功能，却想关掉首页的 “Top Stories for You”，找不到开关才考虑换应用。对 market_viewer 的启示是保留报价和公司页面，单独改善新闻选择。[原帖](https://www.reddit.com/r/investing/comments/1l2c7bo/alternatives_to_yahoo_finance_app_or_how_to/) |
| 自建股票看板或简报 | r/SideProject 的作者按关注列表合并 SEC、新闻线、Google News、X 等来源，每日盘前盘后各发一次，去重后把诉讼、监管和并购排在前面。作者还提到上游曾长期失效。评论者希望区分“查过，没有新消息”和“来源失败”。这是项目作者自述。[原帖](https://www.reddit.com/r/SideProject/comments/1xnukr4/i_got_tired_of_opening_12_tabs_before_the_market/) |
| X | r/options 有用户保留 Yahoo 的价格提醒，突发时改搜 `$ticker` 或事件词。r/Trading 有用户挑选固定快讯账号，并把快讯与评论账号分开。两帖支持“关注可信账号、按需看最新动态”的用法，没有证明开放搜索中的每条消息可靠。[r/options](https://www.reddit.com/r/options/comments/1j5u91t/appswebsites_for_real_time_news/) · [r/Trading](https://www.reddit.com/r/Trading/comments/1radyqc/what_sources_do_you_use_for_news_and_market_info/) |
| Polymarket | 有人关注盘口对新闻的反应速度，也有人观察到没有新事实时价格仍会大幅波动。一位分析工具作者明确承认，他的价格变动检测也会被挂单少或撤单触发。适合提示“这个事件值得点开”，不能由波动自动生成“突发新闻”。[r/Polymarket](https://www.reddit.com/r/Polymarket/comments/1ref19e/has_anyone_found_a_consistent_edge_on_polymarket/) · [作者对检测局限的回复](https://www.reddit.com/r/PredictionMarkets/comments/1xvhper/buying_a_polymarket_news_move_a_minute_late_lost/) |
| Ground News | 有订户喜欢 Blindspot，因为它能指出某一侧媒体很少报道的事件；另一组用户抱怨点开原文仍遇付费墙，也质疑个别来源的标签。官方同样说明原出版方可能收费。它的社区口碑更贴近“比较报道”，不是“股票快讯”。[正面体验](https://www.reddit.com/r/canadaland/comments/1kz66r4/ground_news_is_it_worth_it/) · [付费墙及标签争议](https://www.reddit.com/r/groundnews/comments/1ixzj3y/new_source_paywall/) · [官方 FAQ](https://ground.news/frequently-asked-questions) |

## 三、其他免费或常被误列为免费的选项

| 来源 | 已核实的能力、额度与限制 | 对 market_viewer 的判断 |
|---|---|---|
| Finnhub | `company-news` 接受 `symbol`、`from`、`to`，官方接口定义限定北美公司。免费档含 1 年历史新闻及后续更新。常见的 **60 次/分钟**得到第三方项目交叉印证，本次未从官方动态价格页直接读到该数值。个人计划限制非专业自用，未经书面许可不得向他人分享数据或衍生结果。[文档](https://finnhub.io/docs/api) · [官方接口定义](https://github.com/Finnhub-Stock-API/finnhub-go/blob/master/api/openapi.yaml) · [额度交叉核对](https://signal-lab.qdt.ai/datasets/finnhub) · [条款](https://finnhub.io/terms-of-service) | 个人版首选。供应商负责公司索引，应用仍需筛掉只顺带提到公司的文章。面向公众共用开发者账户供稿需要另行授权。[商业方案](https://api.finnhub.io/pricing-startups-and-enterprise) |
| SEC EDGAR | 免费、无需密钥。用 ticker 和交易所查公司登记号 CIK，再按 CIK 取 filings；也支持公司订阅。SEC 公平访问上限 **10 请求/秒**，要求标识请求方。SEC 明确说明公开 EDGAR filings 可以免费访问和复用。[数据 API](https://www.sec.gov/search-filings/edgar-application-programming-interfaces) · [映射及访问规则](https://www.sec.gov/search-filings/edgar-search-assistance/accessing-edgar-data) · [复用说明](https://www.sec.gov/about/webmaster-frequently-asked-questions) | 公开版首选。对“谁提交了哪份文件”归属最清楚；覆盖财报和重大事项，不覆盖记者采访、行业传闻或所有海外证券。[公司申报示例](https://www.sec.gov/edgar/browse/?CIK=320193&owner=exclude) |
| 公司 IR／新闻室 RSS | 一些发行方免费提供 RSS，例如 NVIDIA 的 All News、Corporate 等。可维护“发行人 → 官方 feed”的映射。发布方身份确定，内容代表公司立场。没有跨发行人的统一额度或转载许可。[NVIDIA 官方订阅目录](https://nvidianews.nvidia.com/rss) · [SEC 官方订阅目录](https://www.sec.gov/about/rss-feeds) | 对重点公司很有价值。逐家核对展示权；没有合适授权的公司可以提供新闻室外链。不要因 RSS 带图就默认有权复制图片。 |
| Marketaux | 当前官方免费价目为 **25 请求/日，每次最多 3 篇**。可按 `symbols`、交易所和实体匹配分数过滤。API 提供短摘和链接。站点条款对商业使用有限制。[价格](https://www.marketaux.com/pricing) · [筛选参数](https://www.marketaux.com/documentation) · [内容范围](https://www.marketaux.com/faq) · [条款](https://www.marketaux.com/tos) | 适合小型个人观察列表。多个股票一起请求能省额度，但三篇结果可能全属于最热门的公司。 |
| Alpha Vantage | `NEWS_SENTIMENT` 支持原生 `tickers=`，多代码表示文章须同时提及这些标的。官方文档把该端点标为 **Premium**。支持页的 **25 请求/日**适用于多数免费数据集，不能据此认定新闻免费。[新闻接口](https://www.alphavantage.co/documentation/#news-sentiment) · [免费额度说明](https://www.alphavantage.co/support/) | 有股票过滤能力，不列入零成本默认方案。 |
| Tiingo | 新闻 API 有股票标签。新闻产品页列出 Free **$0**、Power **$30/月**，两者均为内部使用；新闻历史一栏 Free 为 `N/A`、Power 为 3 个月。未核实免费账户能稳定获得可按 ticker 查询的最新新闻。公开展示另有报价。[新闻产品及分档](https://www.tiingo.com/products/news-api) · [新闻字段](https://www.tiingo.com/documentation/news) | 可以评估，不能把普通账户的免费请求额度直接当成新闻授权。 |
| NewsAPI | Developer 免费 **100 请求/日**，文章延迟 **24 小时**，可查近一个月，仅限开发测试，连内部生产环境也不包括。`/everything` 用 `q` 搜索，没有原生证券代码参数。公开价中 Business 为 **$449/月**。[价格及环境限制](https://newsapi.org/pricing) · [搜索参数](https://newsapi.org/docs/endpoints/everything) | 不适合零成本上线，也不适合个股快讯。普通词或短股票代码尤其容易误配。 |

## 四、market_viewer 目前怎样获取和展示新闻

1. **数据入口。** 全市场新闻由 `Yahoo.news()` 请求 Yahoo Finance 的 `/v1/finance/search`，参数为 `q=market`、`quotesCount=0`、`newsCount=15`。个股走 `symbolNews(symbol)`，查询词为股票代码，要求 10 条。请求发生 I/O 错误后改取 Yahoo RSS；全市场备用查询固定为 `SPY`，个股备用查询才使用该股票代码。[Yahoo.kt 获取逻辑](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/Yahoo.kt:265)
2. **解析。** JSON 解析器读取标题、链接、出版方、发布时间、缩略图和 Yahoo 的 `relatedTickers`，按链接去重。RSS 解析器读取标题、链接、时间及来源，缺来源时填 `Yahoo Finance RSS`；它不写入股票标签，`Article.symbols` 因而为空。即使按某个股票取得了 RSS，标签也没有随结果保存。[JSON 解析](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/Yahoo.kt:58) · [RSS 解析](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/FallbackSources.kt:85) · [Article 模型](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/Models.kt:28)
3. **存储和刷新。** 全市场新闻连同抓取时间写入 `Snapshot`，再以 JSON 存入 Android Preferences DataStore。5 分钟内可复用；刷新失败保留旧新闻并设置 `newsFailed`。个股新闻另走最多 12 个股票的进程内缓存，有效期也是 5 分钟，手动刷新可以跳过缓存。[缓存逻辑](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/MarketApplication.kt:24) · [快照存储](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/MarketStore.kt:226)
4. **UI 与署名。** Business News 弹层的 `All` 和股票按钮只过滤现有 `snapshot.news`；点股票不会重新查询该公司。个股详情页则在展开时取数，最多显示 8 条。行内展示出版方、时间、标题和可选图片，点击后用外部浏览器打开。弹层标题、Yahoo 品牌字样和个股折叠栏都带有固定的 Yahoo 署名。[市场页入口](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/MainActivity.kt:278) · [筛选与品牌](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/BusinessNews.kt:29) · [文章行与个股入口](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/BusinessNews.kt:164)

这解释了一个不用评价 Yahoo 编辑质量就能确认的问题：用户在市场页选某只股票，看到的是它与 15 条通用新闻的交集；走 RSS 备用路径时，这个交集甚至会因没有标签而消失。换供应商时，应一并修正取数粒度。[市场查询](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/Yahoo.kt:265) · [市场页过滤](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/BusinessNews.kt:87)

## 五、具体落地方案

以下是设计建议，缓存时间和验收指标均为建议值，未实施或实测。

1. **先把两个入口接对。** 市场页保留“大盘”和“我的关注”两个含义：大盘展示明确的市场级内容；“我的关注”合并已获取的个股条目。点某只股票或展开其详情，都读取同一份按股票缓存的结果。个人自用版从 Finnhub `GET /api/v1/company-news?symbol=AAPL&from=…&to=…` 取近期报道，并加入 SEC 披露。公开版默认走 EDGAR 和已获展示许可的 feed。如果某个证券没有可用来源，直接显示覆盖情况。[Finnhub 公司新闻](https://finnhub.io/docs/api/company-news) · [Finnhub 授权边界](https://finnhub.io/terms-of-service) · [现有个股入口](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/MarketApplication.kt:27)
2. **按发行人建立索引。** SEC 用 `company_tickers_exchange.json` 将交易所和代码映射到 CIK，再读 `data.sec.gov/submissions/CIK##########.json`。优先展示 8-K、6-K、10-Q、10-K，并用申报编号去重。IR 使用事先确认的“发行人 → feed”；Finnhub 保留返回的相关代码及查询来源。对只有公司名的结果，用全称、别名和交易所交叉确认；遇到 `CAT`、`ON` 这类普通词，不凭裸词命中。对同一发行人的多类股票，标明“发行人披露”，避免误称为某一类股票独有的新闻。SEC 自己也不保证映射文件完整准确。[SEC 映射与申报编号](https://www.sec.gov/search-filings/edgar-search-assistance/accessing-edgar-data) · [SEC submissions 格式](https://www.sec.gov/search-filings/edgar-application-programming-interfaces) · [Finnhub 字段定义](https://github.com/Finnhub-Stock-API/finnhub-go/blob/master/api/openapi.yaml)
3. **改新闻数据层，复用现有 UI。** 在 `MarketApplication` 调用 `news()`、`symbolNews()` 的位置接入新闻提供方。给文章补上“内容类型、原出版方、数据提供方、原文 URL、关联股票、关联依据”。常规报道按原文 URL 去重；同一篇同时涉及多家公司时合并标签。全市场和个股页共享同一条记录。旧快照按旧 Yahoo 来源识别，避免升级后把昨日的 Yahoo 缓存署名为 Finnhub。[现有调用位置](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/MarketApplication.kt:27) · [现有模型](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/Models.kt:28) · [现有快照写入](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/MarketStore.kt:226)
4. **让缓存既省额度，也能说明失败。** 建议按“来源 + 证券”缓存。Finnhub 首次取近 7 天，可见个股 15 分钟内复用；SEC 和 IR 每 30 分钟检查一次；证券映射每日检查一次。只有用户打开页面或主动刷新时才取数，同一个股票的并发请求合并。遇限流退避，遵守 SEC 的请求方标识和总速率限制。页面分别显示“查过，没有新消息”“上次成功更新时间”和“这一来源失败”。Finnhub 缓存只留在获许可的个人使用范围；终止订阅时，其条款要求删除对应数据。[现有缓存与错误状态](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/MarketApplication.kt:24) · [SEC 公平访问](https://www.sec.gov/search-filings/edgar-search-assistance/accessing-edgar-data) · [Finnhub 保留与删除条款](https://finnhub.io/terms-of-service)
5. **把署名放到每条内容上。** 媒体报道显示“原出版方 · 发布时间”，另列“经 Finnhub 获取”；SEC 显示“发行人名称 · 表单类型 · SEC EDGAR”，链接原始文件；IR 显示“公司新闻室 · 公司公告”。沿用外部浏览器打开原文，图片仅在有展示权时使用。市场页和详情页都移除固定 Yahoo 新闻品牌，只在确实展示 Yahoo 条目时标它。若以后增加 Polymarket，单列“预测市场 · 截至某时”，绑定经确认的事件并链接规则；X 和 Ground News 首版只做外部入口。[现有新闻标题](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/BusinessNews.kt:40) · [详情页固定署名](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/BusinessNews.kt:209) · [SEC 复用说明](https://www.sec.gov/about/webmaster-frequently-asked-questions) · [Polymarket 条款](https://polymarket.com/tos)
6. **用公开样本判断质量是否真的提高。** 建议选公开的大盘股、小盘股、容易重名的代码、ETF 和多股类公司，连续 7 天与当前 Yahoo 结果对照。人工记录四项：前五条有几条真正以该公司为主、重复几条、重大披露是否漏掉、多久能看到原始出处。本次没有带账户调用付费或受限接口，也没有做这项抽样，所以不能给出可靠的“准确率提高多少”。可以确定的收益是：公司披露能追到原件，个股可以按代码主动取数，用户也能看到每条内容到底来自谁。[现有 Yahoo 基线](/home/zyin/dev/market_viewer/src/android/app/src/main/java/info/zhuoyin/marketviewer/Yahoo.kt:265) · [SEC 原始数据](https://www.sec.gov/search-filings/edgar-application-programming-interfaces) · [Finnhub 公司新闻](https://finnhub.io/docs/api/company-news)