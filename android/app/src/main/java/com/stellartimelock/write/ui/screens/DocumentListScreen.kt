package com.stellartimelock.write.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stellartimelock.write.data.Document
import com.stellartimelock.write.data.WriteUiState
import com.stellartimelock.write.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentListScreen(
    state: WriteUiState,
    onPickRoot: () -> Unit,
    onNew: () -> Unit,
    onOpen: (Document) -> Unit,
    onDelete: (Document) -> Unit,
    onRename: (Document, String) -> Unit,
) {
    var renameTarget by remember { mutableStateOf<Document?>(null) }
    var deleteTarget by remember { mutableStateOf<Document?>(null) }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Write",
                        fontFamily = FontFamily.Default,
                        fontSize = 20.sp,
                        color = TextPrimary,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundSide,
                    titleContentColor = TextPrimary,
                ),
                actions = {
                    IconButton(onClick = onNew) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New document",
                            tint = Accent,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (state.rootUri != null) {
                FloatingActionButton(
                    onClick = onNew,
                    containerColor = Accent,
                    contentColor = Background,
                ) {
                    Icon(Icons.Default.Add, contentDescription = "New document")
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Background),
        ) {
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
                    maxLines = 1,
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

            if (state.rootUri == null) {
                WelcomePrompt(onPickRoot = onPickRoot, onNew = onNew)
            } else if (state.loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Accent)
                }
            } else if (state.documents.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "No documents yet",
                            color = TextMuted,
                            fontSize = 17.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Tap + to create your first document",
                            color = TextDim,
                            fontSize = 14.sp,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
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
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = BackgroundModal,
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
            .padding(start = 16.dp + leftBorderWidth, end = 8.dp, top = 14.dp, bottom = 14.dp),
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
            color = if (isActive) TextPrimary else TextPrimary,
            fontSize = 17.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
                onClick = onRename,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Default.DriveFileRenameOutline,
                    contentDescription = "Rename",
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }

    Divider(color = Border.copy(alpha = 0.4f), thickness = 0.5.dp, modifier = Modifier.padding(start = 16.dp))
}

@Composable
private fun WelcomePrompt(onPickRoot: () -> Unit, onNew: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(40.dp),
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
            )
            Text(
                text = "A simple, focused document editor.\nFiles are saved under OS/Write/ in the folder you choose.",
                color = TextMuted,
                fontSize = 15.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                lineHeight = 22.sp,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onPickRoot,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = Background,
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(0.7f),
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Choose save folder", fontSize = 15.sp)
            }
            OutlinedButton(
                onClick = onNew,
                border = ButtonDefaults.outlinedButtonBorder.copy(
                    brush = androidx.compose.ui.graphics.SolidColor(Border)
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(0.7f),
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BackgroundModal,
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
