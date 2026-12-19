package com.olive.diary.data.model

import com.olive.diary.data.preferences.ThemeMode
import com.olive.diary.ui.theme.OliveWritingFont
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextLogicTest {
    @Test
    fun toggleAttributeOnRange_appliesAndRemovesBold() {
        val spans = RichTextLogic.toggleAttributeOnRange(
            spans = emptyList(),
            textLength = 11,
            selectionStart = 0,
            selectionEnd = 5,
            attribute = FormatAttribute.BOLD,
        )
        assertEquals(listOf(FormatSpan(0, 5, bold = true)), spans)

        val toggledOff = RichTextLogic.toggleAttributeOnRange(
            spans = spans,
            textLength = 11,
            selectionStart = 0,
            selectionEnd = 5,
            attribute = FormatAttribute.BOLD,
        )
        assertTrue(toggledOff.isEmpty())
    }

    @Test
    fun adjustSpansForTextEdit_shiftsAndAppliesActiveStyle() {
        val initial = listOf(FormatSpan(6, 11, italic = true))
        val updated = RichTextLogic.adjustSpansForTextEdit(
            oldText = "Hello world",
            newText = "Hello dear world",
            oldSpans = initial,
            activeStyle = InlineStyle(bold = true),
        )
        assertEquals(
            listOf(
                FormatSpan(6, 11, bold = true),
                FormatSpan(11, 16, italic = true),
            ),
            updated,
        )
    }

    @Test
    fun pageDocument_roundTripsRichBlocksAndLegacyPlainText() {
        val doc = PageDocument(
            paperStyle = PaperStyle.DOTTED,
            fontId = OliveWritingFont.PALATINO.id,
            blocks = listOf(
                PageBlock.TextBlock(
                    id = "t1",
                    text = "Morning",
                    spans = listOf(FormatSpan(0, 7, bold = true, underline = true)),
                    alignment = TextAlignMode.CENTER,
                ),
                PageBlock.TableBlock(
                    id = "tbl1",
                    rows = listOf(listOf("Item", "Cost"), listOf("Ink", "12")),
                ),
                PageBlock.DividerBlock(id = "d1"),
            ),
        )
        val raw = PageDocument.serialize(doc)
        val restored = PageDocument.deserialize(raw)
        assertEquals(doc, restored)

        val legacy = PageDocument.deserialize("Plain legacy note")
        assertEquals(PaperStyle.PLAIN, legacy.paperStyle)
        assertEquals("Plain legacy note", (legacy.blocks.single() as PageBlock.TextBlock).text)
    }

    @Test
    fun emptyPageDocument_serializesToEmptyString() {
        val doc = PageDocument(
            paperStyle = PaperStyle.RULED,
            fontId = OliveWritingFont.TYPEWRITER.id,
            blocks = listOf(PageBlock.TextBlock(text = "   ")),
        )
        assertFalse(doc.hasMeaningfulContent())
        assertEquals("", PageDocument.serialize(doc))
    }

    @Test
    fun fontsAndThemes_matchRequestedCounts() {
        assertEquals(10, OliveWritingFont.entries.size)
        assertEquals(5, ThemeMode.entries.size)
    }

    @Test
    fun dailyHeaderAndLock_roundTripAndCountAsContent() {
        val doc = PageDocument(
            paperStyle = PaperStyle.RULED,
            dayTitle = "Quiet winter walk",
            dayRating = 5,
            isLocked = true,
            blocks = listOf(PageBlock.TextBlock(id = "b1", text = "")),
        )
        assertTrue(doc.hasMeaningfulContent())
        val serialized = PageDocument.serialize(doc)
        val restored = PageDocument.deserialize(serialized)
        assertEquals("Quiet winter walk", restored.dayTitle)
        assertEquals(5, restored.dayRating)
        assertTrue(restored.isLocked)
        assertEquals(PaperStyle.RULED, restored.paperStyle)
        assertEquals(3, restored.wordCount())
    }

    @Test
    fun tableAndImageResizeFields_roundTripCleanly() {
        val doc = PageDocument(
            blocks = listOf(
                PageBlock.TableBlock(
                    id = "t1",
                    rows = listOf(listOf("A", "B")),
                    widthFraction = 0.85f,
                    rowHeightDp = 56,
                ),
                PageBlock.ImageBlock(
                    id = "i1",
                    fileName = "photo.jpg",
                    caption = "Desk",
                    widthFraction = 0.75f,
                    heightDp = 300,
                ),
            ),
        )
        val restored = PageDocument.deserialize(PageDocument.serialize(doc))
        val table = restored.blocks[0] as PageBlock.TableBlock
        val image = restored.blocks[1] as PageBlock.ImageBlock
        assertEquals(0.85f, table.widthFraction, 0.001f)
        assertEquals(56, table.rowHeightDp)
        assertEquals(0.75f, image.widthFraction, 0.001f)
        assertEquals(300, image.heightDp)
    }

    @Test
    fun applyAlignmentToDocument_alignsOnlySelectedParagraphOrWholePageWhenNoSelection() {
        val doc = PageDocument(
            blocks = listOf(
                PageBlock.TextBlock(id = "b1", text = "First line\nSecond line\nThird line"),
                PageBlock.TextBlock(id = "b2", text = "Bottom block"),
            ),
        )

        // Select word inside "Second line" (indices 11..17) -> only second paragraph becomes CENTER
        val partialDoc = RichTextLogic.applyAlignmentToDocument(
            document = doc,
            activeBlockId = "b1",
            selectionStart = 11,
            selectionEnd = 17,
            newAlignment = TextAlignMode.CENTER,
        )
        val b1Partial = partialDoc.blocks[0] as PageBlock.TextBlock
        val b2Partial = partialDoc.blocks[1] as PageBlock.TextBlock
        assertEquals(TextAlignMode.LEFT, b1Partial.alignment)
        assertEquals(listOf(AlignmentSpan(11, 23, TextAlignMode.CENTER)), b1Partial.alignments)
        assertEquals(TextAlignMode.LEFT, b2Partial.alignment)
        assertEquals(
            TextAlignMode.CENTER,
            RichTextLogic.activeAlignmentAtSelection(
                b1Partial.alignment,
                b1Partial.alignments,
                14,
                14,
                b1Partial.text.length,
            ),
        )
        assertEquals(
            TextAlignMode.LEFT,
            RichTextLogic.activeAlignmentAtSelection(
                b1Partial.alignment,
                b1Partial.alignments,
                2,
                2,
                b1Partial.text.length,
            ),
        )

        // Nothing selected (collapsed cursor 5..5) -> whole page aligns RIGHT across all text blocks
        val wholePageDoc = RichTextLogic.applyAlignmentToDocument(
            document = partialDoc,
            activeBlockId = "b1",
            selectionStart = 5,
            selectionEnd = 5,
            newAlignment = TextAlignMode.RIGHT,
        )
        val b1Whole = wholePageDoc.blocks[0] as PageBlock.TextBlock
        val b2Whole = wholePageDoc.blocks[1] as PageBlock.TextBlock
        assertEquals(TextAlignMode.RIGHT, b1Whole.alignment)
        assertTrue(b1Whole.alignments.isEmpty())
        assertEquals(TextAlignMode.RIGHT, b2Whole.alignment)
    }

    @Test
    fun unstyledTypingInsideOrAfterBoldNewline_doesNotGetStuckBold() {
        // Bold span covers "Title\n" (0..6); user turns Bold off and types before '\n' or starts on line 2
        val oldText = "Title\n"
        val oldSpans = listOf(FormatSpan(0, 6, bold = true))

        val line2Style = RichTextLogic.activeStyleAtSelection(
            spans = oldSpans,
            selectionStart = 6,
            selectionEnd = 6,
            textLength = oldText.length,
            text = oldText,
        )
        assertFalse(line2Style.bold)

        // Typing "body" before trailing newline while Bold is OFF must split out "body" cleanly
        val updatedSpans = RichTextLogic.adjustSpansForTextEdit(
            oldText = oldText,
            newText = "Titlebody\n",
            oldSpans = oldSpans,
            activeStyle = InlineStyle(),
        )
        assertEquals(
            listOf(
                FormatSpan(0, 5, bold = true),
                FormatSpan(9, 10, bold = true),
            ),
            updatedSpans,
        )
    }
}
