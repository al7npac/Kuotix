package com.kuotix.app.core.network

import com.kuotix.app.BuildConfig

object SupabaseConfig {
    val url: String = BuildConfig.SUPABASE_URL.trimEnd('/')
    val anonKey: String = BuildConfig.SUPABASE_ANON_KEY
    val restUrl: String get() = "$url/rest/v1"
    val authUrl: String get() = "$url/auth/v1"
    val functionsUrl: String get() = "$url/functions/v1"

    fun isConfigured(): Boolean = url.isNotBlank() && anonKey.isNotBlank()
}
