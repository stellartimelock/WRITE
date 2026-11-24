package com.stellartimelock.write

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.stellartimelock.write.data.WriteViewModel
import com.stellartimelock.write.docs.DocEdit
import com.stellartimelock.write.ui.layout.WriteWindowInsets
import com.stellartimelock.write.ui.screens.DocumentEditorScreen
import com.stellartimelock.write.ui.screens.DocumentListScreen
import com.stellartimelock.write.ui.screens.SettingsScreen
import com.stellartimelock.write.ui.screens.IntroScreen
import com.stellartimelock.write.ui.layout.WriteAlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.stellartimelock.write.ui.theme.Accent
import com.stellartimelock.write.ui.theme.TextMuted
import com.stellartimelock.write.ui.theme.TextPrimary
import androidx.compose.ui.platform.LocalContext
import com.stellartimelock.write.ui.theme.Background
import com.stellartimelock.write.ui.theme.WriteTheme

class MainActivity : ComponentActivity() {

    private val viewModel: WriteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 15 (OnePlus 13R) forces edge-to-edge when targetSdk is 35.
        // Keep dark bar icons and the existing bar colors on older APIs;
        // Compose paints those same colors behind the transparent bars.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#161B22")),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#0D1117")),
        )
        if (savedInstanceState == null) {
            viewModel.openIncoming(intent)
        }
        setContent {
            WriteTheme {
                WriteApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.openIncoming(intent)
    }
}

private object Route {
    const val LIST = "list"
    const val EDITOR = "editor"
    const val SETTINGS = "settings"
}

@Composable
private fun WriteApp(viewModel: WriteViewModel) {
    val state by viewModel.state.collectAsState()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("write_prefs", android.content.Context.MODE_PRIVATE) }
    var showIntro by rememberSaveable { mutableStateOf(!prefs.getBoolean("intro_hidden", false)) }

    // True while the folder picker is open because the user tapped + before
    // choosing a folder; the new document is created once a folder is picked.
    var newAfterPick by rememberSaveable { mutableStateOf(false) }
    var openAfterPick by rememberSaveable { mutableStateOf(false) }

    val openEditor: () -> Unit = {
        if (navController.currentDestination?.route != Route.EDITOR) {
            navController.navigate(Route.EDITOR)
        }
    }

    // Storage Access Framework folder picker
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        val createAfter = newAfterPick
        val waitingOpen = openAfterPick
        newAfterPick = false
        openAfterPick = false
        if (uri != null) {
            viewModel.onRootPicked(uri, createAfter = createAfter) { openEditor() }
        } else if (waitingOpen) {
            viewModel.cancelPendingOpen()
        }
    }

    val openFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.openExternal(uri)
    }

    // + (top bar, floating button, welcome button): with no folder chosen,
    // open the folder picker first; otherwise create and open a document.
    val onNew: () -> Unit = {
        if (state.rootUri == null) {
            newAfterPick = true
            folderPicker.launch(null)
        } else {
            viewModel.createDocument { openEditor() }
        }
    }

    LaunchedEffect(state.needsFolder) {
        if (state.needsFolder) {
            viewModel.consumeNeedsFolder()
            openAfterPick = true
            folderPicker.launch(null)
        }
    }

    LaunchedEffect(state.editorNonce) {
        if (state.editorNonce > 0 && state.activeDoc != null) {
            showIntro = false
            openEditor()
        }
    }

    // Show toasts as snackbars
    LaunchedEffect(state.toast) {
        val msg = state.toast
        if (msg != null) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearToast()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
    ) {
        NavHost(
            navController = navController,
            startDestination = Route.LIST,
            enterTransition = { slideInHorizontally(initialOffsetX = { it }) + fadeIn() },
            exitTransition = { slideOutHorizontally(targetOffsetX = { -it / 3 }) + fadeOut() },
            popEnterTransition = { slideInHorizontally(initialOffsetX = { -it / 3 }) + fadeIn() },
            popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() },
        ) {
            composable(Route.LIST) {
                DocumentListScreen(
                    state = state,
                    onPickRoot = {
                        folderPicker.launch(null)
                    },
                    onNew = onNew,
                    onOpen = { doc ->
                        viewModel.openDocument(doc)
                        navController.navigate(Route.EDITOR)
                    },
                    onDelete = viewModel::deleteDocument,
                    onRename = { doc, name -> viewModel.renameDocument(doc, name) },
                    onOpenFile = { openFile.launch(DocEdit.PICKER_MIME) },
                    onSettings = { navController.navigate(Route.SETTINGS) },
                )
            }

            composable(Route.SETTINGS) {
                SettingsScreen(onBack = { navController.popBackStack() }, onShowIntro = { showIntro = true })
            }

            composable(Route.EDITOR) {
                DocumentEditorScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onContentChange = viewModel::onContentChange,
                    onWordChange = viewModel::onWordChange,
                    onSave = viewModel::saveActive,
                )
            }
        }

        if (state.confirmShrink) {
            WriteAlertDialog(
                onDismissRequest = { viewModel.dismissShrink() },
                title = { Text("Save this smaller file?", color = TextPrimary) },
                text = {
                    Text(
                        "This save is much smaller than the file. A backup is kept in StellarTimeLock backups/Write/Backups.",
                        color = TextMuted,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.confirmShrinkSave() }) {
                        Text("Save", color = Accent)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissShrink() }) {
                        Text("Cancel", color = TextMuted)
                    }
                },
            )
        }

        if (state.askRepoint && !showIntro) {
            WriteAlertDialog(
                onDismissRequest = { viewModel.onRepointPromptDone() },
                title = { Text("Find Write's folder", color = TextPrimary) },
                text = {
                    Text(
                        "Write can't find its save folder. Choose the folder that holds " +
                            "\"StellarTimeLock backups\" (or that folder itself) so Write can keep saving there.",
                        color = TextMuted,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.onRepointPromptDone()
                        folderPicker.launch(null)
                    }) { Text("Choose folder", color = Accent) }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.onRepointPromptDone() }) {
                        Text("Not now", color = TextMuted)
                    }
                },
            )
        }

        if (showIntro) {
            IntroScreen(
                onGotIt = { showIntro = false },
                onDontShowAgain = {
                    prefs.edit().putBoolean("intro_hidden", true).apply()
                    showIntro = false
                },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WriteWindowInsets.floating),
        )
    }
}
