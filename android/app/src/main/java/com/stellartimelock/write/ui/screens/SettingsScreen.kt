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

/** Small Settings screen: privacy policy link and app version. */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(Branding.PRIVACY_POLICY_URL))
                        try {
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = Accent)
                Spacer(Modifier.width(16.dp))
                Text(
                    text = "Privacy policy",
                    fontSize = 17.sp,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Opens in browser",
                    tint = TextMuted,
                )
            }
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
