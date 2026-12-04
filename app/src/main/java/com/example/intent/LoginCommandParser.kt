package com.example.intent

import android.content.Context
import android.content.Intent
import android.net.Uri

data class LoginRequest(
    val token: String,
    val appName: String?,
    val callerPackage: String?,
    val callbackUri: Uri?
)

object LoginCommandParser {
    private val commandRegex = Regex("""open\.login\.relyx-id\[token:([^\]]+)\]""")
    private const val ACTION_OPEN_LOGIN = "open.login.relyx-id"
    private const val ACTION_PACKAGE_OPEN_LOGIN = "com.relyx.accountsmamager.OPEN_LOGIN"

    fun extractTokenFromCommand(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return commandRegex.find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun parse(intent: Intent?, callingPackage: String?, context: Context): LoginRequest? {
        if (intent == null) return null

        val dataUri = intent.data
        val dataString = intent.dataString
        val commandExtra = intent.getStringExtra("command")
            ?: intent.getStringExtra("relyx_command")
            ?: intent.getStringExtra(Intent.EXTRA_TEXT)
        val action = intent.action

        val tokenFromCommand = listOfNotNull(dataString, commandExtra, action)
            .firstNotNullOfOrNull { extractTokenFromCommand(it) }

        val tokenFromUri = dataUri?.let { uri ->
            val schemeMatch = uri.scheme.equals("relyx", ignoreCase = true)
            val hostOrPathMatch = uri.host.equals(ACTION_OPEN_LOGIN, ignoreCase = true) ||
                uri.path?.contains(ACTION_OPEN_LOGIN, ignoreCase = true) == true ||
                schemeMatch
            if (hostOrPathMatch) {
                uri.getQueryParameter("token")?.trim()?.takeIf { it.isNotEmpty() }
            } else null
        }

        val tokenFromExtra = if (action == ACTION_OPEN_LOGIN || action == ACTION_PACKAGE_OPEN_LOGIN) {
            (intent.getStringExtra("token") ?: intent.getStringExtra("relyx_token"))
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        } else null

        val rawToken = (tokenFromCommand ?: tokenFromUri ?: tokenFromExtra)
            ?.takeIf { it.isNotBlank() }
            ?.take(512)
            ?: return null

        val resolvedPackage = callingPackage
            ?: intent.getStringExtra("caller_package")?.trim()?.takeIf { it.isNotEmpty() }
            ?: dataUri?.getQueryParameter("caller")?.trim()?.takeIf { it.isNotEmpty() }

        val resolvedAppName = intent.getStringExtra("app_name")?.trim()?.takeIf { it.isNotEmpty() }
            ?: dataUri?.getQueryParameter("appName")?.trim()?.takeIf { it.isNotEmpty() }
            ?: resolvedPackage?.let { pkg -> resolveApplicationLabel(context, pkg) }

        val callbackRaw = intent.getStringExtra("callback_uri")
            ?: dataUri?.getQueryParameter("callback")
            ?: dataUri?.getQueryParameter("redirect_uri")
        val callbackUri = callbackRaw?.let { raw ->
            runCatching { Uri.parse(raw) }.getOrNull()?.takeIf { parsed ->
                val scheme = parsed.scheme?.lowercase()
                scheme != null && scheme !in setOf("javascript", "file", "content")
            }
        }

        return LoginRequest(
            token = rawToken,
            appName = resolvedAppName?.take(80),
            callerPackage = resolvedPackage?.take(160),
            callbackUri = callbackUri
        )
    }

    private fun resolveApplicationLabel(context: Context, packageName: String): String? {
        return try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
}
