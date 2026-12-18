package com.olive.diary.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.olive.diary.R

/** The 10 curated offline writing fonts selectable per page. */
enum class OliveWritingFont(
    val id: String,
    val displayName: String,
    val categoryLabel: String,
) {
    JOURNAL_SERIF("journal_serif", "Journal Serif", "Classic"),
    CLEAN_SANS("clean_sans", "Clean Sans", "Minimal"),
    NOTO_SERIF("noto_serif", "Noto Serif", "Editorial"),
    NOTO_DISPLAY("noto_display", "Noto Display", "Book"),
    PALATINO("palatino", "Palatino", "Literary"),
    CENTURY("century", "Century", "Print"),
    LIBERATION_SERIF("liberation_serif", "Liberation Serif", "Formal"),
    LATO("lato", "Lato", "Humanist"),
    NOTO_SANS("noto_sans", "Noto Sans", "Crisp"),
    TYPEWRITER("typewriter", "Typewriter", "Mono"),
    ;

    fun fontFamily(): FontFamily = when (this) {
        JOURNAL_SERIF -> FontFamily.Serif
        CLEAN_SANS -> FontFamily.SansSerif
        NOTO_SERIF -> NotoSerifFamily
        NOTO_DISPLAY -> NotoDisplayFamily
        PALATINO -> PalatinoFamily
        CENTURY -> CenturyFamily
        LIBERATION_SERIF -> LiberationSerifFamily
        LATO -> LatoFamily
        NOTO_SANS -> NotoSansFamily
        TYPEWRITER -> TypewriterFamily
    }

    companion object {
        fun fromId(id: String?): OliveWritingFont =
            entries.firstOrNull { it.id == id } ?: JOURNAL_SERIF
    }
}

private val NotoSerifFamily by lazy {
    FontFamily(
        Font(R.font.noto_serif_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.noto_serif_bold, FontWeight.Bold, FontStyle.Normal),
        Font(R.font.noto_serif_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.noto_serif_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )
}

private val NotoDisplayFamily by lazy {
    FontFamily(
        Font(R.font.noto_display_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.noto_display_bold, FontWeight.Bold, FontStyle.Normal),
        Font(R.font.noto_display_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.noto_display_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )
}

private val PalatinoFamily by lazy {
    FontFamily(
        Font(R.font.palatino_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.palatino_bold, FontWeight.Bold, FontStyle.Normal),
        Font(R.font.palatino_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.palatino_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )
}

private val CenturyFamily by lazy {
    FontFamily(
        Font(R.font.century_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.century_bold, FontWeight.Bold, FontStyle.Normal),
        Font(R.font.century_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.century_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )
}

private val LiberationSerifFamily by lazy {
    FontFamily(
        Font(R.font.liberation_serif_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.liberation_serif_bold, FontWeight.Bold, FontStyle.Normal),
        Font(R.font.liberation_serif_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.liberation_serif_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )
}

private val LatoFamily by lazy {
    FontFamily(
        Font(R.font.lato_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.lato_bold, FontWeight.Bold, FontStyle.Normal),
        Font(R.font.lato_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.lato_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )
}

private val NotoSansFamily by lazy {
    FontFamily(
        Font(R.font.noto_sans_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.noto_sans_bold, FontWeight.Bold, FontStyle.Normal),
        Font(R.font.noto_sans_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.noto_sans_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )
}

private val TypewriterFamily by lazy {
    FontFamily(
        Font(R.font.liberation_mono_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.liberation_mono_bold, FontWeight.Bold, FontStyle.Normal),
        Font(R.font.liberation_mono_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.liberation_mono_bold_italic, FontWeight.Bold, FontStyle.Italic),
    )
}
