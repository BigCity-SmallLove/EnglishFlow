package com.englishflow.core.network

import com.englishflow.core.common.AppLogger
import com.englishflow.core.common.SecretRedactor
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor

/**
 * HTTP logging interceptor configured to redact sensitive auth headers and token patterns
 * so API keys are never written to logcat even in debug builds.
 */
object RedactingHttpLogging {
    fun create(logger: AppLogger, isDebug: Boolean): Interceptor {
        if (!isDebug) {
            return Interceptor { chain -> chain.proceed(chain.request()) }
        }
        return HttpLoggingInterceptor { message ->
            logger.d("EnglishFlowHttp", SecretRedactor.redact(message))
        }.apply {
            level = HttpLoggingInterceptor.Level.BASIC
            redactHeader("Authorization")
            redactHeader("x-api-key")
            redactHeader("api-key")
            redactHeader("Cookie")
        }
    }

    /** Safe metadata interceptor for lightweight latency tracking without body dumping. */
    fun createTimingInterceptor(logger: AppLogger, isDebug: Boolean): Interceptor = Interceptor { chain ->
        val request = chain.request()
        val startNs = System.nanoTime()
        val response: Response = chain.proceed(request)
        if (isDebug) {
            val tookMs = (System.nanoTime() - startNs) / 1_000_000L
            logger.d("EnglishFlowHttp", "${request.method} ${request.url.host}${request.url.encodedPath} -> ${response.code} (${tookMs}ms)")
        }
        response
    }
}
