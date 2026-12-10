package com.example.returna.navigation

/** Every destination in the app's navigation graph. */
object Routes {
    const val ONBOARDING = "onboarding"
    const val AUTH = "auth"
    const val MESSAGES = "messages"
    const val HOME = "home"
    const val SEARCH = "search"
    const val ALERTS = "alerts"
    const val PROFILE = "profile"
    const val REPORT = "report"

    const val ITEM_ID_ARG = "itemId"
    const val ITEM = "item/{$ITEM_ID_ARG}"
    fun item(id: Long) = "item/$id"

    const val USER_ID_ARG = "userId"
    const val CHAT = "chat/{$USER_ID_ARG}"
    fun chat(userId: String) = "chat/$userId"

    /** Screens that show the bottom navigation bar. */
    val topLevel = setOf(HOME, SEARCH, ALERTS, PROFILE)
}
