package com.jashan.triarch.data

import com.jashan.triarch.BuildConfig
import com.jashan.triarch.game.GameState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiError(message: String, val code: Int = 0) : Exception(message)

object Cfg {
    val url: String = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    val key: String = BuildConfig.SUPABASE_ANON_KEY.trim()
    val emailDomain: String = BuildConfig.AUTH_EMAIL_DOMAIN
    val configured: Boolean get() = url.startsWith("http") && key.isNotBlank()
}

/**
 * Minimal Supabase client (Auth + PostgREST) on top of OkHttp.
 * Kept dependency-light on purpose: plain HTTPS + JSON.
 */
class SupaApi(private val store: SessionStore) {
    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val refreshLock = Mutex()

    val userId: String? get() = store.userId
    val hasSession: Boolean get() = store.access != null && store.userId != null

    // ------------------------------------------------------------------ http core

    private suspend fun exec(
        method: String, url: String, body: String?, prefer: String?, authed: Boolean,
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        try {
            val token = if (authed) store.access else null
            val rb = Request.Builder().url(url)
                .header("apikey", Cfg.key)
                .header("Accept", "application/json")
            if (token != null) rb.header("Authorization", "Bearer $token")
            if (prefer != null) rb.header("Prefer", prefer)
            val reqBody = if (method == "GET") null else (body ?: "{}").toRequestBody(jsonType)
            rb.method(method, reqBody)
            http.newCall(rb.build()).execute().use { resp ->
                Pair(resp.code, resp.body?.string().orEmpty())
            }
        } catch (e: IOException) {
            throw ApiError("No connection. Check your internet and try again.", 0)
        }
    }

    private suspend fun call(
        method: String, url: String, body: String? = null, prefer: String? = null, authed: Boolean = true,
    ): String {
        var (code, text) = exec(method, url, body, prefer, authed)
        if (code == 401 && authed && store.refresh != null) {
            if (refreshSession()) {
                val r = exec(method, url, body, prefer, authed)
                code = r.first; text = r.second
            }
        }
        if (code in 200..299) return text
        throw ApiError(friendly(extractMessage(text), code), code)
    }

    private fun extractMessage(text: String): String {
        return try {
            val o = json.parseToJsonElement(text).jsonObject
            listOf("message", "msg", "error_description", "error", "hint")
                .firstNotNullOfOrNull { k -> o[k]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } }
                ?: text
        } catch (e: Exception) {
            text.take(200)
        }
    }

    private fun friendly(msg: String, code: Int): String {
        val m = msg.lowercase()
        return when {
            "invalid login credentials" in m -> "Wrong username or password."
            "already registered" in m || "already exists" in m -> "That username is already taken."
            "at least" in m && "password" in m -> "Password must be at least 6 characters."
            "email not confirmed" in m -> "Backend setup needed: turn off \"Confirm email\" in Supabase → Authentication."
            "database error saving new user" in m -> "That username isn't allowed. Use 3–16 letters, numbers or underscores."
            "email_address_invalid" in m || ("email" in m && "invalid" in m) ->
                "Sign-up was rejected (e-mail domain). See README → Troubleshooting."
            "signups not allowed" in m || "signup is disabled" in m -> "Sign-ups are disabled in Supabase."
            code == 401 || "jwt" in m -> "Session expired. Please sign in again."
            else -> msg.ifBlank { "Something went wrong (code $code)." }
        }
    }

    private fun rest(path: String, vararg q: Pair<String, String>): String {
        val b = (Cfg.url + "/rest/v1/" + path).toHttpUrl().newBuilder()
        for ((k, v) in q) b.addQueryParameter(k, v)
        return b.build().toString()
    }

    private fun auth(path: String, vararg q: Pair<String, String>): String {
        val b = (Cfg.url + "/auth/v1/" + path).toHttpUrl().newBuilder()
        for ((k, v) in q) b.addQueryParameter(k, v)
        return b.build().toString()
    }

    // ----------------------------------------------------------------------- auth

    private fun emailFor(username: String) = "${username.trim().lowercase()}@${Cfg.emailDomain}"

    private fun saveSession(r: AuthResponse) {
        store.access = r.access_token
        store.refresh = r.refresh_token
        store.userId = r.user?.id
    }

    suspend fun signUp(username: String, password: String) {
        val body = buildJsonObject {
            put("email", emailFor(username))
            put("password", password)
            put("data", buildJsonObject { put("username", username.trim()) })
        }.toString()
        val text = call("POST", auth("signup"), body, authed = false)
        val r = json.decodeFromString(AuthResponse.serializer(), text)
        if (r.access_token.isBlank() || r.user?.id.isNullOrBlank()) {
            throw ApiError("Backend setup needed: turn off \"Confirm email\" in Supabase → Authentication → Sign In / Providers → Email.")
        }
        saveSession(r)
    }

    suspend fun signIn(username: String, password: String) {
        val body = buildJsonObject {
            put("email", emailFor(username))
            put("password", password)
        }.toString()
        val text = call("POST", auth("token", "grant_type" to "password"), body, authed = false)
        saveSession(json.decodeFromString(AuthResponse.serializer(), text))
    }

    private suspend fun refreshSession(): Boolean = refreshLock.withLock {
        val rt = store.refresh ?: return false
        val body = buildJsonObject { put("refresh_token", rt) }.toString()
        val (code, text) = exec("POST", auth("token", "grant_type" to "refresh_token"), body, null, false)
        if (code in 200..299) {
            val r = json.decodeFromString(AuthResponse.serializer(), text)
            store.access = r.access_token
            store.refresh = r.refresh_token
            return true
        }
        return false
    }

    suspend fun signOut() {
        try { call("POST", auth("logout")) } catch (_: Exception) { }
        store.clearSession()
    }

    fun forgetSession() = store.clearSession()

    var lastLobbyId: String?
        get() = store.lastLobby
        set(v) { store.lastLobby = v }

    // -------------------------------------------------------------------- profiles

    suspend fun getProfile(uid: String): Profile {
        val t = call("GET", rest("profiles", "id" to "eq.$uid", "select" to "*"))
        return json.decodeFromString(ListSerializer(Profile.serializer()), t).firstOrNull()
            ?: throw ApiError("Profile not found. Was the SQL schema applied?", 404)
    }

    suspend fun updateProfile(uid: String, displayName: String, bio: String, color: Int): Profile {
        val body = buildJsonObject {
            put("display_name", displayName.trim())
            put("bio", bio.trim())
            put("avatar_color", color)
        }.toString()
        val t = call("PATCH", rest("profiles", "id" to "eq.$uid"), body, prefer = "return=representation")
        return json.decodeFromString(ListSerializer(Profile.serializer()), t).firstOrNull()
            ?: throw ApiError("Could not save your profile.")
    }

    // --------------------------------------------------------------------- lobbies

    private val lobbySelect = "*,lobby_players(seat,user_id,profiles(username,display_name,avatar_color))"

    suspend fun createLobby(mode: String): Lobby {
        val body = buildJsonObject { put("p_mode", mode) }.toString()
        return json.decodeFromString(Lobby.serializer(), call("POST", rest("rpc/create_lobby"), body))
    }

    suspend fun joinLobby(code: String): Lobby {
        val body = buildJsonObject { put("p_code", code.trim().uppercase()) }.toString()
        return json.decodeFromString(Lobby.serializer(), call("POST", rest("rpc/join_lobby"), body))
    }

    suspend fun leaveLobby(id: String) {
        val body = buildJsonObject { put("p_lobby", id) }.toString()
        call("POST", rest("rpc/leave_lobby"), body)
    }

    suspend fun startGame(id: String, state: GameState): Lobby {
        val body = buildJsonObject {
            put("p_lobby", id)
            put("p_state", json.encodeToJsonElement(GameState.serializer(), state))
        }.toString()
        return json.decodeFromString(Lobby.serializer(), call("POST", rest("rpc/start_game"), body))
    }

    suspend fun fetchLobby(id: String): Lobby? {
        val t = call("GET", rest("lobbies", "id" to "eq.$id", "select" to lobbySelect))
        return json.decodeFromString(ListSerializer(Lobby.serializer()), t).firstOrNull()
    }

    /** Optimistic-concurrency write. Returns false if somebody else moved first. */
    suspend fun pushState(id: String, expectedVersion: Int, state: GameState, status: String): Boolean {
        val body = buildJsonObject {
            put("state", json.encodeToJsonElement(GameState.serializer(), state))
            put("version", expectedVersion + 1)
            put("status", status)
        }.toString()
        val t = call(
            "PATCH",
            rest("lobbies", "id" to "eq.$id", "version" to "eq.$expectedVersion"),
            body, prefer = "return=representation",
        )
        return json.parseToJsonElement(t).jsonArray.isNotEmpty()
    }
}
