package com.example.network

import com.example.BuildConfig

object SecretsConfig {

    private const val DEFAULT_BACKEND_URL = "https://smartlinkng.com.ng/"
    private const val DEFAULT_SUPABASE_URL = "https://jfvleuwdipugzbjzslct.supabase.co/"
    private const val DEFAULT_SUPABASE_ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImpmdmxldXdkaXB1Z3pianpzbGN0Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3ODkwNjk1ODUsImV4cCI6MjEwNDY0NTU4NX0.yUp92Wf9syzhSjqdpz-3oF-fraGqxuhj-b7c7HSH4DM"

    val apiBaseUrl: String
        get() = normalizeBaseUrl(BuildConfig.SMARTLINK_API_BASE_URL) ?: DEFAULT_BACKEND_URL

    val displayBackendHost: String
        get() = apiBaseUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')

    val supabaseUrl: String?
        get() {
            val raw = BuildConfig.SUPABASE_URL.trim()
            if (raw.isEmpty() || raw.contains("your-project", ignoreCase = true) || raw.contains("YOUR_")) {
                return DEFAULT_SUPABASE_URL
            }
            return normalizeBaseUrl(raw)
        }

    val supabaseAnonKey: String?
        get() {
            val raw = BuildConfig.SUPABASE_ANON_KEY.trim()
            if (raw.isEmpty() || raw.startsWith("YOUR_", ignoreCase = true)) {
                return DEFAULT_SUPABASE_ANON_KEY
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
