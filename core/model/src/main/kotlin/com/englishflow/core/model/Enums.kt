package com.englishflow.core.model

import kotlinx.serialization.Serializable

/** Supported online and local learning content categories. */
@Serializable
enum class ContentType {
    READING,
    VIDEO,
    AUDIO,
    DICTIONARY,
    LEARNING_COURSE,
}

/** Common European Framework of Reference (CEFR) proficiency levels. */
@Serializable
enum class CefrLevel {
    A1,
    A2,
    B1,
    B2,
    C1,
    C2,
    UNKNOWN,
}

/** Capabilities exposed by a specific learning content item or source. */
@Serializable
enum class ContentFeature {
    READING_TEXT,
    AUDIO_PLAYBACK,
    VIDEO_PLAYBACK,
    SUBTITLES,
    BILINGUAL_SUBTITLES,
    DICTIONARY_LOOKUP,
    AI_EXPLANATION,
    EXTERNAL_WEB_ONLY,
    OFFLINE_CACHE,
}

/** AI provider functional capability families. */
@Serializable
enum class AiCapability {
    LLM,
    STT,
    TTS,
}

/** Feature slots allowing users to assign distinct AI providers/models per task. */
@Serializable
enum class AiFeatureSlot {
    DEFAULT,
    READING_EXPLAIN,
    VOCABULARY_ASSISTANT,
    AI_TUTOR,
    PRONUNCIATION_FEEDBACK,
    TRANSLATION,
}

/** App appearance theme selection. */
@Serializable
enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/** App UI localization preference. */
@Serializable
enum class AppLanguage {
    SYSTEM,
    ZH_CN,
    EN,
}

/** Top-level learning modules recorded in session history and statistics. */
@Serializable
enum class LearningModule {
    HOME,
    MOVIES,
    READING,
    LISTENING,
    VOCABULARY,
    AI_TUTOR,
}

/** Categorized learner mistake types for dictation, speaking, and AI Tutor review. */
@Serializable
enum class ErrorCategory {
    GRAMMAR,
    VOCABULARY,
    SPELLING,
    PRONUNCIATION,
    DICTATION,
}

/** Targets that can be bookmarked into Favorites. */
@Serializable
enum class FavoriteTargetType {
    CONTENT,
    VOCABULARY,
    SENTENCE,
}

/** Supported subtitle formats for video and audio synchronization. */
@Serializable
enum class SubtitleFormat {
    SRT,
    WEBVTT,
}

/** Spaced-repetition scheduling algorithm options. */
@Serializable
enum class ReviewAlgorithm {
    FSRS,
    SM2,
}

/** Local cache state of downloadable reading content. */
@Serializable
enum class ContentCacheStatus {
    METADATA_ONLY,
    CACHED,
    FAILED,
}

/** Reading canvas visual theme options. */
@Serializable
enum class ReaderTheme {
    SYSTEM,
    SEPIA,
    PAPER_GRAY,
    DARK,
}

/** Learner difficulty feedback choices shown during vocabulary review cards. */
@Serializable
enum class ReviewFeedback {
    AGAIN,
    HARD,
    GOOD,
    EASY,
}

/** Provenance of word pronunciation audio so UI distinguishes human recordings from TTS. */
@Serializable
enum class AudioSourceType {
    HUMAN_RECORDING,
    HUMAN_CACHED,
    SYSTEM_TTS,
    UNAVAILABLE,
}

/** Categories of persisted AI reading & vocabulary notes. */
@Serializable
enum class AiNoteType {
    WORD_EXPLAIN,
    PHRASE_EXPLAIN,
    SENTENCE_ANALYSIS,
    PARAGRAPH_EXPLAIN,
    FULL_TRANSLATION,
    VOCAB_MNEMONIC,
}

/** Execution status of persisted AI outputs (especially segmented long translations). */
@Serializable
enum class AiNoteStatus {
    COMPLETED,
    PARTIAL,
    FAILED,
}
