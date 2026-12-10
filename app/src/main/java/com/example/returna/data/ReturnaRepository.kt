package com.example.returna.data

import android.content.Context
import android.net.Uri
import com.example.returna.data.remote.ReturnaApi
import com.example.returna.data.remote.Session
import com.example.returna.data.remote.SignUpResult
import com.example.returna.data.remote.SupabaseClient
import com.example.returna.data.remote.SupabaseException
import com.example.returna.util.ImageStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Single place the ViewModel talks to for data:
 * Supabase (cloud) for posts, photos, chat and alerts, and DataStore (phone) for settings.
 */
class ReturnaRepository(private val context: Context) {

    private val prefs = UserPreferences(context)
    private val client = SupabaseClient(prefs)
    private val api = ReturnaApi(client)

    val isConfigured: Boolean get() = client.isConfigured
    val session: StateFlow<Session?> = client.session
    val onboarded: Flow<Boolean> = prefs.onboarded
    val darkMode: Flow<Boolean> = prefs.darkMode

    private fun myId(): String =
        session.value?.userId ?: throw SupabaseException("Please sign in again.", 401)

    // ---------------------------------------------------------------- Auth

    suspend fun restoreSession() = client.restoreSession()

    suspend fun signIn(email: String, password: String) {
        client.setSession(api.signIn(email, password))
    }

    /** Returns true if signed in right away, false if the user must confirm their email first. */
    suspend fun signUp(name: String, email: String, password: String): Boolean =
        when (val result = api.signUp(name, email, password)) {
            is SignUpResult.SignedIn -> {
                client.setSession(result.session)
                true
            }
            SignUpResult.NeedsEmailConfirmation -> false
        }

    suspend fun signOut() {
        try {
            api.signOut()
        } catch (_: Exception) {
            // Even if the server can't be reached, forget the session on this phone.
        }
        client.setSession(null)
    }

    // ------------------------------------------------------------ Profiles

    suspend fun myName(): String = api.fetchProfiles(setOf(myId())).firstOrNull()?.name ?: "Student"

    suspend fun updateMyName(name: String) = api.updateProfileName(myId(), name)

    suspend fun profileNames(ids: Collection<String>): Map<String, String> =
        api.fetchProfiles(ids).associate { it.id to it.name }

    // --------------------------------------------------------------- Items

    suspend fun items(): List<Item> = api.fetchItems()

    suspend fun item(id: Long): Item? = api.fetchItem(id)

    suspend fun reportItem(
        title: String,
        description: String,
        category: Category,
        status: ItemStatus,
        location: String,
        dateMillis: Long,
        photo: Uri?
    ) {
        val imageUrl = photo?.let { uri ->
            val jpeg = ImageStorage.compressForUpload(context, uri)
            api.uploadItemPhoto(myId(), jpeg)
        }
        api.createItem(title, description, category, status, location, dateMillis, imageUrl)
    }

    suspend fun markRecovered(item: Item) = api.updateItemStatus(item.id, ItemStatus.CLAIMED)

    suspend fun deleteItem(item: Item) {
        api.deleteItem(item.id)
        item.imageUrl?.let { url ->
            try {
                api.deleteItemPhoto(url)
            } catch (_: Exception) {
                // The post is gone; a leftover photo file is harmless.
            }
        }
    }

    // ------------------------------------------------------------- Messages

    suspend fun conversation(otherId: String): List<Message> = api.fetchConversation(myId(), otherId)

    suspend fun sendMessage(otherId: String, text: String) = api.sendMessage(otherId, text)

    suspend fun conversations(): List<Conversation> = api.fetchConversations(myId())

    // -------------------------------------------------------- Notifications

    suspend fun notifications(): List<AppNotification> = api.fetchNotifications()

    suspend fun markRead(id: Long) = api.markNotificationRead(id)

    suspend fun markAllRead() = api.markAllNotificationsRead(myId())

    suspend fun markChatRead(otherId: String) = api.markChatNotificationsRead(myId(), otherId)

    suspend fun deleteNotification(id: Long) = api.deleteNotification(id)

    // ------------------------------------------------------------- Settings

    suspend fun setOnboarded(value: Boolean) = prefs.setOnboarded(value)

    suspend fun setDarkMode(value: Boolean) = prefs.setDarkMode(value)
}
