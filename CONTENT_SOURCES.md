# 在线内容源接入与授权说明 (CONTENT_SOURCES.md)

所有内容源均实现统一 `ContentProvider` 接口，由 `DefaultContentProviderRegistry` 注册并输出标准 `UnifiedContentItem`（含 `externalId`、`bodyUrl`、`localBodyPath`、`cacheStatus`、`license`、`attribution` 等必需字段）。

## Phase 1 在线接口核实与接入情况

| Provider ID | 名称 | 内容类型 | 接入方式与实时核实结果 | 授权、分级与缓存策略 |
|-------------|------|----------|------------------------|----------------------|
| `project_gutenberg` | Project Gutenberg | `READING` | **主通道**：官方 OPDS Atom 目录 (`gutenberg.org/ebooks/search.opds/`) 与纯文本/EPUB 下载 (`cache/epub/{id}/pg{id}.txt`)；**回退**：Gutendex JSON API（实测 `gutendex.com` 在当前环境曾出现 >20s 超时，故采用官方 OPDS 作为主通道） | 公版书籍标记 Public Domain；自动剥离 Gutenberg 版权页眉页尾并写入 `filesDir/reading_cache/`；未提供可靠 CEFR 级别时显示 `未分级` (`UNKNOWN`) |
| `wikimedia_english` | Wikimedia / Wikipedia English | `READING` | 官方 MediaWiki Action API（`w/api.php?action=query&list=search` 分页检索与 `prop=extracts\|pageimages\|info&explaintext=1` 获取完整纯文本正文），配 HTTP 429/503 指数退避重试与规范 User-Agent | CC BY-SA 4.0，保留原文 URL 与署名；搜索摘要与完整文章正文严格区分；正文写入本地文件缓存 |
| `free_dictionary` | Free Dictionary API | `DICTIONARY` | `api.dictionaryapi.dev/api/v2/entries/en/{word}` 公开 REST API（支持词形还原候选依次查找） | CC BY-SA 3.0（源自 Wiktionary）；缺失音标、音频或例句时安全降级不崩溃；词条缓存在 Room `dictionary_cache`，真人 MP3 缓存在 `cacheDir/audio_cache/`，断网可离线读取历史词条 |
| `librivox_audio` | LibriVox Public Audiobooks | `AUDIO` | `librivox.org/api/feed/audiobooks` 公开目录 API（Phase 1 保留目录适配，Media3 播放控制将在 Phase 2 接入） | Public Domain 志愿者朗读音频 |
| `bbc_learning_english` | BBC Learning English | `READING`, `AUDIO`, `LEARNING_COURSE` | **仅官方网页入口** (`WebEntryOnly`) | 受 BBC 版权保护，未提供公开内容 API，严禁爬虫抓取 |
| `news_in_levels` | News in Levels | `READING`, `AUDIO` | **仅官方网页入口** (`WebEntryOnly`) | 无公开文档化 API，不伪造接口或爬取正文 |
| `youtube_official` | YouTube Official | `VIDEO` | **待 Phase 2 配置** (`RequiresConfiguration`) | 仅允许官方 YouTube Data API v3 与官方嵌入式播放，严禁提取未授权视频流或绕过 DRM |

## 合规准则

- 绝不绕过登录、付费墙或 DRM。
- 绝不将版权不明的内容标记为公共领域。
- 不根据书名或来源自动伪造 CEFR 等级；无可靠分级时默认显示 `未分级`，仅当 AI 主动估算时标注 `(AI估算)`。
- 无真实数据时不伪造在线课程或文章正文列表。
