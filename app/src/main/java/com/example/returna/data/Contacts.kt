package com.example.returna.data

/** A student account, stored in the Supabase "profiles" table. */
data class Profile(
    val id: String,
    val name: String
)

/** One row on the Messages screen: the latest message with another student. */
data class Conversation(
    val otherUserId: String,
    val otherName: String,
    val lastMessage: String,
    val lastFromMe: Boolean,
    val timestamp: Long
)
