# EnglishFlow 架构设计 (ARCHITECTURE.md)

## 1. 分层与模块边界

EnglishFlow 采用 **MVVM + Clean Architecture** 多模块结构，共 19 个 Gradle 模块：

```
:app
 ├── :feature:home        (首页 Dashboard 与最近学习直达)
 ├── :feature:movies      (Phase 2 影视模块骨架)
 ├── :feature:reading     (在线书库目录 + 全功能英语阅读器 + AI 辅助面板)
 ├── :feature:listening   (Phase 2 听力模块骨架)
 ├── :feature:vocabulary  (词库检索/即时查词 + 每日 SM-2 闪卡复习页)
 ├── :feature:ai_tutor    (AI 对话配置入口与独立页)
 ├── :feature:statistics  (学习统计概览)
 ├── :feature:settings    (个人中心、设置、AI Provider CRUD、内容源管理)
 ├── :data ──▶ :domain ──▶ :core:model, :core:common
 │    ├── :core:database  (Room v2 / 17 张表 + MIGRATION_1_2 + schemas JSON)
 │    ├── :core:datastore (Preferences + 阅读器字体/行距/主题偏好)
 │    ├── :core:network   (Gutenberg OPDS/Txt、MediaWiki API、FreeDict、OpenAI 兼容接口)
 │    └── :core:security  (Android Keystore AES-256-GCM)
 └── :core:ui (含 PronunciationPlayer 发音控制器), :core:testing
```

### 严格边界约束

1. **纯 Kotlin 领域层 (`:domain`, `:core:model`, `:core:common`)**：不依赖 Android Framework、Room 或 Retrofit；文本分词/词形还原（`EnglishTextTokenizer` / `EnglishLemmatizer`）、分段切片（`TextChunker`）、评分映射（`ReviewFeedbackMapper`）与学习计时状态机（`LearningSessionTracker`）均位于纯 Kotlin 层，可直接高速单元测试。
2. **UI 层隔离 (`:feature:*`)**：只依赖 `:domain`、`:core:model`、`:core:common` 与 `:core:ui`，禁止直接访问 `:data`、`:core:database`、`:core:network` 或 `:core:security`。
3. **数据访问统一**：UI 通过 ViewModel 调用 `:domain` UseCase，再由 `:data` Repository 与 `ReadingEngineImpl` 协调 Room、文件缓存（`ReadingFileCache`）、DataStore、Network 与 Security。
4. **模型隔离**：网络 DTO（`core/network/dto`）、数据库实体（`core/database/entity`）与领域/核心模型（`core/model`）相互独立，通过 `:data/mapper` 显式转换。

## 2. 统一错误、日志与学习计时机制

- `AppError`（`:core:common`）统一表示 `Network`、`Timeout`、`Http`、`Unauthorized`、`RateLimited`、`Serialization`、`Database`、`Security`、`Validation`、`UnsupportedFeature`、`ProviderUnavailable`、`Unknown`。
- `AppResult<T>` 与 `runCatchingResult` 严格重抛 `CancellationException`，避免破坏协程结构化并发。
- `SecretRedactor` 与 `RedactingAppLogger` / `RedactingHttpLogging` 自动脱敏 `sk-...`、`Bearer ...`、`api_key` 等敏感字段。
- `LearningSessionTracker` + `AndroidClockProvider`：基于单调时钟 `elapsedRealtimeMillis()` 统计学习经过秒数，通过 `MainActivity` (`ON_START`/`ON_STOP`) 与 `EnglishFlowApplication` (`recoverStaleCheckpoint`) 实现前后台暂停、重建去重、模块切换防重叠与崩溃上限保护。

## 3. 核心契约与实现 (`:domain/feature/` 与 `:domain/ai/`)

- `ReadingEngineContract` -> `ReadingEngineImpl`（已实现：目录/文件缓存 `filesDir/reading_cache/`、阅读进度读写与全部进度观察）
- `SpacedRepetitionScheduler` & `Sm2SpacedRepetitionScheduler` + `ReviewFeedbackMapper`（已实现：SM-2 4 档映射 `Again/Hard/Good/Easy` 与每日队列/复习落盘）
- `AiAssistantPort` -> `DefaultAiAssistantPort`（已扩展并在阅读与词库上线：单词/词组/句子/段落/可恢复分段全文翻译/词汇助记）
- `VideoPlaybackContract` & `SubtitleParserContract`（Movies Phase 2 预留）
- `ListeningEngineContract`（Listening Phase 2 预留）
- `AiTutorContract`（AI Tutor Phase 3 预留）
- `StatisticsAggregationContract`（Statistics 高阶图表预留）
