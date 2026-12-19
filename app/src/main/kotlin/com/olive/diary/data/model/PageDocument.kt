package com.olive.diary.data.model

import androidx.compose.ui.text.style.TextAlign
import com.olive.diary.ui.theme.OliveWritingFont
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

enum class PaperStyle(val label: String) {
    PLAIN("Blank"),
    LINED("Lined"),
    DOTTED("Dotted"),
    RULED("Ruled"),
}

enum class TextAlignMode(val label: String, val shortLabel: String) {
    LEFT("Left", "L"),
    CENTER("Center", "C"),
    RIGHT("Right", "R"),
    JUSTIFY("Justify", "J"),
    ;

    fun toComposeTextAlign(): TextAlign = when (this) {
        LEFT -> TextAlign.Start
        CENTER -> TextAlign.Center
        RIGHT -> TextAlign.End
        JUSTIFY -> TextAlign.Justify
    }
}

@Serializable
data class FormatSpan(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
) {
    val hasAnyStyle: Boolean get() = bold || italic || underline
}

@Serializable
data class AlignmentSpan(
    val start: Int,
    val end: Int,
    val alignment: TextAlignMode,
)

@Serializable
sealed interface PageBlock {
    val id: String

    @Serializable
    @SerialName("text")
    data class TextBlock(
        override val id: String = PageDocument.newBlockId(),
        val text: String = "",
        val spans: List<FormatSpan> = emptyList(),
        val alignment: TextAlignMode = TextAlignMode.LEFT,
        val alignments: List<AlignmentSpan> = emptyList(),
    ) : PageBlock

    @Serializable
    @SerialName("table")
    data class TableBlock(
        override val id: String = PageDocument.newBlockId(),
        val rows: List<List<String>>,
        val widthFraction: Float = 1f,
        val rowHeightDp: Int = 40,
    ) : PageBlock

    @Serializable
    @SerialName("image")
    data class ImageBlock(
        override val id: String = PageDocument.newBlockId(),
        val fileName: String,
        val caption: String = "",
        val widthFraction: Float = 1f,
        val heightDp: Int = 210,
    ) : PageBlock

    @Serializable
    @SerialName("divider")
    data class DividerBlock(
        override val id: String = PageDocument.newBlockId(),
    ) : PageBlock
}

/** Rich page document stored inside Daily, Custom, and Secret entries. */
@Serializable
data class PageDocument(
    val oliveDoc: Int = 1,
    val paperStyle: PaperStyle = PaperStyle.PLAIN,
    val fontId: String = OliveWritingFont.JOURNAL_SERIF.id,
    val dayTitle: String = "",
    val dayRating: Int? = null,
    val isLocked: Boolean = false,
    val blocks: List<PageBlock> = listOf(PageBlock.TextBlock()),
) {
    fun hasMeaningfulContent(): Boolean {
        if (dayTitle.isNotBlank() || dayRating != null || isLocked) return true
        return blocks.any { block ->
            when (block) {
                is PageBlock.TextBlock -> block.text.isNotBlank()
                is PageBlock.TableBlock -> true
                is PageBlock.ImageBlock -> true
                is PageBlock.DividerBlock -> true
            }
        }
    }

    fun wordCount(): Int {
        var total = if (dayTitle.isNotBlank()) dayTitle.trim().split(Regex("\\s+")).size else 0
        blocks.forEach { block ->
            when (block) {
                is PageBlock.TextBlock -> {
                    if (block.text.isNotBlank()) {
                        total += block.text.trim().split(Regex("\\s+")).size
                    }
                }
                is PageBlock.TableBlock -> {
                    block.rows.flatten().forEach { cell ->
                        if (cell.isNotBlank()) {
                            total += cell.trim().split(Regex("\\s+")).size
                        }
                    }
                }
                is PageBlock.ImageBlock -> {
                    if (block.caption.isNotBlank()) {
                        total += block.caption.trim().split(Regex("\\s+")).size
                    }
                }
                is PageBlock.DividerBlock -> Unit
            }
        }
        return total
    }

    fun imageFileNames(): List<String> =
        blocks.filterIsInstance<PageBlock.ImageBlock>().map { it.fileName }

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun newBlockId(): String = UUID.randomUUID().toString()

        fun serialize(document: PageDocument): String {
            if (!document.hasMeaningfulContent()) return ""
            return json.encodeToString(serializer(), document)
        }

        fun deserialize(raw: String): PageDocument {
            if (raw.isEmpty()) return PageDocument()
            val trimmed = raw.trimStart()
            if (trimmed.startsWith("{") && trimmed.contains("\"oliveDoc\"")) {
                val parsed = runCatching { json.decodeFromString(serializer(), raw) }.getOrNull()
                if (parsed != null) {
                    return if (parsed.blocks.isEmpty()) {
                        parsed.copy(blocks = listOf(PageBlock.TextBlock()))
                    } else {
                        parsed
                    }
                }
            }
            // Legacy plain-text fallback
            return PageDocument(
                blocks = listOf(PageBlock.TextBlock(text = raw)),
            )
        }
    }
}
