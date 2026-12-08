package com.stellartimelock.write.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellartimelock.write.Branding
import com.stellartimelock.write.data.Document
import com.stellartimelock.write.data.WriteUiState
import com.stellartimelock.write.ui.layout.WriteAlertDialog
import com.stellartimelock.write.ui.layout.WriteCredit
import com.stellartimelock.write.ui.layout.WritePromoBanner
import com.stellartimelock.write.ui.layout.WriteTopBar
import com.stellartimelock.write.ui.layout.WriteWindowInsets
import com.stellartimelock.write.ui.theme.Accent
import com.stellartimelock.write.ui.theme.Background
import com.stellartimelock.write.ui.theme.BackgroundActive
import com.stellartimelock.write.ui.theme.BackgroundSide
import com.stellartimelock.write.ui.theme.Border
import com.stellartimelock.write.ui.theme.Danger
import com.stellartimelock.write.ui.theme.TextDim
import com.stellartimelock.write.ui.theme.TextMuted
import com.stellartimelock.write.ui.theme.TextPrimary

@Composable
fun DocumentListScreen(
    state: WriteUiState,
    onPickRoot: () -> Unit,
    onNew: () -> Unit,
    onOpen: (Document) -> Unit,
    onDelete: (Document) -> Unit,
    onRename: (Document, String) -> Unit,
    onOpenFile: () -> Unit = {},
    onSettings: () -> Unit = {},
) {
    var renameTarget by remember { mutableStateOf<Document?>(null) }
    var deleteTarget by remember { mutableStateOf<Document?>(null) }
    val context = LocalContext.current

    Scaffold(
        containerColor = Background,
        contentWindowInsets = WriteWindowInsets.content,
        topBar = {
            WriteTopBar(
                title = {
                    Text(
                        text = "Write",
                        fontFamily = FontFamily.Default,
                        fontSize = 20.sp,
                        color = TextPrimary,
                    )
                },
                actions = {
                    IconButton(onClick = onOpenFile) {
                        Icon(
                            imageVector = Icons.Default.FileOpen,
                            contentDescription = "Open file",
                            tint = TextMuted,
                        )
                    }
                    IconButton(onClick = onNew) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New document",
                            tint = Accent,
                        )
                    }
                    IconButton(onClick = onSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = TextMuted,
                        )
                    }
                },
            )
        },
        bottomBar = {
            WritePromoBanner(
                onClick = {
                    openUri(context, Intent(Intent.ACTION_VIEW, Uri.parse(Branding.SITE_URL)))
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNew,
                containerColor = Accent,
                contentColor = Background,
            ) {
                Icon(Icons.Default.Add, contentDescription = "New document")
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

            // Save-root indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BackgroundSide)
                    .clickable { onPickRoot() }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp),
                )
                val rootLabel = if (state.rootUri != null) {
                    state.rootUri.lastPathSegment?.substringAfterLast(':')
                        ?: state.rootUri.toString()
                } else {
                    "Tap to choose save folder"
                }
                Text(
                    text = rootLabel,
                    fontSize = 13.sp,
                    color = if (state.rootUri != null) TextMuted else Accent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = TextDim,
                    modifier = Modifier.size(16.dp),
                )
            }

            Divider(color = Border, thickness = 1.dp)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (state.rootUri == null) {
                    WelcomePrompt(onPickRoot = onPickRoot, onNew = onNew)
                } else if (state.loading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Accent)
                    }
                } else if (state.documents.isEmpty()) {
                    EmptyDocumentsHint()
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp),
                    ) {
                        items(state.documents, key = { it.uri.toString() }) { doc ->
                            DocumentRow(
                                doc = doc,
                                isActive = state.activeDoc?.uri == doc.uri,
                                onOpen = { onOpen(doc) },
                                onRename = { renameTarget = doc },
                                onDelete = { deleteTarget = doc },
                            )
                        }
                    }
                }
            }

        }
    }

    // ── Rename dialog ─────────────────────────────────────────────────────────
    renameTarget?.let { doc ->
        RenameDialog(
            current = doc.name.substringBeforeLast('.'),
            onConfirm = { newName ->
                onRename(doc, newName)
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }

    // ── Delete confirmation dialog ─────────────────────────────────────────────
    deleteTarget?.let { doc ->
        WriteAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = {
                Text("Delete \"${doc.name}\"?", color = TextPrimary, fontSize = 18.sp)
            },
            text = {
                Text(
                    "This cannot be undone.",
                    color = TextMuted,
                    fontSize = 15.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(doc)
                    deleteTarget = null
                }) {
                    Text("Delete", color = Danger, fontSize = 15.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = TextMuted, fontSize = 15.sp)
                }
            },
        )
    }
}

@Composable
private fun DocumentRow(
    doc: Document,
    isActive: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val bg = if (isActive) BackgroundActive else Background
    val leftBorderWidth = if (isActive) 3.dp else 0.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .clickable(onClick = onOpen)
            .padding(start = 16.dp + leftBorderWidth, end = 4.dp, top = 10.dp, bottom = 10.dp)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isActive) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Accent)
            )
            Spacer(Modifier.width(10.dp))
        }

        Icon(
            imageVector = Icons.Default.TextSnippet,
            contentDescription = null,
            tint = if (isActive) Accent else TextMuted,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = doc.name,
            color = TextPrimary,
            fontSize = 17.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onRename) {
            Icon(
                Icons.Default.DriveFileRenameOutline,
                contentDescription = "Rename",
                tint = TextMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Default.Delete,
                contentDescription = "Delete",
                tint = TextMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }

    Divider(color = Border.copy(alpha = 0.4f), thickness = 0.5.dp, modifier = Modifier.padding(start = 16.dp))
}

@Composable
private fun EmptyDocumentsHint() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                "No documents yet",
                color = TextMuted,
                fontSize = 17.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Tap + to create your first document",
                color = TextDim,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WelcomePrompt(onPickRoot: () -> Unit, onNew: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            Icon(
                imageVector = Icons.Default.EditNote,
                contentDescription = null,
                tint = Accent,
                modifier = Modifier.size(64.dp),
            )
            Text(
                text = "Write",
                color = TextPrimary,
                fontSize = 30.sp,
                fontFamily = FontFamily.Default,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "A simple, focused document editor.\nFiles are saved in StellarTimeLock backups/Write/ inside the folder you choose.\nChoose a save folder first. Tapping + will ask you for one.",
                color = TextMuted,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onPickRoot,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = Background,
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp),
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Choose save folder", fontSize = 15.sp)
            }
            OutlinedButton(
                onClick = onNew,
                border = ButtonDefaults.outlinedButtonBorder.copy(
                    brush = SolidColor(Border)
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("New document", fontSize = 15.sp, color = TextMuted)
            }
        }
    }
}

@Composable
private fun RenameDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(current) }
    WriteAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename document", color = TextPrimary, fontSize = 18.sp) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Border,
                    cursorColor = Accent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
            ) {
                Text("Rename", color = Accent, fontSize = 15.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted, fontSize = 15.sp)
            }
        },
    )
}
