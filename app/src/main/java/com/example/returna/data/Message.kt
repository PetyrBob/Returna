package com.example.returna.data

/** One chat message, stored in the Supabase "messages" table. */
data class Message(
    val id: Long,
    val senderId: String,
    val receiverId: String,
    val text: String,
    /** True when the signed-in user sent it. */
    val fromMe: Boolean,
    val timestamp: Long
)
