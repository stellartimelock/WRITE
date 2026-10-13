package com.stellartimelock.write.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellartimelock.write.data.WriteUiState
import com.stellartimelock.write.ui.layout.WriteBottomBar
import com.stellartimelock.write.ui.layout.WriteCredit
import com.stellartimelock.write.ui.layout.WriteTopBar
import com.stellartimelock.write.ui.layout.WriteWindowInsets
import com.stellartimelock.write.ui.theme.Accent
import com.stellartimelock.write.ui.theme.Background
import com.stellartimelock.write.ui.theme.SaveReady
import com.stellartimelock.write.ui.theme.TextDim
import com.stellartimelock.write.ui.theme.TextMuted
import com.stellartimelock.write.ui.theme.TextPrimary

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
    val editorScroll = rememberScrollState()

    Scaffold(
        containerColor = Background,
        contentWindowInsets = WriteWindowInsets.content,
        topBar = {
            WriteTopBar(
                title = {
                    Text(
                        text = doc.name,
                        fontSize = 17.sp,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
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
                actions = {
                    if (state.isDirty) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Accent, CircleShape),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    val saveColor = if (state.isDirty) SaveReady else TextMuted
                    IconButton(onClick = onSave, enabled = state.isDirty) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = "Save",
                            tint = saveColor,
                        )
                    }
                },
            )
        },
        bottomBar = {
            WriteBottomBar {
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
                Text(
                    text = doc.name,
                    color = TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Background),
        ) {
            WriteCredit()
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Background),
            ) {
                BasicTextField(
                    value = state.editorContent,
                    onValueChange = onContentChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = maxHeight)
                        .verticalScroll(editorScroll)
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
    }
}
