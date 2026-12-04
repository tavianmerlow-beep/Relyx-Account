package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.AccountRepository
import com.example.data.AppLanguage
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.intent.LoginRequest
import com.example.ui.components.QuickThemeLanguageBar
import com.example.ui.components.RelyxBrandBadge
import com.example.ui.screens.HomeTab
import com.example.ui.screens.LoginConsentDialog
import com.example.ui.screens.PersonalInfoTab
import com.example.ui.screens.SecurityTab
import com.example.ui.screens.SettingsTab
import com.example.ui.strings.AppStrings
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AccountTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    PERSONAL_INFO(Icons.Filled.Badge, Icons.Outlined.Badge, "nav_personal_info"),
    SECURITY(Icons.Filled.Security, Icons.Outlined.Security, "nav_security"),
    SETTINGS(Icons.Filled.Tune, Icons.Outlined.Tune, "nav_settings")
}

@Composable
fun AccountHubScreen(
    firebaseUser: FirebaseUser,
    currentUserId: String,
    themeMode: ThemeMode,
    language: AppLanguage,
    isDarkActive: Boolean,
    strings: AppStrings,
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: AccountViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AccountViewModel(AccountRepository(db), currentUserId)
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(AccountTab.HOME) }
    var isApprovingLogin by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedTab != AccountTab.HOME) {
        selectedTab = AccountTab.HOME
    }

    LaunchedEffect(currentUserId) {
        viewModel.ensureProfile(firebaseUser, language.code)
    }

    LaunchedEffect(externalNotice) {
        if (!externalNotice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(externalNotice)
            onClearExternalNotice()
        }
    }

    val fallbackProfile = remember(firebaseUser, language) {
        val name = firebaseUser.displayName?.takeIf { it.isNotBlank() }
            ?: firebaseUser.email?.substringBefore("@")
            ?: "Relyx"
        val handle = "@${(firebaseUser.email?.substringBefore("@") ?: "user").take(32)}.relyx"
        UserProfile(
            id = currentUserId,
            userId = currentUserId,
            displayName = name,
            email = firebaseUser.email.orEmpty(),
            relyxHandle = handle,
            photoUrl = firebaseUser.photoUrl?.toString().orEmpty(),
            preferredLanguage = language.code
        )
    }

    val activeProfile = (profileState as? UiState.Success)?.data ?: fallbackProfile
    val activeSessions = (sessionsState as? UiState.Success)?.data ?: emptyList()

    fun labelForTab(tab: AccountTab): String = when (tab) {
        AccountTab.HOME -> strings.navHome
        AccountTab.PERSONAL_INFO -> strings.navPersonalInfo
        AccountTab.SECURITY -> strings.navSecurity
        AccountTab.SETTINGS -> strings.navSettings
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.navigationBars,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        RelyxBrandBadge(size = 36.dp)
                        Text(
                            text = strings.appTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    QuickThemeLanguageBar(
                        themeMode = themeMode,
                        language = language,
                        isDarkActive = isDarkActive,
                        onToggleTheme = onToggleTheme,
                        onToggleLanguage = {
                            val nextLang = if (language == AppLanguage.DE) AppLanguage.EN else AppLanguage.DE
                            onToggleLanguage()
                            viewModel.syncLanguageToCloud(nextLang.code)
                        }
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AccountTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val label = labelForTab(tab)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AccountTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val label = labelForTab(tab)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (profileState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = strings.loadingLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = strings.genericLoadError,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(onClick = { viewModel.ensureProfile(firebaseUser, language.code) }) {
                                    Text(strings.retryLabel)
                                }
                            }
                        }

                        is UiState.Success -> {
                            when (selectedTab) {
                                AccountTab.HOME -> HomeTab(
                                    profile = activeProfile,
                                    sessions = activeSessions,
                                    strings = strings,
                                    onNavigateToPersonalInfo = { selectedTab = AccountTab.PERSONAL_INFO },
                                    onNavigateToSecurity = { selectedTab = AccountTab.SECURITY }
                                )

                                AccountTab.PERSONAL_INFO -> PersonalInfoTab(
                                    profile = activeProfile,
                                    language = language,
                                    strings = strings,
                                    onSaveProfile = { newName, newHandle ->
                                        scope.launch {
                                            val result = viewModel.updateProfile(newName, newHandle)
                                            snackbarHostState.showSnackbar(
                                                if (result.isSuccess) strings.profileUpdatedMessage
                                                else strings.genericLoadError
                                            )
                                        }
                                    },
                                    onOpenSettings = { selectedTab = AccountTab.SETTINGS }
                                )

                                AccountTab.SECURITY -> SecurityTab(
                                    sessions = activeSessions,
                                    language = language,
                                    strings = strings,
                                    onRevokeSession = { sessionId ->
                                        scope.launch {
                                            val result = viewModel.revokeSession(sessionId)
                                            if (result.isSuccess) {
                                                snackbarHostState.showSnackbar(strings.accessRemovedMessage)
                                            }
                                        }
                                    }
                                )

                                AccountTab.SETTINGS -> SettingsTab(
                                    themeMode = themeMode,
                                    language = language,
                                    strings = strings,
                                    onSelectTheme = onSelectTheme,
                                    onSelectLanguage = { newLang ->
                                        onSelectLanguage(newLang)
                                        viewModel.syncLanguageToCloud(newLang.code)
                                    },
                                    onSignOut = {
                                        signOut(credentialManager = credentialManager, scope = scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingLoginRequest != null) {
        LoginConsentDialog(
            request = pendingLoginRequest,
            displayName = activeProfile.displayName,
            email = activeProfile.email,
            photoUrl = activeProfile.photoUrl,
            strings = strings,
            isSubmitting = isApprovingLogin,
            onApprove = {
                isApprovingLogin = true
                scope.launch {
                    val result = viewModel.approveLoginRequest(
                        request = pendingLoginRequest,
                        fallbackAppName = strings.defaultPartnerApp
                    )
                    isApprovingLogin = false
                    if (result.isSuccess) {
                        onLoginApproved(pendingLoginRequest, activeProfile)
                    } else {
                        snackbarHostState.showSnackbar(strings.genericLoadError)
                    }
                }
            },
            onCancel = {
                onLoginCancelled(pendingLoginRequest)
            }
        )
    }
}
