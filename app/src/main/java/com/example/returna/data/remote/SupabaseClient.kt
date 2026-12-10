package com.example.returna.data.remote

import com.example.returna.BuildConfig
import com.example.returna.data.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** A signed-in Supabase user. Saved in DataStore so the user stays logged in. */
data class Session(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
    val userId: String,
    val email: String
)

/** Error with a message that is safe to show to the user. */
class SupabaseException(message: String, val code: Int = 0) : Exception(message)

/**
 * Minimal Supabase client that talks to the REST APIs directly:
 * - Auth:     {url}/auth/v1/...
 * - Database: {url}/rest/v1/{table}   (PostgREST)
 * - Storage:  {url}/storage/v1/object/{bucket}/{path}
 *
 * It adds the API key and the user's access token to every request and
 * refreshes the token automatically when it expires.
 */
class SupabaseClient(private val prefs: UserPreferences) {

    private val baseUrl = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    private val apiKey = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean get() = baseUrl.startsWith("https://") && apiKey.isNotEmpty()

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    private val refreshLock = Mutex()

    /** Loads the saved session from DataStore (call once at startup). */
    suspend fun restoreSession() {
        _session.value = prefs.session.first()
    }

    suspend fun setSession(session: Session?) {
        _session.value = session
        prefs.saveSession(session)
    }

    fun publicStorageUrl(bucket: String, path: String) =
        "$baseUrl/storage/v1/object/public/$bucket/$path"

    fun storagePathFromPublicUrl(bucket: String, url: String): String? {
        val prefix = "$baseUrl/storage/v1/object/public/$bucket/"
        return if (url.startsWith(prefix)) url.removePrefix(prefix) else null
    }

    /** Sends a request and returns the response body as text. */
    suspend fun request(
        method: String,
        path: String,
        query: List<Pair<String, String>> = emptyList(),
        jsonBody: String? = null,
        bytes: ByteArray? = null,
        contentType: String = "application/json",
        headers: Map<String, String> = emptyMap(),
        authenticated: Boolean = true
    ): String = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            throw SupabaseException(
                "Supabase isn't set up yet. Add SUPABASE_URL and SUPABASE_ANON_KEY to local.properties, then rebuild."
            )
        }
        val body: RequestBody? = when {
            bytes != null -> bytes.toRequestBody(contentType.toMediaType())
            jsonBody != null -> jsonBody.toRequestBody(JSON)
            method == "POST" || method == "PATCH" -> "{}".toRequestBody(JSON)
            else -> null
        }

        var token = if (authenticated) validAccessToken() else null
        var response = execute(method, path, query, body, headers, token)
        if (response.code == 401 && authenticated) {
            // Token was rejected: refresh once and try again.
            response.close()
            token = refreshSession(force = true)
            response = execute(method, path, query, body, headers, token)
        }
        response.use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw SupabaseException(errorMessage(text, r.code), r.code)
            text
        }
    }

    private fun execute(
        method: String,
        path: String,
        query: List<Pair<String, String>>,
        body: RequestBody?,
        headers: Map<String, String>,
        accessToken: String?
    ): Response {
        val url = try {
            "$baseUrl/$path".toHttpUrl().newBuilder().apply {
                query.forEach { (key, value) -> addQueryParameter(key, value) }
            }.build()
        } catch (e: IllegalArgumentException) {
            throw SupabaseException("SUPABASE_URL in local.properties looks wrong. It should look like https://xxxx.supabase.co")
        }
        val request = Request.Builder()
            .url(url)
            .method(method, body)
            .header("apikey", apiKey)
            .apply {
                if (accessToken != null) header("Authorization", "Bearer $accessToken")
                headers.forEach { (key, value) -> header(key, value) }
            }
            .build()
        return try {
            http.newCall(request).execute()
        } catch (e: IOException) {
            throw SupabaseException("Can't reach the server. Check your internet connection and try again.")
        }
    }

    private suspend fun validAccessToken(): String {
        val current = _session.value ?: throw SupabaseException("Please sign in again.", 401)
        val expiresSoon = current.expiresAtMillis - 60_000 < System.currentTimeMillis()
        return if (expiresSoon) refreshSession(force = false) else current.accessToken
    }

    /** Gets a new access token with the refresh token. Signs the user out if that fails. */
    private suspend fun refreshSession(force: Boolean): String = refreshLock.withLock {
        val current = _session.value ?: throw SupabaseException("Please sign in again.", 401)
        // Another request may have refreshed it while we waited for the lock.
        if (!force && current.expiresAtMillis - 60_000 > System.currentTimeMillis()) {
            return@withLock current.accessToken
        }
        val body = JSONObject().put("refresh_token", current.refreshToken).toString().toRequestBody(JSON)
        val response = withContext(Dispatchers.IO) {
            execute("POST", "auth/v1/token", listOf("grant_type" to "refresh_token"), body, emptyMap(), null)
        }
        val text = response.use { it.body?.string().orEmpty() to it.isSuccessful }
        val newSession = if (text.second) parseSession(JSONObject(text.first)) else null
        if (newSession == null) {
            setSession(null)
            throw SupabaseException("Your session expired. Please sign in again.", 401)
        }
        setSession(newSession)
        newSession.accessToken
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()

        /** Reads a session from an Auth response, or null if there is none (e.g. email not confirmed yet). */
        fun parseSession(json: JSONObject): Session? {
            val accessToken = json.optString("access_token")
            if (accessToken.isBlank()) return null
            val user = json.optJSONObject("user") ?: return null
            return Session(
                accessToken = accessToken,
                refreshToken = json.optString("refresh_token"),
                expiresAtMillis = System.currentTimeMillis() + json.optLong("expires_in", 3600) * 1000,
                userId = user.getString("id"),
                email = user.optString("email")
            )
        }

        /** Turns Supabase's different error formats into one readable message. */
        fun errorMessage(body: String, code: Int): String {
            val parsed = runCatching {
                val json = JSONObject(body)
                listOf("msg", "error_description", "message", "error")
                    .map { json.optString(it) }
                    .firstOrNull { it.isNotBlank() && it != "null" }
            }.getOrNull()
            return when {
                parsed == null -> "Something went wrong (error $code). Please try again."
                parsed.contains("Invalid login credentials", ignoreCase = true) -> "Wrong email or password."
                parsed.contains("Email not confirmed", ignoreCase = true) ->
                    "Please confirm your email first (check your inbox), then sign in."
                parsed.contains("already registered", ignoreCase = true) ->
                    "An account with this email already exists. Try signing in."
                else -> parsed
            }
        }
    }
}
