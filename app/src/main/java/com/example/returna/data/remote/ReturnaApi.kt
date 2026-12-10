package com.example.returna.data.remote

import com.example.returna.data.AppNotification
import com.example.returna.data.Category
import com.example.returna.data.Conversation
import com.example.returna.data.Item
import com.example.returna.data.ItemStatus
import com.example.returna.data.Message
import com.example.returna.data.NotificationType
import com.example.returna.data.Profile
import org.json.JSONArray
import org.json.JSONObject
import java.time.OffsetDateTime
import java.util.UUID

/** Result of signing up: either signed in right away, or the user must confirm their email first. */
sealed interface SignUpResult {
    data class SignedIn(val session: Session) : SignUpResult
    data object NeedsEmailConfirmation : SignUpResult
}

/**
 * Every Supabase call the app makes, in one place.
 * Tables and security rules are defined in supabase/schema.sql.
 */
class ReturnaApi(private val client: SupabaseClient) {

    // ------------------------------------------------------------------ Auth

    suspend fun signUp(name: String, email: String, password: String): SignUpResult {
        val body = JSONObject()
            .put("email", email)
            .put("password", password)
            .put("data", JSONObject().put("name", name))
        val json = JSONObject(client.request("POST", "auth/v1/signup", jsonBody = body.toString(), authenticated = false))
        val session = SupabaseClient.parseSession(json)
        return if (session != null) SignUpResult.SignedIn(session) else SignUpResult.NeedsEmailConfirmation
    }

    suspend fun signIn(email: String, password: String): Session {
        val body = JSONObject().put("email", email).put("password", password)
        val json = JSONObject(
            client.request(
                "POST", "auth/v1/token",
                query = listOf("grant_type" to "password"),
                jsonBody = body.toString(),
                authenticated = false
            )
        )
        return SupabaseClient.parseSession(json) ?: throw SupabaseException("Sign-in failed. Please try again.")
    }

    suspend fun signOut() {
        client.request("POST", "auth/v1/logout")
    }

    // -------------------------------------------------------------- Profiles

    suspend fun fetchProfiles(ids: Collection<String>): List<Profile> {
        if (ids.isEmpty()) return emptyList()
        val text = client.request(
            "GET", "rest/v1/profiles",
            query = listOf("select" to "id,name", "id" to "in.(${ids.joinToString(",")})")
        )
        return JSONArray(text).objects().map { Profile(it.getString("id"), it.optString("name", "Student")) }
    }

    suspend fun updateProfileName(userId: String, name: String) {
        client.request(
            "PATCH", "rest/v1/profiles",
            query = listOf("id" to "eq.$userId"),
            jsonBody = JSONObject().put("name", name).toString()
        )
    }

    // ----------------------------------------------------------------- Items

    private val itemSelect = "*,owner:profiles(name)"

    suspend fun fetchItems(): List<Item> {
        val text = client.request(
            "GET", "rest/v1/items",
            query = listOf("select" to itemSelect, "order" to "created_at.desc", "limit" to "300")
        )
        return JSONArray(text).objects().map { it.toItem() }
    }

    suspend fun fetchItem(id: Long): Item? {
        val text = client.request(
            "GET", "rest/v1/items",
            query = listOf("select" to itemSelect, "id" to "eq.$id")
        )
        return JSONArray(text).objects().firstOrNull()?.toItem()
    }

    suspend fun createItem(
        title: String,
        description: String,
        category: Category,
        status: ItemStatus,
        location: String,
        dateMillis: Long,
        imageUrl: String?
    ) {
        val body = JSONObject()
            .put("title", title)
            .put("description", description)
            .put("category", category.name)
            .put("status", status.name)
            .put("reported_as", status.name)
            .put("location", location)
            .put("date_millis", dateMillis)
            .put("image_url", imageUrl ?: JSONObject.NULL)
        client.request(
            "POST", "rest/v1/items",
            jsonBody = body.toString(),
            headers = mapOf("Prefer" to "return=minimal")
        )
    }

    suspend fun updateItemStatus(id: Long, status: ItemStatus) {
        client.request(
            "PATCH", "rest/v1/items",
            query = listOf("id" to "eq.$id"),
            jsonBody = JSONObject().put("status", status.name).toString()
        )
    }

    suspend fun deleteItem(id: Long) {
        client.request("DELETE", "rest/v1/items", query = listOf("id" to "eq.$id"))
    }

    // --------------------------------------------------------------- Storage

    /** Uploads a JPEG to item-images/<userId>/<random>.jpg and returns its public URL. */
    suspend fun uploadItemPhoto(userId: String, jpeg: ByteArray): String {
        val path = "$userId/${UUID.randomUUID()}.jpg"
        client.request(
            "POST", "storage/v1/object/$PHOTO_BUCKET/$path",
            bytes = jpeg,
            contentType = "image/jpeg",
            headers = mapOf("x-upsert" to "false")
        )
        return client.publicStorageUrl(PHOTO_BUCKET, path)
    }

    suspend fun deleteItemPhoto(publicUrl: String) {
        val path = client.storagePathFromPublicUrl(PHOTO_BUCKET, publicUrl) ?: return
        client.request("DELETE", "storage/v1/object/$PHOTO_BUCKET/$path")
    }

    // ------------------------------------------------------------- Messages

    suspend fun fetchConversation(myId: String, otherId: String): List<Message> {
        val text = client.request(
            "GET", "rest/v1/messages",
            query = listOf(
                "select" to "*",
                "or" to "(and(sender_id.eq.$myId,receiver_id.eq.$otherId),and(sender_id.eq.$otherId,receiver_id.eq.$myId))",
                "order" to "created_at.asc",
                "limit" to "500"
            )
        )
        return JSONArray(text).objects().map { it.toMessage(myId) }
    }

    suspend fun sendMessage(receiverId: String, text: String) {
        client.request(
            "POST", "rest/v1/messages",
            jsonBody = JSONObject().put("receiver_id", receiverId).put("text", text).toString(),
            headers = mapOf("Prefer" to "return=minimal")
        )
    }

    /** Latest message per person the user has chatted with, newest first. */
    suspend fun fetchConversations(myId: String): List<Conversation> {
        val text = client.request(
            "GET", "rest/v1/messages",
            query = listOf(
                "select" to "*",
                "or" to "(sender_id.eq.$myId,receiver_id.eq.$myId)",
                "order" to "created_at.desc",
                "limit" to "500"
            )
        )
        val latestPerPerson = JSONArray(text).objects()
            .map { it.toMessage(myId) }
            .distinctBy { if (it.fromMe) it.receiverId else it.senderId }
        val names = fetchProfiles(latestPerPerson.map { if (it.fromMe) it.receiverId else it.senderId }.toSet())
            .associate { it.id to it.name }
        return latestPerPerson.map { message ->
            val otherId = if (message.fromMe) message.receiverId else message.senderId
            Conversation(
                otherUserId = otherId,
                otherName = names[otherId] ?: "Student",
                lastMessage = message.text,
                lastFromMe = message.fromMe,
                timestamp = message.timestamp
            )
        }
    }

    // -------------------------------------------------------- Notifications

    suspend fun fetchNotifications(): List<AppNotification> {
        val text = client.request(
            "GET", "rest/v1/notifications",
            query = listOf("select" to "*", "order" to "created_at.desc", "limit" to "100")
        )
        return JSONArray(text).objects().map { it.toNotification() }
    }

    suspend fun markNotificationRead(id: Long) {
        client.request(
            "PATCH", "rest/v1/notifications",
            query = listOf("id" to "eq.$id"),
            jsonBody = JSONObject().put("is_read", true).toString()
        )
    }

    suspend fun markAllNotificationsRead(myId: String) {
        client.request(
            "PATCH", "rest/v1/notifications",
            query = listOf("user_id" to "eq.$myId", "is_read" to "eq.false"),
            jsonBody = JSONObject().put("is_read", true).toString()
        )
    }

    suspend fun markChatNotificationsRead(myId: String, otherId: String) {
        client.request(
            "PATCH", "rest/v1/notifications",
            query = listOf("user_id" to "eq.$myId", "chat_user_id" to "eq.$otherId", "is_read" to "eq.false"),
            jsonBody = JSONObject().put("is_read", true).toString()
        )
    }

    suspend fun deleteNotification(id: Long) {
        client.request("DELETE", "rest/v1/notifications", query = listOf("id" to "eq.$id"))
    }

    companion object {
        const val PHOTO_BUCKET = "item-images"
    }
}

// ------------------------------------------------------------ JSON helpers

private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

private fun JSONObject.stringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

private fun JSONObject.longOrNull(key: String): Long? =
    if (isNull(key) || !has(key)) null else optLong(key)

private fun parseTime(value: String?): Long =
    runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }
        .getOrDefault(System.currentTimeMillis())

private inline fun <reified T : Enum<T>> enumOr(value: String?, fallback: T): T =
    runCatching { enumValueOf<T>(value.orEmpty()) }.getOrDefault(fallback)

private fun JSONObject.toItem() = Item(
    id = getLong("id"),
    title = optString("title"),
    description = optString("description"),
    category = enumOr(stringOrNull("category"), Category.OTHER),
    status = enumOr(stringOrNull("status"), ItemStatus.LOST),
    reportedAs = enumOr(stringOrNull("reported_as"), ItemStatus.LOST),
    location = optString("location"),
    dateMillis = optLong("date_millis"),
    imageUrl = stringOrNull("image_url"),
    ownerId = optString("owner_id"),
    ownerName = optJSONObject("owner")?.stringOrNull("name") ?: "Student",
    createdAt = parseTime(stringOrNull("created_at"))
)

private fun JSONObject.toMessage(myId: String) = Message(
    id = getLong("id"),
    senderId = optString("sender_id"),
    receiverId = optString("receiver_id"),
    text = optString("text"),
    fromMe = optString("sender_id") == myId,
    timestamp = parseTime(stringOrNull("created_at"))
)

private fun JSONObject.toNotification() = AppNotification(
    id = getLong("id"),
    title = optString("title"),
    message = optString("message"),
    type = enumOr(stringOrNull("type"), NotificationType.SYSTEM),
    isRead = optBoolean("is_read"),
    timestamp = parseTime(stringOrNull("created_at")),
    itemId = longOrNull("item_id"),
    chatUserId = stringOrNull("chat_user_id")
)
