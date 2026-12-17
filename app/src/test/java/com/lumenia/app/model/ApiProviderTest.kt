package com.lumenia.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ApiProviderTest {

    @Test
    fun testProviderDefaults() {
        val gemini = ApiProvider.GEMINI
        assertEquals("gemini-1.5-flash", gemini.defaultModel)
        assertNotNull(gemini.keyUrl)

        val openai = ApiProvider.OPENAI
        assertEquals("gpt-4o-mini", openai.defaultModel)

        val groq = ApiProvider.GROQ
        assertEquals("llama-3.3-70b-versatile", groq.defaultModel)
    }

    @Test
    fun testProviderFromString() {
        val gemini = ApiProvider.fromString("gemini")
        assertEquals(ApiProvider.GEMINI, gemini)

        val unknown = ApiProvider.fromString("non_existent")
        assertEquals(ApiProvider.GEMINI, unknown)
    }

    @Test
    fun testMessageRole() {
        assertEquals(MessageRole.USER, MessageRole.fromString("user"))
        assertEquals(MessageRole.ASSISTANT, MessageRole.fromString("assistant"))
        assertEquals(MessageRole.SYSTEM, MessageRole.fromString("system"))
    }
}
