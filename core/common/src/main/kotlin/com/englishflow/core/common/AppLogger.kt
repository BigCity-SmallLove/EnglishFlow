package com.englishflow.core.common

enum class LogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR,
}

/** Platform-agnostic structured logging interface. */
interface AppLogger {
    fun d(tag: String, message: String)
    fun i(tag: String, message: String)
    fun w(tag: String, message: String, throwable: Throwable? = null)
    fun e(tag: String, message: String, throwable: Throwable? = null)
}

/**
 * Logging wrapper that automatically redacts sensitive token patterns before delegating.
 */
class RedactingAppLogger(
    private val delegate: AppLogger,
) : AppLogger {
    override fun d(tag: String, message: String) {
        delegate.d(tag, SecretRedactor.redact(message))
    }

    override fun i(tag: String, message: String) {
        delegate.i(tag, SecretRedactor.redact(message))
    }

    override fun w(tag: String, message: String, throwable: Throwable?) {
        delegate.w(tag, SecretRedactor.redact(message), throwable)
    }

    override fun e(tag: String, message: String, throwable: Throwable?) {
        delegate.e(tag, SecretRedactor.redact(message), throwable)
    }
}

/** Simple stdout/no-op fallback logger useful in pure JVM unit tests. */
class NoOpAppLogger : AppLogger {
    override fun d(tag: String, message: String) = Unit
    override fun i(tag: String, message: String) = Unit
    override fun w(tag: String, message: String, throwable: Throwable?) = Unit
    override fun e(tag: String, message: String, throwable: Throwable?) = Unit
}
