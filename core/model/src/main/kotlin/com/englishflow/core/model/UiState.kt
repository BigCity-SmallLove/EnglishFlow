package com.englishflow.core.model

/** Generic UI state representation for all screens. */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data object Empty : UiState<Nothing>
    data class Error(
        val message: String,
        val errorCode: String? = null,
        val isRetryable: Boolean = true,
    ) : UiState<Nothing>
}
