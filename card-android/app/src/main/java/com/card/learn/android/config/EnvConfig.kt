package com.card.learn.android.config

import com.card.learn.android.BuildConfig

object EnvConfig {
    val baseURL: String = BuildConfig.BASE_URL
    val environmentName: String = BuildConfig.ENV_NAME

    fun getApiUrl(path: String): String = baseURL + path
}

object AppKey {
    const val TOKEN = "token"
    const val USER_INFO = "user_info"
    const val STATS = "stats"
    const val SELECTED_MAJOR_ID = "selected_major_id"
    const val SELECTED_MAJOR_NAME = "selected_major_name"
    const val ENVIRONMENT = "environment"
    const val REMINDER_ENABLED = "reminder_enabled"
    const val REMINDER_HOUR = "reminder_hour"
    const val REMINDER_MINUTE = "reminder_minute"
}

object AppPageSize {
    const val CARDS = 20
    const val FEEDBACK = 10
    const val MY_CARDS = 10
    const val COMMENTS = 10
}
