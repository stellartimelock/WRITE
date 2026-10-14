package com.stellartimelock.write.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellartimelock.write.Branding
import com.stellartimelock.write.ui.layout.WriteCredit
import com.stellartimelock.write.ui.layout.WriteWindowInsets
import com.stellartimelock.write.ui.theme.Accent
import com.stellartimelock.write.ui.theme.Background
import com.stellartimelock.write.ui.theme.BackgroundSide
import com.stellartimelock.write.ui.theme.Border
import com.stellartimelock.write.ui.theme.TextMuted
import com.stellartimelock.write.ui.theme.TextPrimary

/** One-page explainer shown on app open. */
@Composable
fun IntroScreen(onGotIt: () -> Unit, onDontShowAgain: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onGotIt)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .windowInsetsPadding(WriteWindowInsets.content)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        WriteCredit()
        Spacer(Modifier.height(16.dp))
        Text("Welcome to Write", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        Spacer(Modifier.height(16.dp))
        listOf(
            "Write is a simple place for your documents.",
            "Pick a folder on your phone. Your documents are saved there as plain files.",
            "Tap + to start a new document. Tap one to open and edit it.",
            "No account, no ads, no tracking. Your writing stays on your phone.",
        ).forEach {
            Text("•  $it", fontSize = 17.sp, color = TextPrimary, modifier = Modifier.padding(vertical = 4.dp))
        }
        Spacer(Modifier.height(24.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BackgroundSide, RoundedCornerShape(12.dp))
                .padding(16.dp),
        ) {
            Text("More from StellarTimeLock", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text("Private, on-device apps built by StellarTimeLock.", fontSize = 15.sp, color = TextMuted)
            Spacer(Modifier.height(12.dp))
            PromoButton("Visit StellarTimeLock") {
                openUri(context, Intent(Intent.ACTION_VIEW, Uri.parse(Branding.SITE_URL)))
            }
            Spacer(Modifier.height(8.dp))
            PromoButton("Write on Google Play") {
                openUri(context, Intent(Intent.ACTION_VIEW, Uri.parse(Branding.PLAY_URL)))
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onGotIt,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Background),
        ) { Text("Got it", fontSize = 17.sp) }
        TextButton(onClick = onDontShowAgain, modifier = Modifier.fillMaxWidth()) {
            Text("Don't show again", fontSize = 17.sp, color = TextMuted)
        }
    }
}

@Composable
private fun PromoButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, Color.White),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Black, contentColor = Color.White),
    ) { Text(label, fontSize = 17.sp) }
}
