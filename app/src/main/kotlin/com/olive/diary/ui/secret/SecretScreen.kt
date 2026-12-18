package com.olive.diary.ui.secret

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.data.repository.SecretPageSummary
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.components.RichPaperEditorBody
import com.olive.diary.ui.components.SaveStatusLabel
import com.olive.diary.ui.theme.LocalOlivePalette

@Composable
fun SecretScreen(
    viewModel: SecretViewModel,
    onSecureWindowChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current

    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingPage by remember { mutableStateOf<SecretPageSummary?>(null) }
    var deletingPage by remember { mutableStateOf<SecretPageSummary?>(null) }
    var showEraseConfirmDialog by remember { mutableStateOf(false) }

    val activeEditor = state.activeEditor

    val handleBack: () -> Unit = {
        if (activeEditor != null) {
            viewModel.closeEditor()
        } else {
            viewModel.flushAndLock()
            onBack()
        }
    }

    BackHandler(onBack = handleBack)

    // Exclude Secret Pages (Pattern Gate, List, and Editor) from screenshots & Android Recents.
    DisposableEffect(Unit) {
        onSecureWindowChanged(true)
        onDispose {
            viewModel.flushAndLock()
            onSecureWindowChanged(false)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.flushAndLock()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.flushAndLock()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        if (activeEditor != null && state.phase == SecretGatePhase.UNLOCKED) {
            OliveTopBar(
                title = activeEditor.title,
                subtitle = "Secret · ${activeEditor.document.wordCount()} words",
                onBack = { viewModel.closeEditor() },
                actions = {
                    SaveStatusLabel(status = activeEditor.saveStatus)
                    IconButton(
                        onClick = {
                            renamingPage = SecretPageSummary(
                                id = activeEditor.pageId,
                                profileId = state.profileId ?: 0L,
                                title = activeEditor.title,
                                createdAt = 0L,
                                updatedAt = 0L,
                            )
                        },
                    ) {
                        Icon(
                            imageVector = OliveIcons.Edit,
                            contentDescription = "Rename secret page",
                            tint = palette.ink,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = { viewModel.flushAndLock() }) {
                        Icon(
                            imageVector = OliveIcons.Lock,
                            contentDescription = "Lock secret pages",
                            tint = palette.ink,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
            )
            RichPaperEditorBody(
                document = activeEditor.document,
                onDocumentChange = viewModel::onEditorDocumentChange,
                mediaStorage = viewModel.mediaStorage,
                secretProfileId = state.profileId,
                placeholder = "Private thoughts…",
            )
        } else {
            OliveTopBar(
                title = "Secret Pages",
                subtitle = if (state.phase == SecretGatePhase.UNLOCKED) "Encrypted at rest" else "4-dot pattern lock",
                onBack = handleBack,
                actions = {
                    if (state.phase == SecretGatePhase.UNLOCKED) {
                        IconButton(onClick = { showCreateDialog = true }) {
                            Icon(
                                imageVector = OliveIcons.Plus,
                                contentDescription = "New secret page",
                                tint = palette.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(onClick = { viewModel.flushAndLock() }) {
                            Icon(
                                imageVector = OliveIcons.Lock,
                                contentDescription = "Lock",
                                tint = palette.ink,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
            )

            AnimatedContent(
                targetState = state.phase,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "secret_pages_phase",
            ) { phase ->
                when (phase) {
                    SecretGatePhase.LOADING -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(text = "Loading…", color = palette.mutedInk)
                        }
                    }
                    SecretGatePhase.CREATE_PATTERN,
                    SecretGatePhase.CONFIRM_PATTERN,
                    SecretGatePhase.ENTER_PATTERN,
                    -> {
                        PatternGateContent(
                            phase = phase,
                            errorMessage = state.errorMessage,
                            canResetAfterFailures = state.canResetAfterFailures,
                            onPatternCompleted = viewModel::onPatternDrawn,
                            onPatternIncomplete = viewModel::onPatternIncomplete,
                            onRequestReset = { showEraseConfirmDialog = true },
                        )
                    }
                    SecretGatePhase.UNLOCKED -> {
                        SecretPagesListContent(
                            pages = state.secretPages,
                            onCreateClick = { showCreateDialog = true },
                            onOpen = viewModel::openSecretPage,
                            onRename = { renamingPage = it },
                            onDelete = { deletingPage = it },
                        )
                    }
                }
            }
        }
    }

    if (showEraseConfirmDialog) {
        Dialog(onDismissRequest = { showEraseConfirmDialog = false }) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.background,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Reset Pattern & Erase Secret Pages?",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Resetting your forgotten pattern will permanently erase all secret pages and secret images in this profile. Your regular 2027 daily entries and custom pages are not affected.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedInk,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { showEraseConfirmDialog = false }) {
                            Text("Cancel", color = palette.mutedInk)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                showEraseConfirmDialog = false
                                viewModel.eraseAllAndResetPattern()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.error,
                                contentColor = palette.background,
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        ) {
                            Text("Erase & Reset")
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        SecretTitleDialog(
            dialogTitle = "New Secret Page",
            initialValue = "",
            confirmLabel = "Create",
            onConfirm = { title ->
                showCreateDialog = false
                viewModel.createSecretPage(title)
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    val toRename = renamingPage
    if (toRename != null) {
        SecretTitleDialog(
            dialogTitle = "Rename Secret Page",
            initialValue = toRename.title,
            confirmLabel = "Save",
            onConfirm = { newTitle ->
                viewModel.renameSecretPage(toRename.id, newTitle)
                renamingPage = null
            },
            onDismiss = { renamingPage = null },
        )
    }

    val toDelete = deletingPage
    if (toDelete != null) {
        Dialog(onDismissRequest = { deletingPage = null }) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.background,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Delete \"${toDelete.title}\"?",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "This permanently removes this encrypted secret page.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedInk,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { deletingPage = null }) {
                            Text("Cancel", color = palette.mutedInk)
                        }
                        TextButton(
                            onClick = {
                                viewModel.deleteSecretPage(toDelete.id)
                                deletingPage = null
                            },
                        ) {
                            Text("Delete", color = palette.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PatternGateContent(
    phase: SecretGatePhase,
    errorMessage: String?,
    canResetAfterFailures: Boolean,
    onPatternCompleted: (List<Int>) -> Unit,
    onPatternIncomplete: () -> Unit,
    onRequestReset: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val heading = when (phase) {
        SecretGatePhase.CREATE_PATTERN -> "Draw a 4-dot pattern"
        SecretGatePhase.CONFIRM_PATTERN -> "Draw pattern again to confirm"
        SecretGatePhase.ENTER_PATTERN -> "Draw pattern to unlock"
        else -> ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = OliveIcons.Lock,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(26.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = heading,
                style = MaterialTheme.typography.titleMedium,
                color = palette.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = errorMessage ?: "Connect 4 dots on the grid",
                style = MaterialTheme.typography.bodySmall,
                color = if (errorMessage != null) palette.error else palette.mutedInk,
                textAlign = TextAlign.Center,
            )
        }

        PatternLockGrid(
            onPatternCompleted = onPatternCompleted,
            onPatternIncomplete = onPatternIncomplete,
            modifier = Modifier.width(276.dp),
        )

        if (phase == SecretGatePhase.ENTER_PATTERN && canResetAfterFailures) {
            TextButton(onClick = onRequestReset) {
                Text(
                    text = "Reset pattern (erases all secret pages)",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.error,
                    textAlign = TextAlign.Center,
                )
            }
        } else if (phase == SecretGatePhase.CREATE_PATTERN || phase == SecretGatePhase.CONFIRM_PATTERN) {
            Text(
                text = "Stored offline with PBKDF2 hash & AES-256-GCM encryption.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedInk,
                textAlign = TextAlign.Center,
            )
        } else {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SecretPagesListContent(
    pages: List<SecretPageSummary>,
    onCreateClick: () -> Unit,
    onOpen: (Long) -> Unit,
    onRename: (SecretPageSummary) -> Unit,
    onDelete: (SecretPageSummary) -> Unit,
) {
    val palette = LocalOlivePalette.current
    if (pages.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "No secret pages yet.",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.mutedInk,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onCreateClick,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary,
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
            ) {
                Text("New Secret Page")
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(pages, key = { it.id }) { page ->
                PaperCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(page.id) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = page.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onRename(page) }) {
                            Icon(
                                imageVector = OliveIcons.Edit,
                                contentDescription = "Rename",
                                tint = palette.mutedInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(onClick = { onDelete(page) }) {
                            Icon(
                                imageVector = OliveIcons.Trash,
                                contentDescription = "Delete",
                                tint = palette.mutedInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SecretTitleDialog(
    dialogTitle: String,
    initialValue: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var draft by remember(initialValue) { mutableStateOf(initialValue) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Title") },
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.mutedInk)
                    }
                    TextButton(
                        onClick = { onConfirm(draft) },
                        enabled = draft.trim().isNotEmpty(),
                    ) {
                        Text(confirmLabel, color = palette.primary)
                    }
                }
            }
        }
    }
}
