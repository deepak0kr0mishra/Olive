package com.olive.diary.ui.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.olive.diary.data.model.PageBlock
import com.olive.diary.data.model.toggleLinePrefixOnBlock
import org.junit.Assert.assertEquals
import org.junit.Test

class PaperEditorTest {
    @Test
    fun toggleCheckbox_cyclesPlainToUncheckedToCheckedToPlain() {
        val block = PageBlock.TextBlock(text = "Buy olive notebook")
        val plain = TextFieldValue("Buy olive notebook", TextRange(18))

        val (b1, unchecked) = toggleLinePrefixOnBlock(block, plain, bullet = false)
        assertEquals("[ ] Buy olive notebook", unchecked.text)

        val (b2, checked) = toggleLinePrefixOnBlock(b1, unchecked, bullet = false)
        assertEquals("[x] Buy olive notebook", checked.text)

        val (_, backToPlain) = toggleLinePrefixOnBlock(b2, checked, bullet = false)
        assertEquals("Buy olive notebook", backToPlain.text)
    }

    @Test
    fun toggleBullet_togglesOnlyCurrentLine() {
        val block = PageBlock.TextBlock(text = "First line\nSecond line")
        val multiLine = TextFieldValue("First line\nSecond line", TextRange(15))
        val (_, bulleted) = toggleLinePrefixOnBlock(block, multiLine, bullet = true)
        assertEquals("First line\n• Second line", bulleted.text)
    }
}
