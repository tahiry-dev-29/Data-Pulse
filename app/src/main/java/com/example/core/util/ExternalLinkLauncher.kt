package com.example.core.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.BuildConfig

data class AppVersionInfo(
    val versionName: String,
    val versionCode: Int,
    val osRelease: String,
    val sdkInt: Int
) {
    companion object {
        fun fromBuildConfig(): AppVersionInfo = AppVersionInfo(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            osRelease = Build.VERSION.RELEASE ?: sdkLabel(Build.VERSION.SDK_INT),
            sdkInt = Build.VERSION.SDK_INT
        )

        private fun sdkLabel(sdkInt: Int): String = "API $sdkInt"
    }
}

object ExternalLinkLauncher {

    fun openUrl(context: Context, rawUrl: String): Boolean {
        val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "https" && scheme != "http") return false
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            if (intent.resolveActivity(context.packageManager) == null) return false
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun sendEmail(
        context: Context,
        recipient: String,
        subject: String,
        body: String
    ): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            if (intent.resolveActivity(context.packageManager) == null) return false
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun buildDiagnosticBody(appName: String, versionInfo: AppVersionInfo): String = buildString {
        appendLine()
        appendLine("---")
        appendLine("$appName: ${versionInfo.versionName} (Build ${versionInfo.versionCode})")
        appendLine("Android: ${versionInfo.osRelease} (API ${versionInfo.sdkInt})")
    }
}
