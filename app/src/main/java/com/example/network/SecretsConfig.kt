package com.example.network

import com.example.BuildConfig

object SecretsConfig {

    private const val DEFAULT_BACKEND_URL = "https://smartlinkng.com.ng/"

    val apiBaseUrl: String
        get() = normalizeBaseUrl(BuildConfig.SMARTLINK_API_BASE_URL) ?: DEFAULT_BACKEND_URL

    val displayBackendHost: String
        get() = apiBaseUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')

    val supabaseUrl: String?
        get() {
            val raw = BuildConfig.SUPABASE_URL.trim()
            if (raw.isEmpty() || raw.contains("your-project", ignoreCase = true) || raw.contains("YOUR_")) {
                return null
            }
            return normalizeBaseUrl(raw)
        }

    val supabaseAnonKey: String?
        get() {
            val raw = BuildConfig.SUPABASE_ANON_KEY.trim()
            if (raw.isEmpty() || raw.startsWith("YOUR_", ignoreCase = true)) {
                return null
            }
            return raw
        }

    val developerApiKey: String?
        get() {
            val raw = BuildConfig.SMARTLINK_API_KEY.trim()
            if (raw.isEmpty() || raw.startsWith("YOUR_", ignoreCase = true)) {
                return null
            }
            return raw
        }

    val isSupabaseConfigured: Boolean
        get() = supabaseUrl != null && supabaseAnonKey != null

    val hasDeveloperApiKey: Boolean
        get() = developerApiKey != null

    private fun normalizeBaseUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }
}
