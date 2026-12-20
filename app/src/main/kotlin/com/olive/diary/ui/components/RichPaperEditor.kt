package com.olive.diary.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.roundToInt
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import com.olive.diary.data.media.MediaStorage
import com.olive.diary.data.model.FormatAttribute
import com.olive.diary.data.model.InlineStyle
import com.olive.diary.data.model.PageBlock
import com.olive.diary.data.model.PageDocument
import com.olive.diary.data.model.PaperStyle
import com.olive.diary.data.model.RichTextLogic
import com.olive.diary.data.model.TextAlignMode
import com.olive.diary.data.model.toggleLinePrefixOnBlock
import com.olive.diary.ui.theme.LocalOlivePalette
import com.olive.diary.ui.theme.OliveWritingFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Rich paper-notebook editor supporting per-page ruling (blank/lined/dotted/ruled),
 * 10 offline fonts, Bold/Italic/Underline, text alignment, bullets/checkboxes, tables,
 * dividers, and offline images.
 */
@Composable
fun RichPaperEditorBody(
    document: PageDocument,
    onDocumentChange: (PageDocument) -> Unit,
    mediaStorage: MediaStorage?,
    secretProfileId: Long? = null,
    readOnly: Boolean = false,
    showDailyHeader: Boolean = false,
    middleContent: (@Composable () -> Unit)? = null,
    placeholder: String = "Write here…",
    modifier: Modifier = Modifier,
) {
    val palette = LocalOlivePalette.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val density = LocalDensity.current

    val writingFont = remember(document.fontId) { OliveWritingFont.fromId(document.fontId) }
    val writingFontFamily = remember(writingFont) { writingFont.fontFamily() }
    val lineHeightSp = 28.sp
    val lineStepPx = with(density) { lineHeightSp.toPx() }
    val topPadDp = 16.dp
    val topPadPx = with(density) { topPadDp.toPx() }
    val dotStepPx = with(density) { 20.dp.toPx() }
    val dotRadiusPx = with(density) { 1.15.dp.toPx() }
    val marginXPx = with(density) { 32.dp.toPx() }
    val strokeWidthPx = with(density) { 1.dp.toPx() }

    // Keep per-block TextFieldValue so IME cursor/selection stays rock-solid.
    val fieldValues = remember { mutableStateMapOf<String, TextFieldValue>() }
    var focusedBlockId by remember { mutableStateOf<String?>(null) }
    var activeInlineStyle by remember { mutableStateOf(InlineStyle()) }

    var showPageSetupDialog by remember { mutableStateOf(false) }
    var showInsertDialog by remember { mutableStateOf(false) }
    var showTableConfigDialog by remember { mutableStateOf(false) }
    var activeImageEditId by remember { mutableStateOf<String?>(null) }
    var previewImageTarget by remember { mutableStateOf<Pair<PageBlock.ImageBlock, Bitmap>?>(null) }
    var mediaError by remember { mutableStateOf<String?>(null) }

    val activeTextBlock: PageBlock.TextBlock? = remember(document.blocks, focusedBlockId) {
        document.blocks.filterIsInstance<PageBlock.TextBlock>()
            .firstOrNull { it.id == focusedBlockId }
            ?: document.blocks.filterIsInstance<PageBlock.TextBlock>().firstOrNull()
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null && mediaStorage != null) {
            scope.launch {
                val imported = runCatching {
                    withContext(Dispatchers.IO) {
                        mediaStorage.importImage(uri, encryptedForSecretProfileId = secretProfileId)
                    }
                }
                if (imported.isSuccess) {
                    val fileName = imported.getOrThrow()
                    val imageBlock = PageBlock.ImageBlock(fileName = fileName)
                    onDocumentChange(insertBlockAfterActive(document, focusedBlockId, imageBlock))
                } else {
                    mediaError = imported.exceptionOrNull()?.message ?: "Could not insert image."
                }
            }
        }
    }

    val horizontalTextPadding = if (document.paperStyle == PaperStyle.RULED) {
        Modifier.padding(start = 42.dp, end = 20.dp)
    } else {
        Modifier.padding(horizontal = 24.dp)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Scrollable paper: optional Daily Header (rating + title) above the ruled paper canvas
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
        ) {
            if (showDailyHeader) {
                DailyPageHeader(
                    title = document.dayTitle,
                    rating = document.dayRating,
                    fontFamily = writingFontFamily,
                    readOnly = readOnly,
                    onTitleChange = { nextTitle ->
                        if (!readOnly) onDocumentChange(document.copy(dayTitle = nextTitle))
                    },
                    onRatingSelect = { selected ->
                        if (!readOnly) {
                            val next = if (document.dayRating == selected) null else selected
                            onDocumentChange(document.copy(dayRating = next))
                        }
                    },
                )
                HairlineDivider()
            }

            if (middleContent != null) {
                middleContent()
                HairlineDivider()
            }

            // Paper canvas + blocks
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 460.dp)
                    .drawBehind {
                    when (document.paperStyle) {
                        PaperStyle.PLAIN -> Unit
                        PaperStyle.LINED -> {
                            var y = topPadPx + lineStepPx
                            val color = palette.border.copy(alpha = 0.75f)
                            while (y < size.height) {
                                drawLine(
                                    color = color,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = strokeWidthPx,
                                )
                                y += lineStepPx
                            }
                        }
                        PaperStyle.DOTTED -> {
                            val color = palette.border.copy(alpha = 0.95f)
                            var y = topPadPx + dotStepPx / 2f
                            while (y < size.height) {
                                var x = dotStepPx
                                while (x < size.width) {
                                    drawCircle(
                                        color = color,
                                        radius = dotRadiusPx,
                                        center = Offset(x, y),
                                    )
                                    x += dotStepPx
                                }
                                y += dotStepPx
                            }
                        }
                        PaperStyle.RULED -> {
                            val lineColor = palette.border.copy(alpha = 0.75f)
                            var y = topPadPx + lineStepPx
                            while (y < size.height) {
                                drawLine(
                                    color = lineColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = strokeWidthPx,
                                )
                                y += lineStepPx
                            }
                            drawLine(
                                color = palette.primaryMuted.copy(alpha = 0.35f),
                                start = Offset(marginXPx, 0f),
                                end = Offset(marginXPx, size.height),
                                strokeWidth = strokeWidthPx,
                            )
                        }
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 460.dp)
                    .padding(top = topPadDp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                document.blocks.forEachIndexed { index, block ->
                    when (block) {
                        is PageBlock.TextBlock -> {
                            val currentVal = fieldValues[block.id]?.let { existing ->
                                if (existing.text == block.text) existing
                                else TextFieldValue(block.text, TextRange(block.text.length))
                            } ?: TextFieldValue(block.text, TextRange(block.text.length)).also {
                                fieldValues[block.id] = it
                            }

                            val visualTransformation = remember(block.spans, block.alignments) {
                                RichTextLogic.visualTransformation(block.spans, block.alignments)
                            }
                            val textStyle = remember(
                                writingFontFamily,
                                palette.ink,
                                block.alignment,
                            ) {
                                TextStyle(
                                    fontFamily = writingFontFamily,
                                    fontSize = 17.sp,
                                    lineHeight = lineHeightSp,
                                    color = palette.ink,
                                    textAlign = block.alignment.toComposeTextAlign(),
                                )
                            }
                            val isOnlyAndLast = document.blocks.size == 1 && index == 0

                            BasicTextField(
                                value = currentVal,
                                readOnly = readOnly,
                                onValueChange = { incoming ->
                                    if (readOnly) return@BasicTextField
                                    val previousText = currentVal.text
                                    fieldValues[block.id] = incoming
                                    if (incoming.text != previousText) {
                                        val updatedSpans = RichTextLogic.adjustSpansForTextEdit(
                                            oldText = previousText,
                                            newText = incoming.text,
                                            oldSpans = block.spans,
                                            activeStyle = activeInlineStyle,
                                        )
                                        val updatedAlignments = RichTextLogic.adjustAlignmentsForTextEdit(
                                            oldText = previousText,
                                            newText = incoming.text,
                                            baseAlignment = block.alignment,
                                            oldAlignments = block.alignments,
                                        )
                                        val updatedBlock = block.copy(
                                            text = incoming.text,
                                            spans = updatedSpans,
                                            alignments = updatedAlignments,
                                        )
                                        onDocumentChange(replaceBlock(document, updatedBlock))
                                    } else {
                                        activeInlineStyle = RichTextLogic.activeStyleAtSelection(
                                            spans = block.spans,
                                            selectionStart = incoming.selection.start,
                                            selectionEnd = incoming.selection.end,
                                            textLength = incoming.text.length,
                                            text = incoming.text,
                                        )
                                    }
                                },
                                visualTransformation = visualTransformation,
                                textStyle = textStyle,
                                cursorBrush = SolidColor(palette.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(horizontalTextPadding)
                                    .then(
                                        if (isOnlyAndLast) Modifier.defaultMinSize(minHeight = 360.dp)
                                        else if (index == document.blocks.lastIndex) Modifier.defaultMinSize(minHeight = 140.dp)
                                        else Modifier,
                                    )
                                    .onFocusChanged { focusState ->
                                        if (focusState.isFocused) {
                                            focusedBlockId = block.id
                                            val sel = fieldValues[block.id]?.selection ?: TextRange(block.text.length)
                                            activeInlineStyle = RichTextLogic.activeStyleAtSelection(
                                                spans = block.spans,
                                                selectionStart = sel.start,
                                                selectionEnd = sel.end,
                                                textLength = block.text.length,
                                                text = block.text,
                                            )
                                        }
                                    },
                                decorationBox = { inner ->
                                    if (block.text.isEmpty() && index == 0) {
                                        Text(
                                            text = placeholder,
                                            style = textStyle.copy(
                                                color = palette.mutedInk.copy(alpha = 0.6f),
                                            ),
                                        )
                                    }
                                    inner()
                                },
                            )
                        }

                        is PageBlock.TableBlock -> {
                            TableBlockEditor(
                                block = block,
                                fontFamily = writingFontFamily,
                                readOnly = readOnly,
                                modifier = horizontalTextPadding,
                                onUpdate = { updated ->
                                    if (!readOnly) onDocumentChange(replaceBlock(document, updated))
                                },
                                onDelete = {
                                    if (!readOnly) onDocumentChange(removeBlock(document, block.id))
                                },
                            )
                        }

                        is PageBlock.ImageBlock -> {
                            ImageBlockCard(
                                block = block,
                                mediaStorage = mediaStorage,
                                secretProfileId = secretProfileId,
                                readOnly = readOnly,
                                isEditing = !readOnly && activeImageEditId == block.id,
                                modifier = horizontalTextPadding,
                                onToggleEdit = {
                                    if (!readOnly) {
                                        activeImageEditId = if (activeImageEditId == block.id) null else block.id
                                    }
                                },
                                onUpdate = { updated ->
                                    if (!readOnly) onDocumentChange(replaceBlock(document, updated))
                                },
                                onPreview = { bmp -> previewImageTarget = block to bmp },
                                onDelete = {
                                    if (!readOnly) {
                                        if (activeImageEditId == block.id) activeImageEditId = null
                                        mediaStorage?.deleteImage(
                                            block.fileName,
                                            isSecret = secretProfileId != null,
                                        )
                                        onDocumentChange(removeBlock(document, block.id))
                                    }
                                },
                            )
                        }

                        is PageBlock.DividerBlock -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(horizontalTextPadding)
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HairlineDivider(modifier = Modifier.weight(1f))
                                if (!readOnly) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "×",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.mutedInk,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable {
                                                onDocumentChange(removeBlock(document, block.id))
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        if (mediaError != null) {
            Text(
                text = mediaError!!,
                style = MaterialTheme.typography.bodySmall,
                color = palette.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        // Formatting Toolbar (or Read-Only Locked Footer)
        HairlineDivider()
        if (readOnly) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceCard)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = OliveIcons.Lock,
                    contentDescription = null,
                    tint = palette.mutedInk,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Page locked · Read-only",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedInk,
                )
            }
        } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.background)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Bold, Italic, Underline
            FormatStyleChip(
                label = "B",
                active = activeInlineStyle.bold,
                fontWeight = FontWeight.Bold,
                onClick = {
                    val block = activeTextBlock ?: return@FormatStyleChip
                    val fv = fieldValues[block.id] ?: TextFieldValue(block.text, TextRange(block.text.length))
                    val minSel = minOf(fv.selection.start, fv.selection.end)
                    val maxSel = maxOf(fv.selection.start, fv.selection.end)
                    if (minSel < maxSel) {
                        val updatedSpans = RichTextLogic.toggleAttributeOnRange(
                            spans = block.spans,
                            textLength = block.text.length,
                            selectionStart = minSel,
                            selectionEnd = maxSel,
                            attribute = FormatAttribute.BOLD,
                        )
                        onDocumentChange(replaceBlock(document, block.copy(spans = updatedSpans)))
                        activeInlineStyle = RichTextLogic.activeStyleAtSelection(
                            updatedSpans, minSel, maxSel, block.text.length, block.text,
                        )
                    } else {
                        activeInlineStyle = activeInlineStyle.toggled(FormatAttribute.BOLD)
                    }
                },
            )
            FormatStyleChip(
                label = "I",
                active = activeInlineStyle.italic,
                fontStyle = FontStyle.Italic,
                onClick = {
                    val block = activeTextBlock ?: return@FormatStyleChip
                    val fv = fieldValues[block.id] ?: TextFieldValue(block.text, TextRange(block.text.length))
                    val minSel = minOf(fv.selection.start, fv.selection.end)
                    val maxSel = maxOf(fv.selection.start, fv.selection.end)
                    if (minSel < maxSel) {
                        val updatedSpans = RichTextLogic.toggleAttributeOnRange(
                            spans = block.spans,
                            textLength = block.text.length,
                            selectionStart = minSel,
                            selectionEnd = maxSel,
                            attribute = FormatAttribute.ITALIC,
                        )
                        onDocumentChange(replaceBlock(document, block.copy(spans = updatedSpans)))
                        activeInlineStyle = RichTextLogic.activeStyleAtSelection(
                            updatedSpans, minSel, maxSel, block.text.length, block.text,
                        )
                    } else {
                        activeInlineStyle = activeInlineStyle.toggled(FormatAttribute.ITALIC)
                    }
                },
            )
            FormatStyleChip(
                label = "U",
                active = activeInlineStyle.underline,
                textDecoration = TextDecoration.Underline,
                onClick = {
                    val block = activeTextBlock ?: return@FormatStyleChip
                    val fv = fieldValues[block.id] ?: TextFieldValue(block.text, TextRange(block.text.length))
                    val minSel = minOf(fv.selection.start, fv.selection.end)
                    val maxSel = maxOf(fv.selection.start, fv.selection.end)
                    if (minSel < maxSel) {
                        val updatedSpans = RichTextLogic.toggleAttributeOnRange(
                            spans = block.spans,
                            textLength = block.text.length,
                            selectionStart = minSel,
                            selectionEnd = maxSel,
                            attribute = FormatAttribute.UNDERLINE,
                        )
                        onDocumentChange(replaceBlock(document, block.copy(spans = updatedSpans)))
                        activeInlineStyle = RichTextLogic.activeStyleAtSelection(
                            updatedSpans, minSel, maxSel, block.text.length, block.text,
                        )
                    } else {
                        activeInlineStyle = activeInlineStyle.toggled(FormatAttribute.UNDERLINE)
                    }
                },
            )

            ToolbarDivider()

            // Alignment icons (Left, Center, Right, Justify):
            // Selected text -> aligns only the selected part; nothing selected -> aligns the whole page.
            val activeFv = activeTextBlock?.let { fieldValues[it.id] }
            val currentAlign = if (activeTextBlock != null) {
                val selStart = activeFv?.selection?.start ?: 0
                val selEnd = activeFv?.selection?.end ?: 0
                RichTextLogic.activeAlignmentAtSelection(
                    baseAlignment = activeTextBlock.alignment,
                    alignments = activeTextBlock.alignments,
                    selectionStart = selStart,
                    selectionEnd = selEnd,
                    textLength = activeTextBlock.text.length,
                )
            } else {
                TextAlignMode.LEFT
            }
            fun applyAlign(mode: TextAlignMode) {
                val fv = activeTextBlock?.let { fieldValues[it.id] }
                val selStart = fv?.selection?.start ?: 0
                val selEnd = fv?.selection?.end ?: 0
                onDocumentChange(
                    RichTextLogic.applyAlignmentToDocument(
                        document = document,
                        activeBlockId = activeTextBlock?.id,
                        selectionStart = selStart,
                        selectionEnd = selEnd,
                        newAlignment = mode,
                    ),
                )
            }
            AlignIconChip(
                icon = OliveIcons.AlignLeft,
                description = "Align left",
                active = currentAlign == TextAlignMode.LEFT,
                onClick = { applyAlign(TextAlignMode.LEFT) },
            )
            AlignIconChip(
                icon = OliveIcons.AlignCenter,
                description = "Align center",
                active = currentAlign == TextAlignMode.CENTER,
                onClick = { applyAlign(TextAlignMode.CENTER) },
            )
            AlignIconChip(
                icon = OliveIcons.AlignRight,
                description = "Align right",
                active = currentAlign == TextAlignMode.RIGHT,
                onClick = { applyAlign(TextAlignMode.RIGHT) },
            )
            AlignIconChip(
                icon = OliveIcons.AlignJustify,
                description = "Justify",
                active = currentAlign == TextAlignMode.JUSTIFY,
                onClick = { applyAlign(TextAlignMode.JUSTIFY) },
            )

            ToolbarDivider()

            // Bullet & Checkbox
            ToolbarTextChip(
                label = "•",
                onClick = {
                    val block = activeTextBlock ?: return@ToolbarTextChip
                    val fv = fieldValues[block.id] ?: TextFieldValue(block.text, TextRange(block.text.length))
                    val (updatedBlock, updatedFv) = toggleLinePrefixOnBlock(block, fv, bullet = true)
                    fieldValues[block.id] = updatedFv
                    onDocumentChange(replaceBlock(document, updatedBlock))
                },
            )
            ToolbarTextChip(
                label = "[ ]",
                onClick = {
                    val block = activeTextBlock ?: return@ToolbarTextChip
                    val fv = fieldValues[block.id] ?: TextFieldValue(block.text, TextRange(block.text.length))
                    val (updatedBlock, updatedFv) = toggleLinePrefixOnBlock(block, fv, bullet = false)
                    fieldValues[block.id] = updatedFv
                    onDocumentChange(replaceBlock(document, updatedBlock))
                },
            )

            ToolbarDivider()

            // Insert & Page Setup
            ToolbarTextChip(
                label = "+ Insert",
                onClick = { showInsertDialog = true },
            )
            ToolbarTextChip(
                label = "Page",
                onClick = { showPageSetupDialog = true },
            )
        }
        }
    }

    if (showInsertDialog) {
        InsertMenuDialog(
            canInsertImage = mediaStorage != null,
            onInsertTable = {
                showInsertDialog = false
                showTableConfigDialog = true
            },
            onInsertImage = {
                showInsertDialog = false
                mediaError = null
                imagePickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onInsertChecklist = {
                showInsertDialog = false
                val targetBlock = activeTextBlock
                    ?: document.blocks.filterIsInstance<PageBlock.TextBlock>().lastOrNull()
                if (targetBlock != null) {
                    val fv = fieldValues[targetBlock.id]
                        ?: TextFieldValue(targetBlock.text, TextRange(targetBlock.text.length))
                    val (updatedBlock, updatedFv) = toggleLinePrefixOnBlock(targetBlock, fv, bullet = false)
                    fieldValues[targetBlock.id] = updatedFv
                    onDocumentChange(replaceBlock(document, updatedBlock))
                } else {
                    val checkBlock = PageBlock.TextBlock(text = "[ ] ")
                    onDocumentChange(
                        insertBlockAfterActive(document, focusedBlockId, checkBlock, appendTrailingText = false),
                    )
                    focusedBlockId = checkBlock.id
                }
            },
            onInsertTimestamp = {
                showInsertDialog = false
                val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                val targetBlock = activeTextBlock
                    ?: document.blocks.filterIsInstance<PageBlock.TextBlock>().lastOrNull()
                if (targetBlock != null) {
                    val fv = fieldValues[targetBlock.id]
                        ?: TextFieldValue(targetBlock.text, TextRange(targetBlock.text.length))
                    val start = fv.selection.min.coerceIn(0, targetBlock.text.length)
                    val end = fv.selection.max.coerceIn(0, targetBlock.text.length)
                    val nextText = buildString {
                        append(targetBlock.text.substring(0, start))
                        append(stamp)
                        append(targetBlock.text.substring(end))
                    }
                    val cursor = start + stamp.length
                    val updatedSpans = RichTextLogic.adjustSpansForTextEdit(
                        oldText = targetBlock.text,
                        newText = nextText,
                        oldSpans = targetBlock.spans,
                        activeStyle = InlineStyle(),
                    )
                    val updatedAlignments = RichTextLogic.adjustAlignmentsForTextEdit(
                        oldText = targetBlock.text,
                        newText = nextText,
                        baseAlignment = targetBlock.alignment,
                        oldAlignments = targetBlock.alignments,
                    )
                    fieldValues[targetBlock.id] = TextFieldValue(nextText, TextRange(cursor))
                    onDocumentChange(
                        replaceBlock(
                            document,
                            targetBlock.copy(
                                text = nextText,
                                spans = updatedSpans,
                                alignments = updatedAlignments,
                            ),
                        ),
                    )
                } else {
                    val stampBlock = PageBlock.TextBlock(text = stamp)
                    onDocumentChange(
                        insertBlockAfterActive(document, focusedBlockId, stampBlock, appendTrailingText = false),
                    )
                    focusedBlockId = stampBlock.id
                }
            },
            onInsertDivider = {
                showInsertDialog = false
                onDocumentChange(
                    insertBlockAfterActive(document, focusedBlockId, PageBlock.DividerBlock()),
                )
            },
            onInsertTextBlock = {
                showInsertDialog = false
                val newTextBlock = PageBlock.TextBlock()
                onDocumentChange(
                    insertBlockAfterActive(document, focusedBlockId, newTextBlock, appendTrailingText = false),
                )
                focusedBlockId = newTextBlock.id
            },
            onDismiss = { showInsertDialog = false },
        )
    }

    if (showTableConfigDialog) {
        TableSizeDialog(
            onConfirm = { rows, cols ->
                showTableConfigDialog = false
                val emptyGrid = List(rows) { List(cols) { "" } }
                onDocumentChange(
                    insertBlockAfterActive(
                        document,
                        focusedBlockId,
                        PageBlock.TableBlock(rows = emptyGrid),
                    ),
                )
            },
            onDismiss = { showTableConfigDialog = false },
        )
    }

    if (showPageSetupDialog) {
        PageSetupDialog(
            currentPaperStyle = document.paperStyle,
            currentFont = writingFont,
            onSelectPaperStyle = { style ->
                onDocumentChange(document.copy(paperStyle = style))
            },
            onSelectFont = { font ->
                onDocumentChange(document.copy(fontId = font.id))
            },
            onDismiss = { showPageSetupDialog = false },
        )
    }

    val previewTarget = previewImageTarget
    if (previewTarget != null) {
        val (previewBlock, fullBitmap) = previewTarget
        Dialog(onDismissRequest = { previewImageTarget = null }) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.background,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Image(
                        bitmap = fullBitmap.asImageBitmap(),
                        contentDescription = previewBlock.caption.ifBlank { "Inserted image preview" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    if (previewBlock.caption.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = previewBlock.caption,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedInk,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (!readOnly) {
                            TextButton(
                                onClick = {
                                    previewImageTarget = null
                                    if (activeImageEditId == previewBlock.id) activeImageEditId = null
                                    mediaStorage?.deleteImage(
                                        previewBlock.fileName,
                                        isSecret = secretProfileId != null,
                                    )
                                    onDocumentChange(removeBlock(document, previewBlock.id))
                                },
                            ) {
                                Text("Remove", color = palette.error)
                            }
                            TextButton(
                                onClick = {
                                    previewImageTarget = null
                                    activeImageEditId = previewBlock.id
                                },
                            ) {
                                Text("Resize & Edit", color = palette.primary)
                            }
                        }
                        TextButton(onClick = { previewImageTarget = null }) {
                            Text("Close", color = palette.mutedInk)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatStyleChip(
    label: String,
    active: Boolean,
    fontWeight: FontWeight = FontWeight.Medium,
    fontStyle: FontStyle = FontStyle.Normal,
    textDecoration: TextDecoration = TextDecoration.None,
    onClick: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val shape = RoundedCornerShape(6.dp)
    val bgColor by animateColorAsState(
        targetValue = if (active) palette.primary else palette.surfaceCard,
        animationSpec = tween(140),
        label = "chip_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) palette.primary else palette.border,
        animationSpec = tween(140),
        label = "chip_border",
    )
    Box(
        modifier = Modifier
            .size(width = 34.dp, height = 32.dp)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = fontWeight,
                fontStyle = fontStyle,
                textDecoration = textDecoration,
            ),
            color = if (active) palette.onPrimary else palette.ink,
        )
    }
}

@Composable
private fun AlignIconChip(
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val shape = RoundedCornerShape(6.dp)
    val bgColor by animateColorAsState(
        targetValue = if (active) palette.primary else palette.surfaceCard,
        animationSpec = tween(140),
        label = "align_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) palette.primary else palette.border,
        animationSpec = tween(140),
        label = "align_border",
    )
    Box(
        modifier = Modifier
            .size(width = 34.dp, height = 32.dp)
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) palette.onPrimary else palette.ink,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ToolbarTextChip(
    label: String,
    onClick: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(shape)
            .background(palette.surfaceCard)
            .border(1.dp, palette.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = palette.ink,
        )
    }
}

@Composable
private fun ToolbarDivider() {
    val palette = LocalOlivePalette.current
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(1.dp)
            .height(20.dp)
            .background(palette.border),
    )
}

@Composable
private fun DailyPageHeader(
    title: String,
    rating: Int?,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    readOnly: Boolean,
    onTitleChange: (String) -> Unit,
    onRatingSelect: (Int) -> Unit,
) {
    val palette = LocalOlivePalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Rate how was my day (1-5)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "How was your day",
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedInk,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (score in 1..5) {
                    val selected = rating == score
                    val bgColor by animateColorAsState(
                        targetValue = if (selected) palette.primary else palette.surfaceCard,
                        animationSpec = tween(150),
                        label = "rating_bg_$score",
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (selected) palette.primary else palette.border,
                        animationSpec = tween(150),
                        label = "rating_border_$score",
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1f,
                        animationSpec = tween(140, easing = FastOutSlowInEasing),
                        label = "rating_scale_$score",
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(CircleShape)
                            .background(bgColor)
                            .border(1.dp, borderColor, CircleShape)
                            .then(
                                if (!readOnly) Modifier.clickable { onRatingSelect(score) }
                                else Modifier,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = score.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (selected) palette.onPrimary else palette.ink,
                        )
                    }
                }
            }
        }

        // Daily page title
        BasicTextField(
            value = title,
            onValueChange = { if (!readOnly) onTitleChange(it) },
            readOnly = readOnly,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                color = palette.ink,
            ),
            cursorBrush = SolidColor(palette.primary),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (title.isEmpty()) {
                    Text(
                        text = "Title for today…",
                        style = TextStyle(
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 20.sp,
                            lineHeight = 26.sp,
                            color = palette.mutedInk.copy(alpha = 0.55f),
                        ),
                    )
                }
                inner()
            },
        )
    }
}

@Composable
private fun TableBlockEditor(
    block: PageBlock.TableBlock,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    readOnly: Boolean,
    modifier: Modifier = Modifier,
    onUpdate: (PageBlock.TableBlock) -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val colCount = block.rows.firstOrNull()?.size ?: 2
    var showSizeControls by remember { mutableStateOf(false) }

    val widthFrac = block.widthFraction.coerceIn(0.6f, 1.0f)
    val animatedWidthFrac by animateFloatAsState(
        targetValue = widthFrac,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "table_width_anim",
    )
    val rowHeight = block.rowHeightDp.coerceIn(32, 96).dp

    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth(animatedWidthFrac)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.background)
                .border(1.dp, palette.border, RoundedCornerShape(8.dp)),
        ) {
            if (!readOnly) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surfaceCard)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Table",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.mutedInk,
                    )
                    TableMiniAction("+Row") {
                        onUpdate(block.copy(rows = block.rows + listOf(List(colCount) { "" })))
                    }
                    if (block.rows.size > 1) {
                        TableMiniAction("-Row") {
                            onUpdate(block.copy(rows = block.rows.dropLast(1)))
                        }
                    }
                    if (colCount < 5) {
                        TableMiniAction("+Col") {
                            onUpdate(block.copy(rows = block.rows.map { it + "" }))
                        }
                    }
                    if (colCount > 1) {
                        TableMiniAction("-Col") {
                            onUpdate(block.copy(rows = block.rows.map { it.dropLast(1) }))
                        }
                    }
                    TableMiniAction(if (showSizeControls) "Done" else "Size") {
                        showSizeControls = !showSizeControls
                    }
                    TableMiniAction("Remove", isDestructive = true, onClick = onDelete)
                }

                if (showSizeControls) {
                    HairlineDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surfaceCard.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(
                                Triple("Compact", 0.70f, 34),
                                Triple("Balanced", 0.85f, 44),
                                Triple("Wide", 1.00f, 40),
                                Triple("Roomy", 1.00f, 60),
                            ).forEach { (label, presetW, presetH) ->
                                val selected = kotlin.math.abs(widthFrac - presetW) < 0.04f &&
                                    kotlin.math.abs(block.rowHeightDp - presetH) <= 4
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) palette.onPrimary else palette.ink,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) palette.primary else palette.background)
                                        .border(0.5.dp, palette.border, RoundedCornerShape(6.dp))
                                        .clickable {
                                            onUpdate(block.copy(widthFraction = presetW, rowHeightDp = presetH))
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Width ${(widthFrac * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedInk,
                                modifier = Modifier.width(68.dp),
                            )
                            Slider(
                                value = widthFrac,
                                onValueChange = { nextW ->
                                    onUpdate(block.copy(widthFraction = (nextW * 20).roundToInt() / 20f))
                                },
                                valueRange = 0.60f..1.00f,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.primary,
                                    activeTrackColor = palette.primary,
                                    inactiveTrackColor = palette.border,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Row ${block.rowHeightDp}dp",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedInk,
                                modifier = Modifier.width(68.dp),
                            )
                            Slider(
                                value = block.rowHeightDp.toFloat().coerceIn(32f, 96f),
                                onValueChange = { nextH ->
                                    onUpdate(block.copy(rowHeightDp = nextH.roundToInt().coerceIn(32, 96)))
                                },
                                valueRange = 32f..96f,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.primary,
                                    activeTrackColor = palette.primary,
                                    inactiveTrackColor = palette.border,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp),
                            )
                        }
                    }
                }
                HairlineDivider()
            }

            // Grid cells
            block.rows.forEachIndexed { rowIdx, row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEachIndexed { colIdx, cellValue ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = rowHeight)
                                .background(if (rowIdx == 0) palette.surfaceCard.copy(alpha = 0.45f) else Color.Transparent)
                                .border(0.5.dp, palette.border)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            BasicTextField(
                                value = cellValue,
                                readOnly = readOnly,
                                onValueChange = { nextCell ->
                                    if (readOnly) return@BasicTextField
                                    val nextRows = block.rows.mapIndexed { r, rList ->
                                        if (r != rowIdx) rList
                                        else rList.mapIndexed { c, value -> if (c == colIdx) nextCell else value }
                                    }
                                    onUpdate(block.copy(rows = nextRows))
                                },
                                textStyle = TextStyle(
                                    fontFamily = fontFamily,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = if (rowIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                    color = palette.ink,
                                ),
                                cursorBrush = SolidColor(palette.primary),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    if (cellValue.isEmpty() && rowIdx == 0) {
                                        Text(
                                            text = "Header",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.mutedInk.copy(alpha = 0.55f),
                                        )
                                    }
                                    inner()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableMiniAction(
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (isDestructive) palette.error else palette.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImageBlockCard(
    block: PageBlock.ImageBlock,
    mediaStorage: MediaStorage?,
    secretProfileId: Long?,
    readOnly: Boolean,
    isEditing: Boolean,
    modifier: Modifier = Modifier,
    onToggleEdit: () -> Unit,
    onUpdate: (PageBlock.ImageBlock) -> Unit,
    onPreview: (Bitmap) -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    val density = LocalDensity.current
    var containerWidthPx by remember { mutableFloatStateOf(900f) }

    val bitmap by produceState<Bitmap?>(initialValue = null, block.fileName, secretProfileId) {
        value = withContext(Dispatchers.IO) {
            mediaStorage?.loadBitmap(block.fileName, encryptedForSecretProfileId = secretProfileId)
        }
    }

    val targetWidthFrac = block.widthFraction.coerceIn(0.45f, 1.0f)
    val animatedWidthFrac by animateFloatAsState(
        targetValue = targetWidthFrac,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "img_width_anim",
    )
    val animatedHeight by animateDpAsState(
        targetValue = block.heightDp.coerceIn(100, 420).dp,
        animationSpec = tween(120, easing = FastOutSlowInEasing),
        label = "img_height_anim",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { if (it.width > 0) containerWidthPx = it.width.toFloat() },
    ) {
        PaperCard(
            modifier = Modifier.fillMaxWidth(animatedWidthFrac),
            cornerRadius = 8.dp,
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = block.caption.ifBlank { "Attached image" },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(animatedHeight)
                                .clip(RoundedCornerShape(6.dp))
                                .combinedClickable(
                                    onClick = { onPreview(bitmap!!) },
                                    onLongClick = { if (!readOnly) onToggleEdit() },
                                ),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .background(palette.background),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Image unavailable",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.mutedInk,
                            )
                        }
                    }

                    if (isEditing && !readOnly) {
                        // Corner handle is shown only when Resize & Edit mode is active
                        Surface(
                            shape = RoundedCornerShape(topStart = 8.dp, bottomEnd = 6.dp),
                            color = palette.background.copy(alpha = 0.92f),
                            border = BorderStroke(0.8.dp, palette.border),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .pointerInput(block.id, containerWidthPx) {
                                    var draftWidth = block.widthFraction
                                    var draftHeightDp = block.heightDp.toFloat()
                                    detectDragGestures(
                                        onDragStart = {
                                            draftWidth = block.widthFraction
                                            draftHeightDp = block.heightDp.toFloat()
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val dw = dragAmount.x / containerWidthPx.coerceAtLeast(320f)
                                            val dh = with(density) { dragAmount.y.toDp().value }
                                            draftWidth = (draftWidth + dw).coerceIn(0.45f, 1.0f)
                                            draftHeightDp = (draftHeightDp + dh).coerceIn(100f, 420f)
                                            onUpdate(
                                                block.copy(
                                                    widthFraction = draftWidth,
                                                    heightDp = draftHeightDp.roundToInt(),
                                                ),
                                            )
                                        },
                                    )
                                },
                        ) {
                            Text(
                                text = "↘",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                if (isEditing && !readOnly) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.background.copy(alpha = 0.7f))
                            .border(0.5.dp, palette.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(
                                Triple("Small", 0.50f, 140),
                                Triple("Medium", 0.75f, 220),
                                Triple("Large", 0.90f, 300),
                                Triple("Full", 1.00f, 340),
                            ).forEach { (label, presetW, presetH) ->
                                val selected = kotlin.math.abs(targetWidthFrac - presetW) < 0.05f &&
                                    kotlin.math.abs(block.heightDp - presetH) <= 20
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) palette.onPrimary else palette.ink,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) palette.primary else palette.surfaceCard)
                                        .border(0.5.dp, palette.border, RoundedCornerShape(6.dp))
                                        .clickable {
                                            onUpdate(block.copy(widthFraction = presetW, heightDp = presetH))
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Width ${(targetWidthFrac * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedInk,
                                modifier = Modifier.width(68.dp),
                            )
                            Slider(
                                value = targetWidthFrac,
                                onValueChange = { nextW ->
                                    onUpdate(block.copy(widthFraction = (nextW * 20).roundToInt() / 20f))
                                },
                                valueRange = 0.45f..1.00f,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.primary,
                                    activeTrackColor = palette.primary,
                                    inactiveTrackColor = palette.border,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Height ${block.heightDp}dp",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.mutedInk,
                                modifier = Modifier.width(68.dp),
                            )
                            Slider(
                                value = block.heightDp.toFloat().coerceIn(100f, 420f),
                                onValueChange = { nextH ->
                                    onUpdate(block.copy(heightDp = nextH.roundToInt().coerceIn(100, 420)))
                                },
                                valueRange = 100f..420f,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.primary,
                                    activeTrackColor = palette.primary,
                                    inactiveTrackColor = palette.border,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = block.caption,
                            readOnly = readOnly,
                            onValueChange = { if (!readOnly) onUpdate(block.copy(caption = it)) },
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.ink),
                            cursorBrush = SolidColor(palette.primary),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (block.caption.isEmpty()) {
                                    Text(
                                        text = "Add caption…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.mutedInk.copy(alpha = 0.65f),
                                    )
                                }
                                inner()
                            },
                        )
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onToggleEdit)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                        Text(
                            text = "Remove",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.error,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onDelete)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                } else if (block.caption.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = block.caption,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedInk,
                    )
                }
            }
        }
    }
}

@Composable
private fun InsertMenuDialog(
    canInsertImage: Boolean,
    onInsertTable: () -> Unit,
    onInsertImage: () -> Unit,
    onInsertChecklist: () -> Unit,
    onInsertTimestamp: () -> Unit,
    onInsertDivider: () -> Unit,
    onInsertTextBlock: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Insert into Page",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(12.dp))
                InsertOptionRow(
                    icon = OliveIcons.Table,
                    title = "Table",
                    subtitle = "Quick presets or custom grid",
                    onClick = onInsertTable,
                )
                if (canInsertImage) {
                    InsertOptionRow(
                        icon = OliveIcons.Image,
                        title = "Image",
                        subtitle = "Stored locally, drag corner or pick size",
                        onClick = onInsertImage,
                    )
                }
                InsertOptionRow(
                    icon = OliveIcons.Check,
                    title = "Checklist Item",
                    subtitle = "Add a toggleable [ ] task",
                    onClick = onInsertChecklist,
                )
                InsertOptionRow(
                    icon = OliveIcons.Edit,
                    title = "Time Stamp",
                    subtitle = "Insert current time (${LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))})",
                    onClick = onInsertTimestamp,
                )
                InsertOptionRow(
                    icon = OliveIcons.AlignJustify,
                    title = "Divider Line",
                    subtitle = "Horizontal rule separator",
                    onClick = onInsertDivider,
                )
                InsertOptionRow(
                    icon = OliveIcons.Plus,
                    title = "Text Block",
                    subtitle = "New aligned text section",
                    onClick = onInsertTextBlock,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = palette.mutedInk)
                    }
                }
            }
        }
    }
}

@Composable
private fun InsertOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = palette.ink)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = palette.mutedInk)
        }
    }
}

@Composable
private fun TableSizeDialog(
    onConfirm: (rows: Int, cols: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    var rows by remember { mutableIntStateOf(3) }
    var cols by remember { mutableIntStateOf(3) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "New Table",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Quick Insert",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.mutedInk,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(2 to 2, 3 to 2, 3 to 3, 4 to 3).forEach { (r, c) ->
                        Text(
                            text = "${r}×${c}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.surfaceCard)
                                .border(0.8.dp, palette.border, RoundedCornerShape(8.dp))
                                .clickable { onConfirm(r, c) }
                                .padding(vertical = 8.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                StepperRow(
                    label = "Rows",
                    value = rows,
                    onDecrement = { if (rows > 2) rows-- },
                    onIncrement = { if (rows < 6) rows++ },
                )
                Spacer(modifier = Modifier.height(10.dp))
                StepperRow(
                    label = "Columns",
                    value = cols,
                    onDecrement = { if (cols > 2) cols-- },
                    onIncrement = { if (cols < 5) cols++ },
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.mutedInk)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(rows, cols) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    ) {
                        Text("Insert")
                    }
                }
            }
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = palette.ink)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ToolbarTextChip(label = "−", onClick = onDecrement)
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = palette.ink,
            )
            ToolbarTextChip(label = "+", onClick = onIncrement)
        }
    }
}

@Composable
private fun PageSetupDialog(
    currentPaperStyle: PaperStyle,
    currentFont: OliveWritingFont,
    onSelectPaperStyle: (PaperStyle) -> Unit,
    onSelectFont: (OliveWritingFont) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalOlivePalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 520.dp),
            ) {
                Text(
                    text = "Page Style & Font",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Paper Ruling",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.mutedInk,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PaperStyle.entries.forEach { style ->
                        val selected = style == currentPaperStyle
                        Surface(
                            onClick = { onSelectPaperStyle(style) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) palette.primary else palette.surfaceCard,
                            border = BorderStroke(
                                1.dp,
                                if (selected) palette.primary else palette.border,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                PaperStyleMiniPreview(
                                    style = style,
                                    tint = if (selected) palette.onPrimary else palette.mutedInk,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) palette.onPrimary else palette.ink,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Font (10 styles)",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.mutedInk,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OliveWritingFont.entries.forEach { font ->
                        val selected = font == currentFont
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) palette.surfaceCard else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (selected) palette.primary else palette.border,
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable { onSelectFont(font) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = font.displayName,
                                    style = TextStyle(
                                        fontFamily = font.fontFamily(),
                                        fontSize = 16.sp,
                                        color = palette.ink,
                                    ),
                                )
                                Text(
                                    text = "The quiet notebook page — ${font.categoryLabel}",
                                    style = TextStyle(
                                        fontFamily = font.fontFamily(),
                                        fontSize = 12.sp,
                                        color = palette.mutedInk,
                                    ),
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = OliveIcons.Check,
                                    contentDescription = "Selected font",
                                    tint = palette.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Done", color = palette.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaperStyleMiniPreview(
    style: PaperStyle,
    tint: Color,
) {
    Canvas(modifier = Modifier.size(28.dp, 20.dp)) {
        val stroke = 1.dp.toPx()
        when (style) {
            PaperStyle.PLAIN -> Unit
            PaperStyle.LINED -> {
                for (i in 1..3) {
                    val y = size.height * (i / 4f)
                    drawLine(tint, Offset(2f, y), Offset(size.width - 2f, y), stroke)
                }
            }
            PaperStyle.DOTTED -> {
                for (r in 1..3) {
                    for (c in 1..4) {
                        drawCircle(
                            color = tint,
                            radius = 1.2.dp.toPx(),
                            center = Offset(size.width * (c / 5f), size.height * (r / 4f)),
                        )
                    }
                }
            }
            PaperStyle.RULED -> {
                drawLine(tint, Offset(size.width * 0.25f, 1f), Offset(size.width * 0.25f, size.height - 1f), stroke)
                for (i in 1..3) {
                    val y = size.height * (i / 4f)
                    drawLine(tint, Offset(2f, y), Offset(size.width - 2f, y), stroke)
                }
            }
        }
    }
}

private fun replaceBlock(document: PageDocument, updated: PageBlock): PageDocument {
    return document.copy(
        blocks = document.blocks.map { if (it.id == updated.id) updated else it },
    )
}

private fun removeBlock(document: PageDocument, blockId: String): PageDocument {
    val remaining = document.blocks.filterNot { it.id == blockId }
    return document.copy(
        blocks = remaining.ifEmpty { listOf(PageBlock.TextBlock()) },
    )
}

private fun insertBlockAfterActive(
    document: PageDocument,
    activeBlockId: String?,
    newBlock: PageBlock,
    appendTrailingText: Boolean = true,
): PageDocument {
    val mutable = document.blocks.toMutableList()
    val index = mutable.indexOfFirst { it.id == activeBlockId }.let {
        if (it == -1) mutable.lastIndex else it
    }
    val insertPos = (index + 1).coerceIn(0, mutable.size)
    mutable.add(insertPos, newBlock)
    if (appendTrailingText && mutable.getOrNull(insertPos + 1) !is PageBlock.TextBlock) {
        mutable.add(insertPos + 1, PageBlock.TextBlock())
    }
    return document.copy(blocks = mutable)
}
