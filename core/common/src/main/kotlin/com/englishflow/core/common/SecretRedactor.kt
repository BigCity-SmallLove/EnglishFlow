package com.englishflow.core.common

/**
 * Sanitizes logs and user-visible error messages to ensure API keys, Bearer tokens,
 * and authorization headers are never leaked.
 */
object SecretRedactor {
    private const val REDACTED = "[REDACTED]"

    private val bearerRegex = Regex("""(?i)(Bearer\s+)[A-Za-z0-9._\-+/=]{6,}""")
    private val skTokenRegex = Regex("""\bsk-[A-Za-z0-9_\-]{6,}""")
    private val keyParamRegex = Regex("""(?i)(api[_-]?key|token|secret|authorization)(\s*[=:]\s*)([^\s&"',}]+)""")
    private val jsonKeyRegex = Regex("""(?i)("(?:api_?key|token|secret|authorization)"\s*:\s*")([^"]+)(")""")

    fun redact(input: String, explicitSecrets: Collection<String> = emptyList()): String {
        if (input.isEmpty()) return input
        var output = input
        for (secret in explicitSecrets) {
            if (secret.length >= 4) {
                output = output.replace(secret, REDACTED)
            }
        }
        output = bearerRegex.replace(output) { "${it.groupValues[1]}$REDACTED" }
        output = skTokenRegex.replace(output, REDACTED)
        output = keyParamRegex.replace(output) { "${it.groupValues[1]}${it.groupValues[2]}$REDACTED" }
        output = jsonKeyRegex.replace(output) { "${it.groupValues[1]}$REDACTED${it.groupValues[3]}" }
        return output
    }
}
