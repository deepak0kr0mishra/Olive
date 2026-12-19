package com.olive.diary.data.model

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration

enum class FormatAttribute {
    BOLD,
    ITALIC,
    UNDERLINE,
}

data class InlineStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
) {
    fun hasAny(): Boolean = bold || italic || underline

    fun toggled(attribute: FormatAttribute): InlineStyle = when (attribute) {
        FormatAttribute.BOLD -> copy(bold = !bold)
        FormatAttribute.ITALIC -> copy(italic = !italic)
        FormatAttribute.UNDERLINE -> copy(underline = !underline)
    }

    fun has(attribute: FormatAttribute): Boolean = when (attribute) {
        FormatAttribute.BOLD -> bold
        FormatAttribute.ITALIC -> italic
        FormatAttribute.UNDERLINE -> underline
    }
}

/** Pure functions for rich-text span tracking, normalization, and live VisualTransformation. */
object RichTextLogic {

    fun toAnnotatedString(
        text: String,
        spans: List<FormatSpan>,
        alignments: List<AlignmentSpan> = emptyList(),
    ): AnnotatedString {
        return buildAnnotatedString {
            append(text)
            spans.forEach { span ->
                val start = span.start.coerceIn(0, text.length)
                val end = span.end.coerceIn(0, text.length)
                if (start < end && span.hasAnyStyle) {
                    addStyle(
                        style = SpanStyle(
                            fontWeight = if (span.bold) FontWeight.Bold else null,
                            fontStyle = if (span.italic) FontStyle.Italic else null,
                            textDecoration = if (span.underline) TextDecoration.Underline else null,
                        ),
                        start = start,
                        end = end,
                    )
                }
            }
            normalizeAlignments(alignments, text.length).forEach { alignSpan ->
                if (alignSpan.start < alignSpan.end) {
                    addStyle(
                        style = ParagraphStyle(textAlign = alignSpan.alignment.toComposeTextAlign()),
                        start = alignSpan.start,
                        end = alignSpan.end,
                    )
                }
            }
        }
    }

    fun visualTransformation(
        spans: List<FormatSpan>,
        alignments: List<AlignmentSpan> = emptyList(),
    ): VisualTransformation {
        return VisualTransformation { annotated ->
            TransformedText(
                text = toAnnotatedString(annotated.text, spans, alignments),
                offsetMapping = OffsetMapping.Identity,
            )
        }
    }

    fun activeStyleAtSelection(
        spans: List<FormatSpan>,
        selectionStart: Int,
        selectionEnd: Int,
        textLength: Int,
        text: String = "",
    ): InlineStyle {
        val minSel = minOf(selectionStart, selectionEnd).coerceIn(0, textLength)
        val maxSel = maxOf(selectionStart, selectionEnd).coerceIn(0, textLength)
        if (minSel == maxSel) {
            if (textLength == 0) return InlineStyle()
            val probe = if (minSel > 0) minSel - 1 else 0
            // Do not carry bold/italic/underline across a line break onto a new line.
            if (minSel > 0 && probe < text.length && text[probe] == '\n') {
                return InlineStyle()
            }
            val match = spans.firstOrNull { probe >= it.start && probe < it.end }
            return if (match != null) {
                InlineStyle(bold = match.bold, italic = match.italic, underline = match.underline)
            } else {
                InlineStyle()
            }
        }

        return InlineStyle(
            bold = isRangeFullyStyled(spans, minSel, maxSel, FormatAttribute.BOLD),
            italic = isRangeFullyStyled(spans, minSel, maxSel, FormatAttribute.ITALIC),
            underline = isRangeFullyStyled(spans, minSel, maxSel, FormatAttribute.UNDERLINE),
        )
    }

    fun toggleAttributeOnRange(
        spans: List<FormatSpan>,
        textLength: Int,
        selectionStart: Int,
        selectionEnd: Int,
        attribute: FormatAttribute,
    ): List<FormatSpan> {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, textLength)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, textLength)
        if (start >= end) return normalizeSpans(spans, textLength)

        val turnOn = !isRangeFullyStyled(spans, start, end, attribute)
        val points = sortedSetOf(0, textLength, start, end)
        spans.forEach {
            points.add(it.start.coerceIn(0, textLength))
            points.add(it.end.coerceIn(0, textLength))
        }

        val boundaries = points.toList()
        val result = mutableListOf<FormatSpan>()
        for (i in 0 until boundaries.size - 1) {
            val segStart = boundaries[i]
            val segEnd = boundaries[i + 1]
            if (segStart >= segEnd) continue

            val existing = spans.firstOrNull { it.start <= segStart && it.end >= segEnd }
            var bold = existing?.bold ?: false
            var italic = existing?.italic ?: false
            var underline = existing?.underline ?: false

            if (segStart >= start && segEnd <= end) {
                when (attribute) {
                    FormatAttribute.BOLD -> bold = turnOn
                    FormatAttribute.ITALIC -> italic = turnOn
                    FormatAttribute.UNDERLINE -> underline = turnOn
                }
            }

            val seg = FormatSpan(segStart, segEnd, bold, italic, underline)
            if (seg.hasAnyStyle) {
                result.add(seg)
            }
        }
        return normalizeSpans(result, textLength)
    }

    /**
     * Adjusts existing spans when [oldText] is edited into [newText], applying [activeStyle]
     * to newly inserted characters.
     */
    fun adjustSpansForTextEdit(
        oldText: String,
        newText: String,
        oldSpans: List<FormatSpan>,
        activeStyle: InlineStyle,
    ): List<FormatSpan> {
        if (oldText == newText) return normalizeSpans(oldSpans, newText.length)

        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }

        var oldSuffix = oldText.length
        var newSuffix = newText.length
        while (oldSuffix > prefix && newSuffix > prefix && oldText[oldSuffix - 1] == newText[newSuffix - 1]) {
            oldSuffix--
            newSuffix--
        }

        val removedCount = oldSuffix - prefix
        val insertedCount = newSuffix - prefix
        val delta = insertedCount - removedCount

        val adjusted = mutableListOf<FormatSpan>()
        for (span in oldSpans) {
            if (!span.hasAnyStyle) continue
            val s = span.start.coerceIn(0, oldText.length)
            val e = span.end.coerceIn(0, oldText.length)
            if (s >= e) continue

            when {
                // Entirely before edited region
                e <= prefix -> adjusted.add(span.copy(start = s, end = e))
                // Entirely after edited region
                s >= oldSuffix -> adjusted.add(span.copy(start = s + delta, end = e + delta))
                // Overlaps edited region
                else -> {
                    val newStart = if (s <= prefix) s else prefix + insertedCount
                    val newEnd = if (e >= oldSuffix) e + delta else prefix
                    if (newStart < newEnd) {
                        adjusted.add(span.copy(start = newStart, end = newEnd))
                    }
                }
            }
        }

        if (insertedCount > 0) {
            val insertedEnd = prefix + insertedCount
            // Always carve the newly inserted slice out of existing spans so unstyled typing
            // inside or at the edge of a bold/italic span never stays stuck styled.
            val withoutInserted = mutableListOf<FormatSpan>()
            for (span in adjusted) {
                if (span.end <= prefix || span.start >= insertedEnd) {
                    withoutInserted.add(span)
                } else {
                    if (span.start < prefix) {
                        withoutInserted.add(span.copy(end = prefix))
                    }
                    if (span.end > insertedEnd) {
                        withoutInserted.add(span.copy(start = insertedEnd))
                    }
                }
            }
            if (activeStyle.hasAny()) {
                withoutInserted.add(
                    FormatSpan(
                        start = prefix,
                        end = insertedEnd,
                        bold = activeStyle.bold,
                        italic = activeStyle.italic,
                        underline = activeStyle.underline,
                    ),
                )
            }
            return normalizeSpans(withoutInserted, newText.length)
        }

        return normalizeSpans(adjusted, newText.length)
    }

    fun normalizeSpans(spans: List<FormatSpan>, textLength: Int): List<FormatSpan> {
        if (textLength <= 0) return emptyList()
        val cleaned = spans
            .mapNotNull { span ->
                val s = span.start.coerceIn(0, textLength)
                val e = span.end.coerceIn(0, textLength)
                if (s < e && span.hasAnyStyle) span.copy(start = s, end = e) else null
            }
            .sortedWith(compareBy<FormatSpan> { it.start }.thenBy { it.end })

        if (cleaned.isEmpty()) return emptyList()

        val merged = mutableListOf<FormatSpan>()
        for (item in cleaned) {
            val last = merged.lastOrNull()
            if (last != null &&
                last.end >= item.start &&
                last.bold == item.bold &&
                last.italic == item.italic &&
                last.underline == item.underline
            ) {
                merged[merged.lastIndex] = last.copy(end = maxOf(last.end, item.end))
            } else if (last != null && last.end > item.start) {
                // Non-identical overlap: trim previous end to avoid overlap
                if (last.start < item.start) {
                    merged[merged.lastIndex] = last.copy(end = item.start)
                    merged.add(item)
                }
            } else {
                merged.add(item)
            }
        }
        return merged
    }

    private fun isRangeFullyStyled(
        spans: List<FormatSpan>,
        start: Int,
        end: Int,
        attribute: FormatAttribute,
    ): Boolean {
        if (start >= end) return false
        val matching = spans
            .filter { it.hasStyle(attribute) && it.end > start && it.start < end }
            .sortedBy { it.start }
        var coveredUntil = start
        for (span in matching) {
            if (span.start > coveredUntil) return false
            coveredUntil = maxOf(coveredUntil, span.end)
            if (coveredUntil >= end) return true
        }
        return coveredUntil >= end
    }

    private fun FormatSpan.hasStyle(attribute: FormatAttribute): Boolean = when (attribute) {
        FormatAttribute.BOLD -> bold
        FormatAttribute.ITALIC -> italic
        FormatAttribute.UNDERLINE -> underline
    }

    /**
     * Applies [newAlignment] to the selected paragraph(s) inside [activeBlockId] when
     * `selectionStart != selectionEnd`, or across every [PageBlock.TextBlock] in [document]
     * when nothing is selected.
     */
    fun applyAlignmentToDocument(
        document: PageDocument,
        activeBlockId: String?,
        selectionStart: Int,
        selectionEnd: Int,
        newAlignment: TextAlignMode,
    ): PageDocument {
        val minSel = minOf(selectionStart, selectionEnd)
        val maxSel = maxOf(selectionStart, selectionEnd)
        val activeBlock = document.blocks.firstOrNull { it.id == activeBlockId } as? PageBlock.TextBlock
        if (activeBlock == null || minSel >= maxSel) {
            return document.copy(
                blocks = document.blocks.map { block ->
                    if (block is PageBlock.TextBlock) {
                        block.copy(alignment = newAlignment, alignments = emptyList())
                    } else {
                        block
                    }
                },
            )
        }

        val (updatedBase, updatedSpans) = applyAlignmentToSelection(
            text = activeBlock.text,
            baseAlignment = activeBlock.alignment,
            alignments = activeBlock.alignments,
            selectionStart = minSel,
            selectionEnd = maxSel,
            newAlignment = newAlignment,
        )
        return document.copy(
            blocks = document.blocks.map { block ->
                if (block.id == activeBlock.id && block is PageBlock.TextBlock) {
                    block.copy(alignment = updatedBase, alignments = updatedSpans)
                } else {
                    block
                }
            },
        )
    }

    fun applyAlignmentToSelection(
        text: String,
        baseAlignment: TextAlignMode,
        alignments: List<AlignmentSpan>,
        selectionStart: Int,
        selectionEnd: Int,
        newAlignment: TextAlignMode,
    ): Pair<TextAlignMode, List<AlignmentSpan>> {
        if (text.isEmpty()) return newAlignment to emptyList()
        val minSel = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val maxSel = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        if (minSel >= maxSel) return newAlignment to emptyList()

        val paraStart = paragraphStartFor(text, minSel)
        val paraEnd = paragraphEndFor(text, (maxSel - 1).coerceAtLeast(paraStart))
        if (paraStart == 0 && paraEnd == text.length) {
            return newAlignment to emptyList()
        }

        val normalizedExisting = normalizeAlignments(alignments, text.length)
        val points = sortedSetOf(0, text.length, paraStart, paraEnd)
        normalizedExisting.forEach {
            points.add(it.start)
            points.add(it.end)
        }
        val boundaries = points.toList()
        val rebuilt = mutableListOf<AlignmentSpan>()
        for (i in 0 until boundaries.size - 1) {
            val s = boundaries[i]
            val e = boundaries[i + 1]
            if (s >= e) continue
            val align = if (s >= paraStart && e <= paraEnd) {
                newAlignment
            } else {
                normalizedExisting.firstOrNull { it.start <= s && it.end >= e }?.alignment ?: baseAlignment
            }
            rebuilt.add(AlignmentSpan(s, e, align))
        }

        val merged = normalizeAlignments(rebuilt, text.length)
        val distinct = merged.map { it.alignment }.distinct()
        if (distinct.size <= 1) {
            return (distinct.firstOrNull() ?: newAlignment) to emptyList()
        }
        // Keep only spans whose alignment differs from baseAlignment so base TextStyle covers the rest.
        return baseAlignment to merged.filter { it.alignment != baseAlignment }
    }

    fun activeAlignmentAtSelection(
        baseAlignment: TextAlignMode,
        alignments: List<AlignmentSpan>,
        selectionStart: Int,
        selectionEnd: Int,
        textLength: Int,
    ): TextAlignMode {
        if (alignments.isEmpty() || textLength <= 0) return baseAlignment
        val minSel = minOf(selectionStart, selectionEnd).coerceIn(0, textLength)
        val probe = if (minSel >= textLength) (textLength - 1).coerceAtLeast(0) else minSel
        return alignments.firstOrNull { probe >= it.start && probe < it.end }?.alignment ?: baseAlignment
    }

    fun adjustAlignmentsForTextEdit(
        oldText: String,
        newText: String,
        baseAlignment: TextAlignMode,
        oldAlignments: List<AlignmentSpan>,
    ): List<AlignmentSpan> {
        if (oldAlignments.isEmpty() || newText.isEmpty()) return emptyList()
        if (oldText == newText) return normalizeAlignments(oldAlignments, newText.length)

        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }

        var oldSuffix = oldText.length
        var newSuffix = newText.length
        while (oldSuffix > prefix && newSuffix > prefix && oldText[oldSuffix - 1] == newText[newSuffix - 1]) {
            oldSuffix--
            newSuffix--
        }

        val delta = (newSuffix - prefix) - (oldSuffix - prefix)
        val adjusted = mutableListOf<AlignmentSpan>()
        for (span in oldAlignments) {
            if (span.alignment == baseAlignment) continue
            val s = span.start.coerceIn(0, oldText.length)
            val e = span.end.coerceIn(0, oldText.length)
            if (s >= e) continue
            val rawStart: Int
            val rawEnd: Int
            when {
                e <= prefix -> {
                    rawStart = s
                    rawEnd = e
                }
                s >= oldSuffix -> {
                    rawStart = s + delta
                    rawEnd = e + delta
                }
                else -> {
                    rawStart = if (s <= prefix) s else prefix + (newSuffix - prefix)
                    rawEnd = if (e >= oldSuffix) e + delta else prefix
                }
            }
            val clampedStart = rawStart.coerceIn(0, newText.length)
            val clampedEnd = rawEnd.coerceIn(0, newText.length)
            if (clampedStart < clampedEnd) {
                val snappedStart = paragraphStartFor(newText, clampedStart)
                val snappedEnd = paragraphEndFor(newText, (clampedEnd - 1).coerceAtLeast(snappedStart))
                if (snappedStart < snappedEnd) {
                    adjusted.add(AlignmentSpan(snappedStart, snappedEnd, span.alignment))
                }
            }
        }
        return normalizeAlignments(adjusted, newText.length).filter { it.alignment != baseAlignment }
    }

    fun normalizeAlignments(alignments: List<AlignmentSpan>, textLength: Int): List<AlignmentSpan> {
        if (textLength <= 0 || alignments.isEmpty()) return emptyList()
        val cleaned = alignments
            .mapNotNull { span ->
                val s = span.start.coerceIn(0, textLength)
                val e = span.end.coerceIn(0, textLength)
                if (s < e) span.copy(start = s, end = e) else null
            }
            .sortedWith(compareBy<AlignmentSpan> { it.start }.thenBy { it.end })
        if (cleaned.isEmpty()) return emptyList()

        val merged = mutableListOf<AlignmentSpan>()
        for (item in cleaned) {
            val last = merged.lastOrNull()
            if (last != null && last.end >= item.start && last.alignment == item.alignment) {
                merged[merged.lastIndex] = last.copy(end = maxOf(last.end, item.end))
            } else if (last != null && last.end > item.start) {
                if (item.end > last.end) {
                    val trimmed = item.copy(start = last.end)
                    if (trimmed.start < trimmed.end) {
                        merged.add(trimmed)
                    }
                }
            } else {
                merged.add(item)
            }
        }
        return merged
    }

    private fun paragraphStartFor(text: String, index: Int): Int {
        if (index <= 0) return 0
        val prevNl = text.lastIndexOf('\n', startIndex = (index - 1).coerceAtLeast(0))
        return if (prevNl == -1) 0 else prevNl + 1
    }

    private fun paragraphEndFor(text: String, index: Int): Int {
        if (index >= text.length) return text.length
        val nextNl = text.indexOf('\n', startIndex = index.coerceAtLeast(0))
        return if (nextNl == -1) text.length else nextNl + 1
    }
}

/** Toggles bullet or checkbox prefix on the active line and adjusts spans accurately. */
internal fun toggleLinePrefixOnBlock(
    block: PageBlock.TextBlock,
    value: TextFieldValue,
    bullet: Boolean,
): Pair<PageBlock.TextBlock, TextFieldValue> {
    val text = value.text
    val cursor = value.selection.start.coerceIn(0, text.length)
    val lineStart = text.lastIndexOf('\n', startIndex = (cursor - 1).coerceAtLeast(0)).let {
        if (it == -1) 0 else it + 1
    }
    val lineEnd = text.indexOf('\n', startIndex = cursor).let {
        if (it == -1) text.length else it
    }
    val line = text.substring(lineStart, lineEnd)

    val (newLine, deltaCursor) = if (bullet) {
        when {
            line.startsWith("• ") -> line.removePrefix("• ") to -2
            line.startsWith("[ ] ") -> "• " + line.removePrefix("[ ] ") to -2
            line.startsWith("[x] ") -> "• " + line.removePrefix("[x] ") to -2
            else -> "• $line" to 2
        }
    } else {
        when {
            line.startsWith("[ ] ") -> "[x] " + line.removePrefix("[ ] ") to 0
            line.startsWith("[x] ") -> line.removePrefix("[x] ") to -4
            line.startsWith("• ") -> "[ ] " + line.removePrefix("• ") to 2
            else -> "[ ] $line" to 4
        }
    }

    val updatedText = buildString(text.length + deltaCursor) {
        append(text, 0, lineStart)
        append(newLine)
        append(text, lineEnd, text.length)
    }
    val newSpans = RichTextLogic.adjustSpansForTextEdit(
        oldText = text,
        newText = updatedText,
        oldSpans = block.spans,
        activeStyle = InlineStyle(),
    )
    val newCursor = (cursor + deltaCursor).coerceIn(lineStart, lineStart + newLine.length)
    val newValue = value.copy(
        text = updatedText,
        selection = androidx.compose.ui.text.TextRange(newCursor),
    )
    return block.copy(text = updatedText, spans = newSpans) to newValue
}
