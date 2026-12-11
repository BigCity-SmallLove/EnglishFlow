package com.englishflow.core.security

/**
 * Transparent disclosure of local API key storage protections and inherent client-side boundaries.
 */
object SecurityDisclosure {
    const val KEYSTORE_PROTECTION_SUMMARY =
        "API Keys are encrypted on-device with AES-256-GCM keys managed by Android Keystore, " +
            "never hardcoded in source control, excluded from backup, and automatically redacted from logs."

    const val CLIENT_SIDE_LIMITATION_NOTICE =
        "Security Notice: Client-side key storage on a mobile device cannot achieve absolute immunity " +
            "against reverse engineering or memory inspection on rooted/compromised devices. " +
            "Use dedicated personal API keys with budget/rate limits."
}
