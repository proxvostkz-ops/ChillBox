package com.chill.box.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val code: String, val label: String, val shortCode: String) {
    RU("ru", "Русский", "RU"),
    EN("en", "English", "EN")
}

object ChillLocale {
    @Volatile
    var current: AppLanguage = AppLanguage.RU
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.RU }

@Composable
fun tr(ru: String, en: String): String =
    if (LocalAppLanguage.current == AppLanguage.EN) en else ru

fun t(ru: String, en: String): String =
    if (ChillLocale.current == AppLanguage.EN) en else ru

fun deadlockTitle(): String = t("Ходов больше нет", "Out of moves!")

fun deadlockMessage(): String = t(
    "Я даже под хвостом поискал! Начнём заново? У меня ещё пара хитростей в запасе.",
    "I even checked under my tail! Want to try again? I’ve got a few tricks left."
)
