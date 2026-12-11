package com.englishflow.feature.vocabulary

import com.englishflow.core.model.AudioSourceType
import com.englishflow.core.model.WordMnemonic
import org.json.JSONArray
import org.json.JSONObject

internal object VocabularyTextParsers {
    fun parseStringList(rawJson: String?): List<String> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("[")) return listOf(trimmed)
        return runCatching {
            val array = JSONArray(trimmed)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrElse { emptyList() }
    }

    fun parseMnemonic(raw: String?): WordMnemonic? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) {
            return WordMnemonic(rawAiText = trimmed)
        }
        return runCatching {
            val obj = JSONObject(trimmed)
            val examples = parseJsonArray(obj.optJSONArray("examples"))
            val phrases = parseJsonArray(obj.optJSONArray("phrases"))
            val synonyms = parseJsonArray(obj.optJSONArray("synonyms"))
            WordMnemonic(
                chineseMnemonic = obj.optString("chineseMnemonic"),
                examples = examples,
                phrases = phrases,
                synonyms = synonyms,
                nuanceComparison = obj.optString("nuanceComparison"),
                rawAiText = obj.optString("rawAiText").ifBlank { trimmed },
            )
        }.getOrElse {
            WordMnemonic(rawAiText = trimmed)
        }
    }

    private fun parseJsonArray(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                val item = array.optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }

    fun audioSourceLabel(sourceType: AudioSourceType): String = when (sourceType) {
        AudioSourceType.HUMAN_CACHED -> "真人发音（已缓存）"
        AudioSourceType.HUMAN_RECORDING -> "真人发音"
        AudioSourceType.SYSTEM_TTS -> "系统合成语音 (TTS)"
        AudioSourceType.UNAVAILABLE -> "暂无可用发音"
    }
}
