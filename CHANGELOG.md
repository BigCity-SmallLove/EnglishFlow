# 变更日志 (CHANGELOG.md)

## [0.2.0] - Phase 1 在线阅读、词汇每日复习与 AI 阅读辅助完成

### Added
- 在线阅读与缓存链路：打通 Project Gutenberg（OPDS 目录、纯文本/EPUB 解析及 Gutendex 后备）、Wikimedia（MediaWiki Action API 搜索/分页/全文 `explaintext` 与 429/503 重试）及 Free Dictionary（词典查询与 Room 离线缓存），大文本正文字段落盘至应用内部缓存目录 `filesDir/reading_cache/`。
- 阅读器与查词交互：完善 `ReadingScreen` / `ReadingViewModel`（搜索、CEFR 等级筛选、来源筛选、收藏、同步状态）及 `ReaderScreen` / `ReaderViewModel`（字号/行距/主题调节、章节与段落阅读位置恢复、保留原文的 `EnglishTextTokenizer` / `EnglishLemmatizer` 点击查词、加入生词本、生词收藏及 `PronunciationPlayer` 在线/缓存音频播放与明确标注的 TTS 备用）。
- Vocabulary 每日复习系统：复用 `Sm2SpacedRepetitionScheduler` 与 `ReviewFeedbackMapper`，实现 `BuildDailyReviewQueueUseCase`（到期词 + 新词 + 额外练习去重队列）、`VocabularyReviewScreen` / `VocabularyReviewViewModel`（卡片翻转、正面音标开关、音频来源区分、4 档评分与间隔预览、Room 事务更新 `vocabulary` / `vocabulary_reviews` / `daily_statistics` 及可选 AI 助记）与 `VocabularyScreen` 快捷查词栏。
- AI 阅读辅助与学习时长统计：扩展 `AiAssistantPort`（`DefaultAiAssistantPort`、`AiReadingAssistantUseCase`）实现单词、词组、句法分析、段落讲解与可取消/断点续翻的长文本分段翻译，统一标注 AI 生成标识；基于 `LearningSessionRepositoryImpl` 接入单调时钟 `LearningSessionTracker`（联动 `MainActivity` 生命周期与 `EnglishFlowApplication` 断点恢复），驱动 `HomeScreen` 实时展示今日阅读时长、单词复习时长、复习进度及新学词汇数。

### Changed
- 数据库升级至 Room Version 2（14 张表扩展至 17 张表，新增 `dictionary_cache`、`ai_reading_notes`、`active_learning_sessions`），通过显式 `MIGRATION_1_2` 无损升级并保留既有 Phase 0 用户数据。
- 更新 `EnglishFlowNavHost` 新增 `READER`（`reader/{contentId}`）与 `VOCABULARY_REVIEW`（`vocabulary_review?extraPractice={extraPractice}`）导航路由；同步更新 `README.md`、`ARCHITECTURE.md`、`DEVELOPMENT_PLAN.md`、`DATABASE_SCHEMA.md` 及 `CONTENT_SOURCES.md`。

### Verified
- 运行 20 个测试套件共 67 项自动化测试（含 Room 1 -> 2 迁移测试、DAO 事务测试、MockWebServer 网络适配器/超时/错误测试、AI 分段与取消测试、SM-2 队列与跨日统计测试、会话状态恢复测试及 Robolectric Compose UI 测试），67/67 全部通过（0 失败，0 跳过），完成 `:app:assembleDebug` 并通过 `aapt2` 与 `apksigner` 签名校验。

## [0.1.0] - Phase 0 基础框架完成

### Added
- 创建 19 模块 Clean Architecture + MVVM Android 工程，使用 Gradle Version Catalog 管理全部稳定依赖。
- 实现单 Activity + Navigation Compose 架构与 6 个底部导航入口（Home / Movies / Reading / Listening / Vocabulary / My），以及独立页面 AI Tutor、Statistics、Settings Center、AI Providers、Content Sources。
- 实现基于本地 Room 数据的首页 Dashboard（学习时长、目标、进度、连续天数、待复习词数、最近内容与记录、快捷入口），零伪造模拟数据。
- 完成 Room `EnglishFlowDatabase`（14 张完整实体表、外键、索引、事务支持、Schema JSON 导出及显式迁移机制）。
- 完成 Jetpack DataStore 偏好存储与 Android Keystore AES-256-GCM 密钥存储，附带日志与错误信息自动脱敏机制。
- 完成 OpenAI 兼容 AI 服务抽象（LLM / STT / TTS）、服务商完整增删改查、模型列表拉取/手填、连接测试与按功能分配模型。
- 完成 7 个公开内容源适配器与 `ContentProviderRegistry`，明确区分公开 API、仅官方网页入口与待配置源。
- 补全 9 大类自动化测试（单元测试、UseCase、Repository、Room DAO、序列化、MockWebServer AI/Content 适配器、Navigation、Compose UI、安全脱敏）并产出可安装 Debug APK。
