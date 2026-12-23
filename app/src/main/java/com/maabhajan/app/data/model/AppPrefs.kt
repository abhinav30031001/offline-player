package com.maabhajan.app.data.model

enum class AppLanguage {
    HINDI,
    ENGLISH
}

data class AppPrefs(
    val language: AppLanguage = AppLanguage.HINDI,
    val fontScale: Float = 1.0f,
    val repeatOne: Boolean = false,
    val morningBellEnabled: Boolean = false,
    val morningBellHour: Int = 6,
    val morningBellMinute: Int = 30
) {
    fun nextFontScale(): Float = when {
        fontScale < 1.1f -> 1.15f
        fontScale < 1.25f -> 1.3f
        else -> 1.0f
    }
}
