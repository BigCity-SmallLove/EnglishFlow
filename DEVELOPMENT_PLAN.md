# EnglishFlow 分阶段开发计划 (DEVELOPMENT_PLAN.md)

## Phase 0（已完成）：基础架构与可扩展骨架

- 多模块 Gradle 工程与 Version Catalog（AGP 8.9.2 / Kotlin 2.1.21 / Compose BOM 2025.05.01 / Java 17 / minSdk 26 / targetSdk 35）
- 6 个底部导航页面 + AI Tutor + Statistics + Settings Center + AI Provider CRUD + Content Sources 管理
- 首页真实本地 Dashboard（无伪造数据）
- Room 14 张表及事务与增量迁移框架（`exportSchema = true`）
- DataStore Preferences 与 Android Keystore AES-256-GCM 密钥存储
- OpenAI 兼容 AI 抽象层（LLM / STT / TTS）与分功能槽位路由
- 7 个合法公开内容源适配器与 `ContentProviderRegistry`
- 单元、DAO、序列化、MockWebServer、Navigation 与 Compose UI 测试验证

## Phase 1（当前已完成）：在线阅读、词汇智能复习、AI 阅读辅助与学习计时

- **在线阅读系统**：
  - 实测并打通 Project Gutenberg（官方 OPDS 目录 + 纯文本/EPUB 下载与版权清洗 + Gutendex 回退）、Wikimedia（官方 MediaWiki Action API 搜索/分页/全文 `explaintext` 与限流重试）及 Free Dictionary（完整音标/发音/例句/同反义词 + Room 离线缓存）。
  - 通过内部文件缓存 `filesDir/reading_cache/` 存储书籍/文章正文，`learning_contents` 保存路径、来源 URL、授权与同步状态；不伪造 CEFR 等级（默认未分级，AI 估算显式标记）。
  - 完整阅读器 (`ReaderScreen`)：字号/行距/主题持久化，阅读进度与章节保存恢复，基于 `EnglishTextTokenizer` 与 `EnglishLemmatizer` 的精确点击查词（标点/连字符/缩写/所有格），生词收藏与发音播放。
- **Vocabulary 每日复习闭环**：
  - 直接复用 `Sm2SpacedRepetitionScheduler` 与 `ReviewFeedbackMapper`，实现今日复习队列（到期复习 -> 新词 -> 可选额外练习，严格去重）、正反面词卡、音标开关、4 档评分（Again/Hard/Good/Easy）与间隔预览、事务化保存与跨日统计。
  - 接入 Free Dictionary 真人音频本地缓存播放及系统 TTS 备用，界面明确区分标注来源。
- **AI 阅读辅助与真实学习统计**：
  - 复用 `AiAssistantPort` 与默认 LLM 配置，提供单词解释、词组解析、句子分析、段落讲解、可选词汇助记及支持取消/分段断点续传的全文翻译（显式标记“AI 生成内容”）。
  - 上线 `LearningSessionTracker`（单调时钟、后台暂停、屏幕重建去重、崩溃恢复封顶、<5s 过滤）真实统计 Reading/Vocabulary 时长并更新首页 Dashboard。
- **Room v2 升级**：通过 `MIGRATION_1_2` 无损升级至 17 张表（新增 `dictionary_cache`、`ai_reading_notes`、`active_learning_sessions` 及内容/词汇扩展字段），并通过 `MigrationTestHelper` 验证。

## Phase 2（待开发）：听力、影视播放与字幕同步

- LibriVox 有声书目录拉取与 Media3 音频播放（倍速、断点续听、逐句跳转）
- SRT / WebVTT 字幕解析、双语字幕与单句 AB 循环
- 听写练习与错误记录写入 `error_records`
- 用户主动配置的 YouTube Data API v3 / 官方嵌入播放支持，以及 STT 跟读发音分析
- 词汇 FSRS 算法扩展（`VocabularyEntity.stability` / `difficulty` 字段已预留）

## Phase 3（待开发）：AI Tutor 导师与高阶统计分析

- AI 自由对话、场景角色扮演、语法纠错与表达改写
- 对话历史持久化与学习报告生成
- 学习趋势图表、语法/听写错题分布分析
