package com.stellartimelock.write.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.ui.graphics.vector.ImageVector
import android.os.Build
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellartimelock.write.Branding
import com.stellartimelock.write.ui.layout.WriteCredit
import com.stellartimelock.write.ui.layout.WriteTopBar
import com.stellartimelock.write.ui.layout.WriteWindowInsets
import com.stellartimelock.write.ui.theme.Accent
import com.stellartimelock.write.ui.theme.Background
import com.stellartimelock.write.ui.theme.Border
import com.stellartimelock.write.ui.theme.TextMuted
import com.stellartimelock.write.ui.theme.TextPrimary

/** Small Settings screen: privacy policy, terms of use, feedback, about, and app version. */
@Composable
fun SettingsScreen(onBack: () -> Unit, onShowIntro: () -> Unit = {}) {
    val context = LocalContext.current
    val versionName = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: ""
    Scaffold(
        containerColor = Background,
        contentWindowInsets = WriteWindowInsets.content,
        topBar = {
            WriteTopBar(
                title = { Text("Settings", fontSize = 20.sp, color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextMuted,
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Background),
        ) {
            WriteCredit()
            SettingsRow(Icons.Default.PrivacyTip, "Privacy policy", external = true) {
                openUri(context, Intent(Intent.ACTION_VIEW, Uri.parse(Branding.PRIVACY_POLICY_URL)))
            }
            Divider(color = Border)
            SettingsRow(Icons.Default.Gavel, "Terms of use", external = true) {
                openUri(context, Intent(Intent.ACTION_VIEW, Uri.parse(Branding.TERMS_URL)))
            }
            Divider(color = Border)
            SettingsRow(Icons.Default.Feedback, "Send feedback", external = true) {
                openUri(context, feedbackIntent(context))
            }
            Divider(color = Border)
            SettingsRow(Icons.Default.Info, "About Write", external = false, onClick = onShowIntro)
            Divider(color = Border)
            Text(
                text = "Version $versionName",
                fontSize = 14.sp,
                color = TextMuted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, label: String, external: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Accent)
        Spacer(Modifier.width(16.dp))
        Text(text = label, fontSize = 17.sp, color = TextPrimary, modifier = Modifier.weight(1f))
        if (external) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Opens another app", tint = TextMuted)
        }
    }
}

internal fun openUri(context: android.content.Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}

private fun feedbackIntent(context: android.content.Context): Intent {
    val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
    @Suppress("DEPRECATION")
    val code = info?.let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong() }
    val body = "\n\n---\nApp: Write ${info?.versionName ?: "?"} (${code ?: "?"})\n" +
        "Device: ${Build.MANUFACTURER} ${Build.MODEL}\n" +
        "Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n"
    val uri = Uri.parse(
        "mailto:${Branding.FEEDBACK_EMAIL}?subject=" + Uri.encode("Write feedback") + "&body=" + Uri.encode(body),
    )
    return Intent(Intent.ACTION_SENDTO, uri)
}
