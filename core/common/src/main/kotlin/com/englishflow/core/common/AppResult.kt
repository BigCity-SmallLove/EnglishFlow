package com.englishflow.core.common

import kotlinx.coroutines.CancellationException

/**
 * Functional result wrapper preserving typed [AppError] failures across layers.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>
    data class Error(val error: AppError) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(value))
    is AppResult.Error -> this
}

inline fun <T, R> AppResult<T>.flatMap(transform: (T) -> AppResult<R>): AppResult<R> = when (this) {
    is AppResult.Success -> transform(value)
    is AppResult.Error -> this
}

fun <T> AppResult<T>.getOrNull(): T? = (this as? AppResult.Success)?.value

/**
 * Runs [block] while strictly rethrowing [CancellationException] so structured concurrency
 * is never broken by exception handling.
 */
inline fun <T> runCatchingResult(
    errorMapper: (Throwable) -> AppError = { throwable ->
        AppError.Unknown(
            userMessage = SecretRedactor.redact(throwable.message ?: "Unexpected error"),
            technicalDetail = SecretRedactor.redact(throwable.toString()),
            causeThrowable = throwable,
        )
    },
    block: () -> T,
): AppResult<T> = try {
    AppResult.Success(block())
} catch (ce: CancellationException) {
    throw ce
} catch (t: Throwable) {
    AppResult.Error(errorMapper(t))
}
