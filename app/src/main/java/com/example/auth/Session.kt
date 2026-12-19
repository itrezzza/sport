package com.example.auth

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppUser(
    val uid: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?
)

object SessionStore {
    private const val PREFS = "server_session"
    private val _user = MutableStateFlow<AppUser?>(null)
    val user: StateFlow<AppUser?> = _user.asStateFlow()
    var token: String? = null
        private set
    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        val uid = p.getString("uid", null)
        token = p.getString("token", null)
        if (!uid.isNullOrBlank() && !token.isNullOrBlank()) {
            _user.value = AppUser(
                uid = uid,
                displayName = p.getString("name", null),
                email = p.getString("email", null),
                photoUrl = p.getString("picture", null)
            )
        }
    }

    fun save(context: Context, sessionToken: String, user: AppUser) {
        init(context)
        token = sessionToken
        _user.value = user
        prefs?.edit()
            ?.putString("token", sessionToken)
            ?.putString("uid", user.uid)
            ?.putString("name", user.displayName)
            ?.putString("email", user.email)
            ?.putString("picture", user.photoUrl)
            ?.apply()
    }

    fun clear() {
        token = null
        _user.value = null
        prefs?.edit()?.clear()?.apply()
    }
}
