package com.example.returna.data

enum class NotificationType { MATCH, MESSAGE, SYSTEM }

/**
 * An alert shown on the Alerts screen, stored in the Supabase "notifications" table.
 * The database creates these automatically (see supabase/schema.sql).
 */
data class AppNotification(
    val id: Long,
    val title: String,
    val message: String,
    val type: NotificationType,
    val isRead: Boolean,
    val timestamp: Long,
    /** Item to open when tapped, if any. */
    val itemId: Long?,
    /** Chat to open when tapped, if any. */
    val chatUserId: String?
)
