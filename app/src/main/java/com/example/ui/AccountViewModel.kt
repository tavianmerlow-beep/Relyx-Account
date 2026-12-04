package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountRepository
import com.example.data.LoginSession
import com.example.data.UserProfile
import com.example.intent.LoginRequest
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class AccountViewModel(
    private val repository: AccountRepository,
    private val currentUserId: String
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "profile_load_error"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val sessionsState: StateFlow<UiState<List<LoginSession>>> = repository.observeSessions(currentUserId)
        .map<List<LoginSession>, UiState<List<LoginSession>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "sessions_load_error"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun ensureProfile(user: FirebaseUser, preferredLanguage: String) {
        viewModelScope.launch {
            repository.ensureUserProfile(user, preferredLanguage)
        }
    }

    suspend fun updateProfile(displayName: String, relyxHandle: String): Result<Unit> {
        return repository.updateProfile(currentUserId, displayName, relyxHandle)
    }

    fun syncLanguageToCloud(languageCode: String) {
        viewModelScope.launch {
            repository.updatePreferredLanguage(currentUserId, languageCode)
        }
    }

    suspend fun approveLoginRequest(
        request: LoginRequest,
        fallbackAppName: String
    ): Result<String> {
        val label = request.appName ?: fallbackAppName
        return repository.recordLoginSession(
            userId = currentUserId,
            appName = label,
            callerPackage = request.callerPackage,
            token = request.token
        )
    }

    suspend fun revokeSession(sessionId: String): Result<Unit> {
        return repository.revokeSession(currentUserId, sessionId)
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
