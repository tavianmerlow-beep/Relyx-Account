package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SessionStatus {
    ACTIVE,
    REVOKED;

    companion object {
        fun fromRaw(raw: String?): SessionStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val relyxHandle: String = "",
    val photoUrl: String = "",
    val preferredLanguage: String = "DE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LoginSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appName: String = "",
    val callerPackage: String = "",
    val loginToken: String = "",
    val deviceName: String = "",
    val status: String = SessionStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val sessionStatus: SessionStatus
        get() = SessionStatus.fromRaw(status)
}
