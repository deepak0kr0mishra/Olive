package com.olive.diary.ui.custompages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.ui.components.OliveIcons
import com.olive.diary.ui.components.OliveTopBar
import com.olive.diary.ui.components.PaperCard
import com.olive.diary.ui.theme.LocalOlivePalette

@Composable
fun CustomPagesScreen(
    viewModel: CustomPagesViewModel,
    onBack: () -> Unit,
    onOpenPage: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalOlivePalette.current

    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingPage by remember { mutableStateOf<CustomPageEntity?>(null) }
    var deletingPage by remember { mutableStateOf<CustomPageEntity?>(null) }
    var pinningPage by remember { mutableStateOf<CustomPageEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .navigationBarsPadding(),
    ) {
        OliveTopBar(
            title = "All Pages",
            subtitle = "Custom pages outside 2027",
            onBack = onBack,
            actions = {
                IconButton(onClick = { showCreateDialog = true }) {
                    Icon(
                        imageVector = OliveIcons.Plus,
                        contentDescription = "New custom page",
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
        )

        if (state.pages.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "No custom pages yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.mutedInk,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary,
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                ) {
                    Text("Create Page")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.pages, key = { it.page.id }) { item ->
                    CustomPageRow(
                        item = item,
                        onOpen = { onOpenPage(item.page.id) },
                        onPin = { pinningPage = item.page },
                        onRename = { renamingPage = item.page },
                        onDelete = { deletingPage = item.page },
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        PageTitleDialog(
            dialogTitle = "New Custom Page",
            initialValue = "",
            confirmLabel = "Create",
            onConfirm = { title ->
                showCreateDialog = false
                viewModel.createPage(title, onCreated = onOpenPage)
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    val pageToRename = renamingPage
    if (pageToRename != null) {
        PageTitleDialog(
            dialogTitle = "Rename Page",
            initialValue = pageToRename.title,
            confirmLabel = "Save",
            onConfirm = { newTitle ->
                viewModel.renamePage(pageToRename.id, newTitle)
                renamingPage = null
            },
            onDismiss = { renamingPage = null },
        )
    }

    val pageToDelete = deletingPage
    if (pageToDelete != null) {
        Dialog(onDismissRequest = { deletingPage = null }) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.background,
                border = BorderStroke(1.dp, palette.border),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Delete \"${pageToDelete.title}\"?",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "This permanently removes the page and its text from this profile.",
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
                                viewModel.deletePage(pageToDelete.id)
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

    val pageToPin = pinningPage
    if (pageToPin != null) {
        Dialog(onDismissRequest = { pinningPage = null }) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.background,
                border = BorderStroke(1.dp, palette.border),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Pin \"${pageToPin.title}\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    for (slotIndex in 0..2) {
                        Surface(
                            onClick = {
                                viewModel.pinToSlot(pageToPin.id, slotIndex)
                                pinningPage = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = palette.surfaceCard,
                            border = BorderStroke(1.dp, palette.border),
                        ) {
                            Text(
                                text = "Home Slot ${slotIndex + 1}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.ink,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { pinningPage = null }) {
                            Text("Cancel", color = palette.mutedInk)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomPageRow(
    item: CustomPageListItem,
    onOpen: () -> Unit,
    onPin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    PaperCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.page.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.pinnedSlotIndex != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Pinned to Slot ${item.pinnedSlotIndex + 1}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.primary,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(onClick = onPin) {
                Icon(
                    imageVector = OliveIcons.Pin,
                    contentDescription = "Pin to home slot",
                    tint = if (item.pinnedSlotIndex != null) palette.primary else palette.mutedInk,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onRename) {
                Icon(
                    imageVector = OliveIcons.Edit,
                    contentDescription = "Rename",
                    tint = palette.mutedInk,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onDelete) {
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

@Composable
private fun PageTitleDialog(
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
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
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
                    label = { Text("Page title") },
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
