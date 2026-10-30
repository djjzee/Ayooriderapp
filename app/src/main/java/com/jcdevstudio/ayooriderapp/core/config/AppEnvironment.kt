package com.jcdevstudio.ayooriderapp.core.config

import com.jcdevstudio.ayooriderapp.BuildConfig

/**
 * Single source of truth for the current AYOO environment.
 * Debug and release builds both use the online AYOO API.
 */
object AppEnvironment {
    val name: String get() = BuildConfig.APP_ENV
    val apiBaseUrl: String get() = BuildConfig.API_BASE_URL
    val isProduction: Boolean get() = BuildConfig.APP_ENV == "production"
}
