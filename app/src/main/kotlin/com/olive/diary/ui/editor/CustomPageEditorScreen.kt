package com.olive.diary.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.RichPaperEditorBody
import com.olive.diary.ui.components.SaveStatusLabel
import com.olive.diary.ui.theme.LocalOlivePalette

@Composable
fun CustomPageEditorScreen(
    viewModel: CustomPageEditorViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current
    var showRenameDialog by remember { mutableStateOf(false) }

    val navigateBack = {
        viewModel.flushSave()
        onBack()
    }

    BackHandler(onBack = navigateBack)

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.flushSave()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.flushSave()
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.flushSave() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        OliveTopBar(
            title = state.title.ifEmpty { "Page" },
            subtitle = if (!state.isLoading && !state.notFound) "${state.document.wordCount()} words" else null,
            onBack = navigateBack,
            actions = {
                SaveStatusLabel(status = state.saveStatus)
                if (!state.isLoading && !state.notFound) {
                    IconButton(onClick = { showRenameDialog = true }) {
                        Icon(
                            imageVector = OliveIcons.Edit,
                            contentDescription = "Rename page",
                            tint = palette.ink,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            },
        )

        when {
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = "Opening page…", color = palette.mutedInk)
                }
            }
            state.notFound -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = "This page is no longer available.", color = palette.mutedInk)
                }
            }
            else -> {
                RichPaperEditorBody(
                    document = state.document,
                    onDocumentChange = viewModel::onDocumentChange,
                    mediaStorage = viewModel.mediaStorage,
                    placeholder = "Write notes, lists, or ideas…",
                )
            }
        }
    }

    if (showRenameDialog) {
        var draftTitle by remember(state.title) { mutableStateOf(state.title) }
        Dialog(onDismissRequest = { showRenameDialog = false }) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.background,
                border = BorderStroke(1.dp, palette.border),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Rename Page",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Title") },
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { showRenameDialog = false }) {
                            Text("Cancel", color = palette.mutedInk)
                        }
                        TextButton(
                            onClick = {
                                viewModel.renameTitle(draftTitle)
                                showRenameDialog = false
                            },
                            enabled = draftTitle.trim().isNotEmpty(),
                        ) {
                            Text("Save", color = palette.primary)
                        }
                    }
                }
            }
        }
    }
}
