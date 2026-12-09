package dev.nesyou.scopai.data.models.local.converters

import org.junit.Assert.assertEquals
import org.junit.Test

class AiModelConvertersTest {
    private val converters = AiModelConverters()

    @Test
    fun serializesListsAsJsonWithoutLosingPunctuationOrUnicode() {
        assertEquals(
            """["text,image","say \"hi\"","日本語"]""",
            converters.encodeStrings(listOf("text,image", "say \"hi\"", "日本語")),
        )
    }

    @Test
    fun readsJsonListsIncludingEmptyListsAndEmptyValues() {
        assertEquals(emptyList<String>(), converters.decodeStrings("[]"))
        assertEquals(
            listOf("", "text,image", "say \"hi\"", "日本語"),
            converters.decodeStrings("""["","text,image","say \"hi\"","日本語"]"""),
        )
        assertEquals("[]", converters.encodeStrings(emptyList()))
    }
}
