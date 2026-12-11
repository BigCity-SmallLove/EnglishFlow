# EnglishFlow 数据库设计 (DATABASE_SCHEMA.md)

数据库：`EnglishFlowDatabase`（Room 2.7.1，当前版本 `version = 2`，`exportSchema = true`）。
Schema JSON 导出路径：
- `core/database/schemas/com.englishflow.core.database.EnglishFlowDatabase/1.json`
- `core/database/schemas/com.englishflow.core.database.EnglishFlowDatabase/2.json`

## 设计原则

1. **禁止破坏性重建**：未开启 `fallbackToDestructiveMigration()`，所有版本升级必须提供显式 `Migration`（v1 -> v2 通过 `DatabaseMigrations.MIGRATION_1_2` 升级并经 `MigrationTestHelper` 验证）。
2. **时间统一存储 UTC**：所有时间戳采用 UTC 毫秒 `Long`，展示与统计按用户本地自然日（`ClockProvider.zoneId()`）转换聚合。
3. **事务保证一致性**：学习会话记录、词汇复习提交（同时更新 `vocabulary`、`vocabulary_reviews`、`daily_statistics`）、内容批量更新与 AI 默认服务商切换均通过 `RoomTransactionRunner` 事务执行。
4. **外键索引完整**：所有外键列与高频查询列均建立数据库索引；大文本正文不作为 SQLite BLOB 长期存放，改存内部文件目录并记录路径。

## 17 张核心数据表（Room v2）

| # | 表名 | 实体类 | 主键 | 关键外键、v2 变更与索引说明 |
|---|------|--------|------|------------------------------|
| 1 | `user_settings` | `UserSettingsEntity` | `id` (固定 1) | 每日学习目标、复习目标、主题、语言 |
| 2 | `ai_providers` | `AiProviderEntity` | `id` | 索引 `capability`, `isDefault`；仅存 `secretKeyRef` 引用，不存明文密钥 |
| 3 | `content_providers` | `ContentProviderEntity` | `providerId` | 记录授权说明、访问策略、最后同步时间戳 |
| 4 | `learning_contents` | `LearningContentEntity` | `contentId` | FK `providerId -> content_providers.providerId` (`RESTRICT`)；v2 新增 `externalId`, `bodyUrl`, `localBodyPath`, `cacheStatus`, `isLevelAiEstimated`, `updatedAtUtc` |
| 5 | `subtitles` | `SubtitleEntity` | `id` | FK `contentId -> learning_contents.contentId` (`CASCADE`)；索引 `(contentId, sequenceIndex)` |
| 6 | `vocabulary` | `VocabularyEntity` | `wordId` | 唯一索引 `normalizedWord`；FK `sourceContentId` (`SET_NULL`)；v2 新增 `synonymsJson`, `antonymsJson`, `sourceTitle`, `aiMnemonicJson`, `totalReviewsCount`, `correctReviewsCount`, `audioCachePath` |
| 7 | `vocabulary_reviews` | `VocabularyReviewEntity` | `reviewId` | FK `wordId -> vocabulary.wordId` (`CASCADE`)；索引 `wordId`, `reviewedAtUtc` |
| 8 | `reading_progress` | `ReadingProgressEntity` | `contentId` | PK/FK `contentId -> learning_contents.contentId` (`CASCADE`)；v2 新增 `currentChapter` |
| 9 | `listening_progress` | `ListeningProgressEntity` | `contentId` | PK/FK `contentId -> learning_contents.contentId` (`CASCADE`) |
| 10 | `speaking_records` | `SpeakingRecordEntity` | `recordId` | FK `contentId` (`SET_NULL`), `subtitleId` (`SET_NULL`) |
| 11 | `learning_sessions` | `LearningSessionEntity` | `sessionId` | FK `contentId -> learning_contents.contentId` (`SET_NULL`)；索引 `startedAtUtc`, `module` |
| 12 | `error_records` | `ErrorRecordEntity` | `errorId` | FK `contentId -> learning_contents.contentId` (`SET_NULL`)；索引 `module`, `category`, `recordedAtUtc` |
| 13 | `daily_statistics` | `DailyStatisticsEntity` | `dateUtc` | 索引 `dateEpochDayUtc`；按本地自然日键记录各模块学习秒数、`wordsReviewed`、`wordsLearned` 与目标达成状态 |
| 14 | `favorites` | `FavoriteEntity` | `favoriteId` | 唯一索引 `(targetType, targetId)`；FK `contentId` (`SET_NULL`) |
| 15 | `dictionary_cache` *(v2 新增)* | `DictionaryCacheEntity` | `normalizedWord` | Free Dictionary 词条离线缓存，含音标、音频 URL、`meaningsJson` 与可选中文释义缓存 |
| 16 | `ai_reading_notes` *(v2 新增)* | `AiReadingNoteEntity` | `noteId` | FK `contentId -> learning_contents.contentId` (`CASCADE`)；索引 `contentId`, `(noteType, sourceTextHash)`；支持全文翻译 `PARTIAL` 分段断点记录 |
| 17 | `active_learning_sessions` *(v2 新增)* | `ActiveLearningSessionEntity` | `sessionId` | 索引 `module`；记录活动会话心跳与已累计秒数，防止进程异常终止导致时间无限累计 |
