package com.nuvio.tv.core.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleTranslationTextTest {
    @Test
    fun `a reply in fences is read by line number`() {
        val reply = "```json\n{\"lines\":[{\"id\":1,\"text\":\"Two\"},{\"id\":0,\"text\":\"One\\\\nmore\"}]}\n```"
        assertEquals(mapOf(1 to "Two", 0 to "One\nmore"), readSubtitleTranslation(reply))
    }

    @Test
    fun `a reply cut off part way keeps the lines that arrived whole`() {
        assertEquals(mapOf(0 to "One"), readSubtitleTranslation("{\"lines\":[{\"id\":0,\"text\":\"One\"},{\"id\":1,\"te"))
        assertTrue(readSubtitleTranslation("Sorry, no.").isEmpty())
    }

    @Test
    fun `spacing doesn't make another line and symbols need no translation`() {
        assertEquals(subtitleLineKey("Hola,  amigo \n adios"), subtitleLineKey("Hola, amigo\nadios"))
        assertFalse(hasWords("♪ ... ♪"))
        assertTrue(hasWords("¿Qué?"))
    }

    @Test
    fun `the prompt names the language and numbers every line`() {
        val prompt = subtitleTranslationPrompt(listOf("Hola", "Adios"), "en")
        assertTrue("English" in prompt.system)
        assertEquals("[{\"id\":0,\"text\":\"Hola\"},{\"id\":1,\"text\":\"Adios\"}]", prompt.user)
    }
}
