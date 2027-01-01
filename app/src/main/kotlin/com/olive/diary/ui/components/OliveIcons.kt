package com.olive.diary.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Minimal crisp 1.75dp stroke vector icons to avoid bloated icon dependencies. */
object OliveIcons {
    val Menu: ImageVector by lazy {
        strokeIcon("OliveMenu") {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(4f, 17f); lineTo(20f, 17f)
        }
    }

    val Back: ImageVector by lazy {
        strokeIcon("OliveBack") {
            moveTo(19f, 12f); lineTo(5f, 12f)
            moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
        }
    }

    val ChevronLeft: ImageVector by lazy {
        strokeIcon("OliveChevronLeft") {
            moveTo(15f, 6f); lineTo(9f, 12f); lineTo(15f, 18f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("OliveChevronRight") {
            moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("OlivePlus") {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }

    val Edit: ImageVector by lazy {
        strokeIcon("OliveEdit") {
            moveTo(16.5f, 3.5f); lineTo(20.5f, 7.5f); lineTo(8f, 20f); lineTo(4f, 20f); lineTo(4f, 16f); close()
            moveTo(14f, 6f); lineTo(18f, 10f)
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("OliveTrash") {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(9f, 7f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 7f)
            moveTo(6f, 7f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 7f)
            moveTo(10f, 11f); lineTo(10f, 16f)
            moveTo(14f, 11f); lineTo(14f, 16f)
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("OliveLock") {
            moveTo(6f, 11f); lineTo(18f, 11f); lineTo(18f, 20f); lineTo(6f, 20f); close()
            moveTo(8.5f, 11f); lineTo(8.5f, 7.5f)
            curveTo(8.5f, 5.5f, 10f, 4f, 12f, 4f)
            curveTo(14f, 4f, 15.5f, 5.5f, 15.5f, 7.5f)
            lineTo(15.5f, 11f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("OliveCheck") {
            moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 6.5f)
        }
    }

    val Pin: ImageVector by lazy {
        strokeIcon("OlivePin") {
            moveTo(9f, 4f); lineTo(15f, 4f)
            moveTo(10f, 4f); lineTo(9f, 11f); lineTo(6f, 14f); lineTo(18f, 14f); lineTo(15f, 11f); lineTo(14f, 4f)
            moveTo(12f, 14f); lineTo(12f, 20f)
        }
    }

    val Backspace: ImageVector by lazy {
        strokeIcon("OliveBackspace") {
            moveTo(9f, 6f); lineTo(20f, 6f); lineTo(20f, 18f); lineTo(9f, 18f); lineTo(3f, 12f); close()
            moveTo(12f, 9.5f); lineTo(17f, 14.5f)
            moveTo(17f, 9.5f); lineTo(12f, 14.5f)
        }
    }

    val AlignLeft: ImageVector by lazy {
        strokeIcon("OliveAlignLeft") {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(4f, 10f); lineTo(14f, 10f)
            moveTo(4f, 14f); lineTo(18f, 14f)
            moveTo(4f, 18f); lineTo(12f, 18f)
        }
    }

    val AlignCenter: ImageVector by lazy {
        strokeIcon("OliveAlignCenter") {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(7f, 10f); lineTo(17f, 10f)
            moveTo(5f, 14f); lineTo(19f, 14f)
            moveTo(8f, 18f); lineTo(16f, 18f)
        }
    }

    val AlignRight: ImageVector by lazy {
        strokeIcon("OliveAlignRight") {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(10f, 10f); lineTo(20f, 10f)
            moveTo(6f, 14f); lineTo(20f, 14f)
            moveTo(12f, 18f); lineTo(20f, 18f)
        }
    }

    val AlignJustify: ImageVector by lazy {
        strokeIcon("OliveAlignJustify") {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(4f, 10f); lineTo(20f, 10f)
            moveTo(4f, 14f); lineTo(20f, 14f)
            moveTo(4f, 18f); lineTo(20f, 18f)
        }
    }

    val Table: ImageVector by lazy {
        strokeIcon("OliveTable") {
            moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
            moveTo(4f, 10f); lineTo(20f, 10f)
            moveTo(4f, 14.5f); lineTo(20f, 14.5f)
            moveTo(10f, 5f); lineTo(10f, 19f)
            moveTo(15f, 5f); lineTo(15f, 19f)
        }
    }

    val Image: ImageVector by lazy {
        strokeIcon("OliveImage") {
            moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
            moveTo(4f, 16f); lineTo(9.5f, 11f); lineTo(13.5f, 14.5f); lineTo(16f, 12.5f); lineTo(20f, 16f)
            moveTo(8.5f, 9f); lineTo(8.6f, 9f)
        }
    }

    val StarOutline: ImageVector by lazy {
        strokeIcon("OliveStarOutline") {
            moveTo(12f, 3.2f)
            lineTo(14.7f, 8.7f)
            lineTo(20.8f, 9.6f)
            lineTo(16.4f, 13.9f)
            lineTo(17.4f, 20.0f)
            lineTo(12f, 17.1f)
            lineTo(6.6f, 20.0f)
            lineTo(7.6f, 13.9f)
            lineTo(3.2f, 9.6f)
            lineTo(9.3f, 8.7f)
            close()
        }
    }

    val Home: ImageVector by lazy {
        strokeIcon("OliveHome") {
            moveTo(4f, 10.5f); lineTo(12f, 4f); lineTo(20f, 10.5f)
            moveTo(6f, 9f); lineTo(6f, 19.5f); lineTo(18f, 19.5f); lineTo(18f, 9f)
            moveTo(10f, 19.5f); lineTo(10f, 14f); lineTo(14f, 14f); lineTo(14f, 19.5f)
        }
    }

    val Pages: ImageVector by lazy {
        strokeIcon("OlivePages") {
            moveTo(6f, 4.5f); lineTo(15f, 4.5f); lineTo(18.5f, 8f); lineTo(18.5f, 19.5f); lineTo(6f, 19.5f); close()
            moveTo(14.5f, 4.5f); lineTo(14.5f, 8.5f); lineTo(18.5f, 8.5f)
            moveTo(9f, 12f); lineTo(15f, 12f)
            moveTo(9f, 15.5f); lineTo(13.5f, 15.5f)
        }
    }

    val Target: ImageVector by lazy {
        strokeIcon("OliveTarget") {
            moveTo(12f, 4f); lineTo(12f, 6.5f)
            moveTo(12f, 17.5f); lineTo(12f, 20f)
            moveTo(4f, 12f); lineTo(6.5f, 12f)
            moveTo(17.5f, 12f); lineTo(20f, 12f)
            moveTo(12f, 7f)
            curveTo(14.8f, 7f, 17f, 9.2f, 17f, 12f)
            curveTo(17f, 14.8f, 14.8f, 17f, 12f, 17f)
            curveTo(9.2f, 17f, 7f, 14.8f, 7f, 12f)
            curveTo(7f, 9.2f, 9.2f, 7f, 12f, 7f)
            close()
        }
    }

    val StatsChart: ImageVector by lazy {
        strokeIcon("OliveStatsChart") {
            moveTo(5f, 19f); lineTo(5f, 13f)
            moveTo(10f, 19f); lineTo(10f, 8f)
            moveTo(15f, 19f); lineTo(15f, 11f)
            moveTo(20f, 19f); lineTo(20f, 5f)
            moveTo(3.5f, 19f); lineTo(21f, 19f)
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("OliveSettings") {
            moveTo(4f, 7f); lineTo(14f, 7f)
            moveTo(18f, 7f); lineTo(20f, 7f)
            moveTo(14f, 5f); lineTo(14f, 9f); lineTo(18f, 9f); lineTo(18f, 5f); close()
            moveTo(4f, 12f); lineTo(7f, 12f)
            moveTo(11f, 12f); lineTo(20f, 12f)
            moveTo(7f, 10f); lineTo(7f, 14f); lineTo(11f, 14f); lineTo(11f, 10f); close()
            moveTo(4f, 17f); lineTo(13f, 17f)
            moveTo(17f, 17f); lineTo(20f, 17f)
            moveTo(13f, 15f); lineTo(13f, 19f); lineTo(17f, 19f); lineTo(17f, 15f); close()
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("OliveSearch") {
            moveTo(10.5f, 4.5f)
            curveTo(13.8f, 4.5f, 16.5f, 7.2f, 16.5f, 10.5f)
            curveTo(16.5f, 13.8f, 13.8f, 16.5f, 10.5f, 16.5f)
            curveTo(7.2f, 16.5f, 4.5f, 13.8f, 4.5f, 10.5f)
            curveTo(4.5f, 7.2f, 7.2f, 4.5f, 10.5f, 4.5f)
            close()
            moveTo(15f, 15f); lineTo(19.5f, 19.5f)
        }
    }

    val Bell: ImageVector by lazy {
        strokeIcon("OliveBell") {
            moveTo(6f, 16f); lineTo(18f, 16f)
            moveTo(7f, 16f); lineTo(7f, 10.5f)
            curveTo(7f, 7.5f, 9.2f, 5f, 12f, 5f)
            curveTo(14.8f, 5f, 17f, 7.5f, 17f, 10.5f)
            lineTo(17f, 16f)
            moveTo(10f, 19f); lineTo(14f, 19f)
        }
    }

    val Calendar: ImageVector by lazy {
        strokeIcon("OliveCalendar") {
            moveTo(4f, 6.5f); lineTo(20f, 6.5f); lineTo(20f, 19.5f); lineTo(4f, 19.5f); close()
            moveTo(4f, 10.5f); lineTo(20f, 10.5f)
            moveTo(8f, 4f); lineTo(8f, 7.5f)
            moveTo(16f, 4f); lineTo(16f, 7.5f)
        }
    }

    val Book: ImageVector by lazy {
        strokeIcon("OliveBook") {
            moveTo(4f, 5.5f); lineTo(12f, 6.8f); lineTo(20f, 5.5f); lineTo(20f, 18.5f); lineTo(12f, 19.8f); lineTo(4f, 18.5f); close()
            moveTo(12f, 6.8f); lineTo(12f, 19.8f)
        }
    }

    val StarFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "OliveStarFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                fillAlpha = 1f,
                stroke = SolidColor(Color.Black),
                strokeAlpha = 1f,
                strokeLineWidth = 1.2f,
                strokeLineJoin = StrokeJoin.Round,
                pathFillType = PathFillType.NonZero,
            ) {
                moveTo(12f, 3.2f)
                lineTo(14.7f, 8.7f)
                lineTo(20.8f, 9.6f)
                lineTo(16.4f, 13.9f)
                lineTo(17.4f, 20.0f)
                lineTo(12f, 17.1f)
                lineTo(6.6f, 20.0f)
                lineTo(7.6f, 13.9f)
                lineTo(3.2f, 9.6f)
                lineTo(9.3f, 8.7f)
                close()
            }
        }.build()
    }

    private inline fun strokeIcon(
        name: String,
        crossinline block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                fillAlpha = 1f,
                stroke = SolidColor(Color.Black),
                strokeAlpha = 1f,
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                strokeLineMiter = 4f,
                pathFillType = PathFillType.NonZero,
            ) {
                block()
            }
        }.build()
    }
}
