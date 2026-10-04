package com.stellartimelock.write.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellartimelock.write.data.WriteUiState
import com.stellartimelock.write.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentEditorScreen(
    state: WriteUiState,
    onBack: () -> Unit,
    onContentChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    val doc = state.activeDoc ?: return
    val wordCount = remember(state.editorContent) {
        state.editorContent.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    }
    val charCount = state.editorContent.length

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = doc.name,
                        fontSize = 17.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextMuted,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundSide,
                    titleContentColor = TextPrimary,
                ),
                actions = {
                    // dirty indicator dot
                    if (state.isDirty) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Accent, androidx.compose.foundation.shape.CircleShape),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    // save button
                    val saveColor = if (state.isDirty) SaveReady else TextMuted
                    IconButton(onClick = onSave, enabled = state.isDirty) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = "Save (Ctrl+S)",
                            tint = saveColor,
                        )
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = BackgroundSide,
                tonalElevation = 0.dp,
            ) {
                Divider(color = Border, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = "$wordCount words",
                        color = TextMuted,
                        fontSize = 12.sp,
                    )
                    Text(
                        text = "$charCount chars",
                        color = TextMuted,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = doc.name,
                        color = TextDim,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 200.dp),
                    )
                }
            }
        },
    ) { padding ->
        BasicTextField(
            value = state.editorContent,
            onValueChange = onContentChange,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Background)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            textStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 18.sp,
                lineHeight = 30.sp,
                color = TextPrimary,
            ),
            cursorBrush = SolidColor(Accent),
            decorationBox = { inner ->
                Box {
                    if (state.editorContent.isEmpty()) {
                        Text(
                            text = "Start writing…",
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 18.sp,
                                lineHeight = 30.sp,
                                color = TextDim,
                            ),
                        )
                    }
                    inner()
                }
            },
        )
    }
}
