package com.stellartimelock.write.ui.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.stellartimelock.write.Branding
import com.stellartimelock.write.ui.theme.Background
import com.stellartimelock.write.ui.theme.BackgroundModal
import com.stellartimelock.write.ui.theme.BackgroundSide
import com.stellartimelock.write.ui.theme.Border

/**
 * App bar that grows with font scale instead of clipping at Material3's
 * fixed 64.dp [androidx.compose.material3.TopAppBar] height, and that pads
 * for the status bar and display cutout while painting #161B22 behind them.
 */
@Composable
fun WriteTopBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Surface(color = BackgroundSide, tonalElevation = 0.dp, shadowElevation = 0.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WriteWindowInsets.topBar)
                .heightIn(min = 64.dp)
                .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (navigationIcon != null) {
                navigationIcon()
            } else {
                Spacer(Modifier.width(12.dp))
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                title()
            }
            actions()
        }
    }
}

/**
 * "by StellarTimeLock" wordmark, centered at the TOP of the document list
 * and editor content (below the top bar, not inside it). Small, styled like
 * the stellartimelock.com brand: muted "by", extra-bold StellarTimeLock in
 * the site's light text color with a soft teal glow.
 */
@Composable
fun WriteCredit(modifier: Modifier = Modifier) {
    val wordmark = buildAnnotatedString {
        withStyle(SpanStyle(color = BrandTextSecondary, fontWeight = FontWeight.Normal)) {
            append("by ")
        }
        withStyle(
            SpanStyle(
                color = BrandText,
                fontWeight = FontWeight.ExtraBold,
                shadow = Shadow(color = BrandTealGlow, blurRadius = 8f),
            )
        ) {
            append(Branding.BRAND)
        }
    }
    Text(
        text = wordmark,
        fontSize = 12.sp,
        letterSpacing = 0.2.sp,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .background(Background)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

/**
 * Slim StellarTimeLock promo pinned to the bottom of the document list.
 * Same brand look as [WriteCredit]. Tapping it opens stellartimelock.com in
 * the browser (the only action). Keeps the nav-bar area painted #0D1117.
 * Not shown in the editor so it never competes with typing or the keyboard.
 */
@Composable
fun WritePromoBanner(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val line = buildAnnotatedString {
        withStyle(SpanStyle(color = BrandTextSecondary, fontWeight = FontWeight.Normal)) {
            append("Free and open source \u00B7 more from ")
        }
        withStyle(
            SpanStyle(
                color = BrandText,
                fontWeight = FontWeight.ExtraBold,
                shadow = Shadow(color = BrandTealGlow, blurRadius = 8f),
            )
        ) {
            append(Branding.BRAND)
        }
        withStyle(SpanStyle(color = BrandTextSecondary, fontWeight = FontWeight.Normal)) {
            append("  \u203A")
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Background),
    ) {
        HorizontalDivider(color = Border, thickness = 1.dp)
        Text(
            text = line,
            fontSize = 12.sp,
            letterSpacing = 0.2.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = "Open stellartimelock.com", onClick = onClick)
                .windowInsetsPadding(WriteWindowInsets.horizontal)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .heightIn(min = 20.dp),
        )
        Spacer(
            Modifier
                .fillMaxWidth()
                .windowInsetsBottomHeight(WriteWindowInsets.bottom)
                .background(Background),
        )
    }
}

private val BrandText = Color(0xFFE7EBF3)
private val BrandTextSecondary = Color(0xFFA0A9BC)
private val BrandTealGlow = Color(0x5914B8A6)

/**
 * Editor status strip. Content sits above the navigation bar so the
 * window background (#0D1117) remains visible in the nav-bar region.
 */
@Composable
fun WriteBottomBar(
    content: @Composable RowScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Background),
    ) {
        HorizontalDivider(color = Border, thickness = 1.dp)
        Surface(color = BackgroundSide, tonalElevation = 0.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WriteWindowInsets.horizontal)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .heightIn(min = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
        Spacer(
            Modifier
                .fillMaxWidth()
                .windowInsetsBottomHeight(WriteWindowInsets.bottom)
                .background(Background),
        )
    }
}

/**
 * Dialog that stays inside the safe drawing area and scrolls when large
 * system font scale makes the title, body, or buttons taller than the screen.
 */
@Composable
fun WriteAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.windowInsetsPadding(WriteWindowInsets.content),
        containerColor = BackgroundModal,
        properties = DialogProperties(
            decorFitsSystemWindows = true,
            usePlatformDefaultWidth = true,
        ),
        title = title,
        text = text?.let { body ->
            {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    body()
                }
            }
        },
        confirmButton = confirmButton,
        dismissButton = dismissButton,
    )
}
