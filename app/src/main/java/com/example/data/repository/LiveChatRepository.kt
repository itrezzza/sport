package com.example.data.repository

import android.content.Context
import com.example.auth.SessionStore
import com.example.data.model.ChatMessage
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONObject
import java.security.MessageDigest

class LiveChatRepository {
    constructor(context: Context) {
        SessionStore.init(context)
    }

    private fun requireUserId(): String =
        SessionStore.user.value?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing chat.")

    private fun requireToken(): String =
        SessionStore.token?.takeIf { it.isNotBlank() } ?: error("ورود لازم است")

    fun observeRoomMessages(rawRoomId: String, limit: Long = 80L): Flow<List<ChatMessage>> = flow {
        requireUserId()
        val roomId = sanitizeRoomId(rawRoomId)
        while (true) {
            val json = com.example.Crm.get("/api/chat/$roomId?limit=$limit", requireToken())
            val arr = json.optJSONArray("messages")
            val out = mutableListOf<ChatMessage>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val millis = m.optLong("createdAt", 0L)
                    out.add(
                        ChatMessage(
                            id = m.optString("id"),
                            roomId = m.optString("roomId", roomId),
                            userId = m.optString("userId"),
                            senderName = m.optString("senderName"),
                            photoUrl = m.optString("photoUrl"),
                            text = m.optString("text"),
                            createdAt = if (millis > 0) Timestamp(millis / 1000, ((millis % 1000) * 1_000_000).toInt()) else null
                        )
                    )
                }
            }
            emit(out)
            delay(4000L)
        }
    }

    suspend fun sendMessage(
        rawRoomId: String,
        text: String,
        senderNameOverride: String? = null,
        photoUrlOverride: String? = null
    ): Result<String> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("متن پیام نمی‌تواند خالی باشد."))
        }
        val roomId = sanitizeRoomId(rawRoomId)
        val displayName = (senderNameOverride?.takeIf { it.isNotBlank() }
            ?: SessionStore.user.value?.displayName?.takeIf { it.isNotBlank() }
            ?: "تماشاگر beIN").trim().take(60)
        val resolvedPhoto = (photoUrlOverride?.takeIf { it.isNotBlank() }
            ?: SessionStore.user.value?.photoUrl?.takeIf { it.isNotBlank() })?.take(500)
        return try {
            val payload = JSONObject().put("room", roomId).put("text", cleanText.take(300))
                .put("sender", displayName).put("photo", resolvedPhoto.orEmpty())
            val result = com.example.Crm.post("/api/chat", payload, requireToken())
            Result.success(result.getString("id"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(rawRoomId: String, messageId: String): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val roomId = sanitizeRoomId(rawRoomId)
        val cleanMsgId = messageId.trim()
        if (!SAFE_ID_REGEX.matches(cleanMsgId)) {
            return Result.failure(IllegalArgumentException("شناسهٔ پیام معتبر نیست."))
        }
        return try {
            com.example.Crm.post(
                "/api/chat/delete",
                JSONObject().put("room", roomId).put("id", cleanMsgId),
                requireToken()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

        fun sanitizeRoomId(rawRoomKey: String): String {
            val trimmed = rawRoomKey.trim()
            if (trimmed.isEmpty()) return "match_live_lobby"
            if (SAFE_ID_REGEX.matches(trimmed)) return trimmed
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(trimmed.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
                .take(24)
            return "room_$digest"
        }
    }
}
