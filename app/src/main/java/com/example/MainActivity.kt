package com.example

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLanguage
import com.example.data.PreferencesRepository
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.data.UserProfile
import com.example.intent.LoginCommandParser
import com.example.intent.LoginRequest
import com.example.ui.AccountHubScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.strings.stringsFor
import com.example.ui.theme.RelyxAccountsTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val pendingLoginRequest = MutableStateFlow<LoginRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        val preferencesRepository = PreferencesRepository(applicationContext)

        setContent {
            val prefs by preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val loginRequest by pendingLoginRequest.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val strings = remember(prefs.language) { stringsFor(prefs.language) }
            val systemDark = isSystemInDarkTheme()
            val isDarkActive = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            var externalNotice by remember { mutableStateOf<String?>(null) }

            val toggleTheme: () -> Unit = {
                val nextMode = if (isDarkActive) ThemeMode.LIGHT else ThemeMode.DARK
                scope.launch { preferencesRepository.setThemeMode(nextMode) }
            }
            val toggleLanguage: () -> Unit = {
                val nextLang = if (prefs.language == AppLanguage.DE) AppLanguage.EN else AppLanguage.DE
                scope.launch { preferencesRepository.setLanguage(nextLang) }
            }

            RelyxAccountsTheme(themeMode = prefs.themeMode) {
                RelyxRootNavigation(
                    prefs = prefs,
                    isDarkActive = isDarkActive,
                    pendingLoginRequest = loginRequest,
                    externalNotice = externalNotice,
                    onClearExternalNotice = { externalNotice = null },
                    onToggleTheme = toggleTheme,
                    onSelectTheme = { mode -> scope.launch { preferencesRepository.setThemeMode(mode) } },
                    onToggleLanguage = toggleLanguage,
                    onSelectLanguage = { lang -> scope.launch { preferencesRepository.setLanguage(lang) } },
                    onLoginApproved = { request, profile ->
                        completeLoginAuthorization(
                            request = request,
                            profile = profile,
                            onStandaloneConfirmed = { externalNotice = strings.loginApprovedMessage }
                        )
                    },
                    onLoginCancelled = {
                        cancelLoginAuthorization(
                            onStandaloneCancelled = { externalNotice = strings.loginCancelledMessage }
                        )
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val parsed = LoginCommandParser.parse(
            intent = intent,
            callingPackage = callingActivity?.packageName,
            context = this
        )
        if (parsed != null) {
            pendingLoginRequest.value = parsed
        }
    }

    private fun completeLoginAuthorization(
        request: LoginRequest,
        profile: UserProfile,
        onStandaloneConfirmed: () -> Unit
    ) {
        pendingLoginRequest.value = null
        val resultIntent = Intent().apply {
            putExtra("relyx_status", "authorized")
            putExtra("token", request.token)
            putExtra("relyx_id", profile.relyxHandle)
            putExtra("account_name", profile.displayName)
            putExtra("account_email", profile.email)
        }
        setResult(Activity.RESULT_OK, resultIntent)

        val callback = request.callbackUri
        if (callingActivity != null) {
            finish()
        } else if (callback != null) {
            val returnUri = callback.buildUpon()
                .appendQueryParameter("status", "authorized")
                .appendQueryParameter("token", request.token)
                .appendQueryParameter("relyx_id", profile.relyxHandle)
                .build()
            val callbackIntent = Intent(Intent.ACTION_VIEW, returnUri)
            runCatching { startActivity(callbackIntent) }
                .onFailure { onStandaloneConfirmed() }
        } else {
            onStandaloneConfirmed()
        }
    }

    private fun cancelLoginAuthorization(onStandaloneCancelled: () -> Unit) {
        pendingLoginRequest.value = null
        setResult(Activity.RESULT_CANCELED)
        if (callingActivity != null) {
            finish()
        } else {
            onStandaloneCancelled()
        }
    }
}

@Composable
private fun RelyxRootNavigation(
    prefs: UserPreferences,
    isDarkActive: Boolean,
    pendingLoginRequest: LoginRequest?,
    externalNotice: String?,
    onClearExternalNotice: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleLanguage: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onLoginApproved: (LoginRequest, UserProfile) -> Unit,
    onLoginCancelled: (LoginRequest) -> Unit
) {
    val auth = Firebase.auth
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val strings = remember(prefs.language) { stringsFor(prefs.language) }
    val user = currentUser

    if (user == null) {
        AuthScreen(
            strings = strings,
            themeMode = prefs.themeMode,
            language = prefs.language,
            isDarkActive = isDarkActive,
            onToggleTheme = onToggleTheme,
            onToggleLanguage = onToggleLanguage,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AccountHubScreen(
                firebaseUser = user,
                currentUserId = user.uid,
                themeMode = prefs.themeMode,
                language = prefs.language,
                isDarkActive = isDarkActive,
                strings = strings,
                pendingLoginRequest = pendingLoginRequest,
                externalNotice = externalNotice,
                onClearExternalNotice = onClearExternalNotice,
                onToggleTheme = onToggleTheme,
                onSelectTheme = onSelectTheme,
                onToggleLanguage = onToggleLanguage,
                onSelectLanguage = onSelectLanguage,
                onLoginApproved = onLoginApproved,
                onLoginCancelled = onLoginCancelled
            )
        }
    }
}
