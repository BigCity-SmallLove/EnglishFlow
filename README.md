# EnglishFlow

> [中文说明](#中文说明) | [English](#english)

---

## <a id="中文说明"></a>中文说明

**EnglishFlow** 是一款面向个人使用、**本地优先（Local-First）**、采用模块化设计的 Android 英语学习应用，基于真实公开英语学习资源与用户自主配置的多服务商 AI 能力构建。

### 项目定位与产品参考

- 交互与学习循环借鉴 EWA、Duolingo 等优秀语言产品体验，但零商业化、零广告追踪，不复制版权课程或受保护资产。
- 全部学习进度、每日统计、生词库、词典缓存、AI 阅读笔记与活动学习会话检查点均优先保存在本地 Room 数据库与 DataStore 中。

### 已完成功能（Phase 0 + Phase 1）

- **工程架构与技术栈**：
  - 单 Activity + Navigation Compose、Material 3（深浅色适配）、MVVM + Clean Architecture，共 **19 个 Gradle 模块**（`:app`、`:domain`、`:data`、8 个 `:feature:*` 与 8 个 `:core:*`）。
  - Kotlin `2.1.21`、Jetpack Compose BOM `2025.05.01`、Hilt `2.56.2`、Room `2.7.1`（`version = 2`，17 张表，显式 `MIGRATION_1_2` 无损迁移）、DataStore `1.1.7`、Retrofit `2.11.0` / OkHttp `4.12.0`、Kotlin Coroutines `1.10.2` & Serialization `1.8.1`、AndroidX Media3 `1.6.1`、WorkManager `2.10.1`、Coil `3.1.0`。
  - Android `minSdk = 26`（Android 8.0）、`targetSdk = 35`（Android 15）、Java `17`。
- **在线阅读与文件缓存体系**：
  - **Project Gutenberg**：官方 OPDS Atom 目录检索/分页/书名与作者搜索、纯文本/EPUB 下载与版权头尾清洗，并保留 Gutendex API 回退。
  - **Wikimedia**：官方 MediaWiki Action API 搜索、分页、完整 `explaintext` 正文提取、缩略图与 CC BY-SA 4.0 署名元数据保留，含 HTTP 429/503 重试。
  - **Free Dictionary API**：查询音标、音频 URL、词性、释义、例句与同反义词；缺失字段安全降级，词条缓存在 Room `dictionary_cache`，真人 MP3 缓存在本地目录以支持离线回看。
  - 长篇正文写入应用内部缓存目录 `filesDir/reading_cache/`，`learning_contents` 表保存路径、来源 URL、授权与同步状态；不伪造 CEFR 等级，未提供可靠分级时显示 `未分级`，仅在 AI 估算时明确标注 `(AI估算)`。
- **全功能英语阅读器（`ReaderScreen`）**：
  - 支持字号、行距、阅读主题切换与持久化，支持章节/段落位置保存与断点恢复。
  - 基于 `EnglishTextTokenizer` 与 `EnglishLemmatizer` 的精确点击查词（正确处理标点、连字符、缩写、所有格，且不改写原文），支持加入生词本、生词收藏及词组输入解释。
- **Vocabulary 每日复习闭环**：
  - 基于 `Sm2SpacedRepetitionScheduler` 与 `ReviewFeedbackMapper` 构建每日队列（到期复习 -> 新学词 -> 可选额外练习，同一会话严格去重）。
  - 正反面翻转卡片、音标开关、4 档评分反馈（`Again` / `Hard` / `Good` / `Easy`）与下次复习天数预览、Room 事务落盘（`vocabulary`、`vocabulary_reviews`、`daily_statistics`）及可选 AI 助记。
  - 发音播放明确区分标注在线真人录音、离线缓存录音与系统 TTS 备用。
- **AI 阅读辅助与 BYO AI 服务**：
  - 复用 `AiAssistantPort` 与用户自主配置的 OpenAI 兼容 LLM 服务，支持单词释义、词组解析、句子分析、段落精读、生词助记及可取消/分段断点续翻的全文翻译，所有输出均明确标注“AI 生成内容”。
  - API Key 仅通过 Android Keystore AES-256-GCM 加密保存在本地私密存储，不写入源码、Git 或普通日志。
- **真实学习时长统计与首页 Dashboard**：
  - 通过单调时钟 `LearningSessionTracker` 统计 Reading / Vocabulary 真实学习时长，支持前后台暂停、页面重建去重、异常重启检查点封顶恢复与 `< 5s` 过滤，按本地自然日汇总展示至 `HomeScreen`。

### 合规与安全准则

- 绝不绕过网站登录、付费墙或 DRM，绝不抓取未授权商业站点；**BBC Learning English** 与 **News in Levels** 仅提供官方网页入口（`WebEntryOnly`）。
- 绝不在源码、Git 或日志中硬编码或泄漏任何 API Key（已内置密钥脱敏日志器与校验测试）。

### 快速构建、测试与 APK 下载

```bash
# 运行核心模块单元测试、全模块 Debug 单元测试（包含 Robolectric UI 与 Room 迁移测试）及编译 Debug APK
./gradlew :core:model:test :core:common:test :domain:test testDebugUnitTest :app:assembleDebug
```

- **已验证测试结果**：20 个测试套件 / 67 项自动化测试全部通过（67 passed, 0 failed, 0 skipped）。
- **APK 下载**：请前往本仓库的 [GitHub Releases](https://github.com/BigCity-SmallLove/EnglishFlow/releases) 页面下载已签名校验的 `EnglishFlow-v0.2.0-debug.apk`（`minSdk 26` / `targetSdk 35`）。

### 项目文档索引

- [架构设计 (`ARCHITECTURE.md`)](ARCHITECTURE.md)
- [分阶段开发计划 (`DEVELOPMENT_PLAN.md`)](DEVELOPMENT_PLAN.md)
- [数据库设计 (`DATABASE_SCHEMA.md`)](DATABASE_SCHEMA.md)
- [AI 服务配置说明 (`API_CONFIGURATION.md`)](API_CONFIGURATION.md)
- [在线内容源接入与授权说明 (`CONTENT_SOURCES.md`)](CONTENT_SOURCES.md)
- [构建与测试指南 (`BUILD_GUIDE.md`)](BUILD_GUIDE.md)
- [变更日志 (`CHANGELOG.md`)](CHANGELOG.md)

### 后续路线图（Roadmap）

- **Phase 0**（已完成）：19 模块 Clean Architecture 骨架、Navigation Compose、Room v1（14 表）、DataStore、Android Keystore、OpenAI 兼容抽象层、内容源注册表与基础测试。
- **Phase 1**（已完成）：Project Gutenberg / Wikimedia / Free Dictionary 在线阅读链路、全功能阅读器、SM-2 词汇每日复习、AI 阅读辅助、单调时钟学习计时与 Room v2（`MIGRATION_1_2` -> 17 表）。
- **Phase 2**（规划中）：LibriVox 有声书与 Media3 音频播放、SRT/WebVTT 双语字幕与单句 AB 循环、听写与错题本、用户配置的 YouTube Data API v3 / 嵌入式播放与 STT 跟读分析、词库 FSRS 调度升级。
- **Phase 3**（规划中）：AI Tutor 自由对话/角色扮演/语法纠错与多维学习趋势分析图表。

---

## <a id="english"></a>English

**EnglishFlow** is a personal, **local-first**, modular Android English learning application built around authentic public learning resources and user-configured (BYO) AI providers.

### Overview

- Takes inspiration from modern language-learning workflows (such as EWA and Duolingo) without copying proprietary content, copyrighted assets, or commercial tracking.
- All core learning progress, daily statistics, vocabulary items, offline dictionary cache, AI reading notes, and active session checkpoints are persisted locally in Room and DataStore.

### Completed Features (Phase 0 + Phase 1)

- **Architecture & Tech Stack**:
  - Single-Activity + Navigation Compose, Material 3 (Light/Dark theme), MVVM + Clean Architecture across **19 Gradle modules** (`:app`, `:domain`, `:data`, 8 `:feature:*` modules, and 8 `:core:*` modules).
  - Kotlin `2.1.21`, Jetpack Compose BOM `2025.05.01`, Hilt `2.56.2`, Room `2.7.1` (`version = 2`, 17 tables with lossless `MIGRATION_1_2`), DataStore `1.1.7`, Retrofit `2.11.0` / OkHttp `4.12.0`, Kotlin Coroutines `1.10.2` & Serialization `1.8.1`, AndroidX Media3 `1.6.1`, WorkManager `2.10.1`, Coil `3.1.0`.
  - Android `minSdk = 26` (Android 8.0), `targetSdk = 35` (Android 15), Java `17`.
- **Online Reading & File Caching**:
  - **Project Gutenberg**: Official OPDS Atom catalog search/pagination (title & author queries), plain-text/EPUB download with Gutenberg header/footer stripping, and Gutendex API fallback.
  - **Wikimedia**: Official MediaWiki Action API search, pagination, full `explaintext` article extraction, thumbnails, CC BY-SA 4.0 attribution metadata, and HTTP 429/503 retry handling.
  - **Free Dictionary API**: Fetches phonetics, audio URLs, parts of speech, definitions, examples, synonyms, and antonyms with graceful degradation for missing fields, offline Room `dictionary_cache`, and local MP3 audio caching.
  - Long reading bodies are stored inside app-private storage (`filesDir/reading_cache/`) referenced by `learning_contents`; CEFR levels are never fabricated from titles/sources (defaults to `UNKNOWN` / 未分级, or explicitly tagged as AI-estimated when generated by AI).
- **Full-Featured Reader (`ReaderScreen`)**:
  - Configurable and persisted font size, line spacing, and reader background theme, plus chapter/paragraph progress saving and restoration.
  - Non-destructive tap-to-lookup via `EnglishTextTokenizer` and `EnglishLemmatizer` (correctly handles punctuation, hyphens, contractions, and possessives without altering source text), phrase explanation dialog, add-to-vocabulary, and bookmarking.
- **Vocabulary Daily Review Loop**:
  - Reuses `Sm2SpacedRepetitionScheduler` via `ReviewFeedbackMapper` with a deduplicated priority queue (due reviews -> new words -> optional extra practice).
  - Front/back flip flashcards, toggleable front phonetic display, 4 feedback ratings (`Again` / `Hard` / `Good` / `Easy`) with next-interval previews, transactional Room persistence (`vocabulary`, `vocabulary_reviews`, `daily_statistics`), and optional AI mnemonics.
  - Pronunciation playback clearly distinguishes online human recordings, cached audio files, and system TTS fallback.
- **AI Reading Assistance & BYO AI Providers**:
  - Built on `AiAssistantPort` using the user's configured default OpenAI-compatible LLM for word explanations, phrase explanations, sentence analysis, paragraph walkthroughs, vocabulary mnemonics, and cancellable, segmented, resumable full-article translation—explicitly labeled as AI-generated content.
  - API keys are encrypted locally using Android Keystore AES-256-GCM and are never hardcoded into source code, committed to Git, or leaked in logs.
- **Real Study Time Tracking & Home Dashboard**:
  - Monotonic-clock `LearningSessionTracker` records actual Reading and Vocabulary study time with foreground/background pause handling, configuration-change deduplication, crash-recovery cap checkpoints, and `< 5s` short-session filtering, aggregated by local calendar day onto `HomeScreen`.

### Content Compliance & Security

- Zero login/paywall/DRM bypassing and zero unauthorized scraping of commercial websites; **BBC Learning English** and **News in Levels** are exposed strictly as official web entry links (`WebEntryOnly`).
- Zero hardcoded API keys in source or Git history (verified with log redaction utilities and automated security tests).

### Build, Tests & APK Download

```bash
# Run pure-JVM unit tests, full Android Debug unit tests (including Robolectric UI & Room migration tests), and assemble Debug APK
./gradlew :core:model:test :core:common:test :domain:test testDebugUnitTest :app:assembleDebug
```

- **Verified Test Results**: 20 test suites / 67 automated tests passing (67 passed, 0 failed, 0 skipped).
- **APK Download**: Download the signed `EnglishFlow-v0.2.0-debug.apk` (`minSdk 26` / `targetSdk 35`) from [GitHub Releases](https://github.com/BigCity-SmallLove/EnglishFlow/releases).

### Project Documentation

- [Architecture (`ARCHITECTURE.md`)](ARCHITECTURE.md)
- [Development Plan (`DEVELOPMENT_PLAN.md`)](DEVELOPMENT_PLAN.md)
- [Database Schema (`DATABASE_SCHEMA.md`)](DATABASE_SCHEMA.md)
- [AI Configuration (`API_CONFIGURATION.md`)](API_CONFIGURATION.md)
- [Content Sources & Licensing (`CONTENT_SOURCES.md`)](CONTENT_SOURCES.md)
- [Build & Test Guide (`BUILD_GUIDE.md`)](BUILD_GUIDE.md)
- [Changelog (`CHANGELOG.md`)](CHANGELOG.md)

### Roadmap

- **Phase 0** (Done): 19-module Clean Architecture scaffold, Navigation Compose, Room v1 (14 tables), DataStore, Android Keystore encryption, OpenAI-compatible AI abstraction, content provider registry, and baseline tests.
- **Phase 1** (Done): Project Gutenberg / Wikimedia / Free Dictionary reading pipeline, full Reader UI, SM-2 daily vocabulary review, AI reading assistance, monotonic-clock session tracking, and Room v2 (`MIGRATION_1_2` -> 17 tables).
- **Phase 2** (Planned): LibriVox audiobooks & Media3 playback, SRT/WebVTT bilingual subtitles & AB sentence loop, dictation & `error_records`, user-configured YouTube Data API v3 / official embeds, STT speaking analysis, and FSRS scheduler upgrade.
- **Phase 3** (Planned): AI Tutor free-talk/roleplay/grammar correction and advanced analytics charts.
