package com.jashan.triarch.data

import android.content.Context

/** Tiny SharedPreferences wrapper that remembers the login between launches. */
class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("triarch_session", Context.MODE_PRIVATE)

    var access: String?
        get() = prefs.getString("access", null)
        set(v) { prefs.edit().putString("access", v).apply() }

    var refresh: String?
        get() = prefs.getString("refresh", null)
        set(v) { prefs.edit().putString("refresh", v).apply() }

    var userId: String?
        get() = prefs.getString("uid", null)
        set(v) { prefs.edit().putString("uid", v).apply() }

    var lastLobby: String?
        get() = prefs.getString("lastLobby", null)
        set(v) { prefs.edit().putString("lastLobby", v).apply() }

    fun clearSession() {
        prefs.edit().remove("access").remove("refresh").remove("uid").remove("lastLobby").apply()
    }
}
