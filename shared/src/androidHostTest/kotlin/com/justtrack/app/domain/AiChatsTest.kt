package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiChatsTest {

    @Test
    fun `each app is known by its links`() {
        mapOf(
            "https://chatgpt.com/share/6759-abc" to AiApp.CHATGPT,
            "https://chat.openai.com/share/abc" to AiApp.CHATGPT,
            "https://claude.ai/share/8f1c" to AiApp.CLAUDE,
            "https://gemini.google.com/share/1a2b" to AiApp.GEMINI,
            "https://g.co/gemini/share/1a2b" to AiApp.GEMINI,
            "https://share.gemini.google/aBc123" to AiApp.GEMINI,
            "https://SHARE.gemini.google/aBc123?hl=en-IN" to AiApp.GEMINI,
            "https://share.google/gemini/aBc123" to AiApp.GEMINI,
            "https://share.google/aimode/aBc123" to AiApp.GOOGLE_AI_MODE,
            "https://www.google.com/search?udm=50&q=heat+pumps" to AiApp.GOOGLE_AI_MODE,
            "https://www.google.co.in/search?q=heat+pumps&udm=50" to AiApp.GOOGLE_AI_MODE,
            "https://chat.com/share/1" to AiApp.CHATGPT,
            "https://claude.com/share/1" to AiApp.CLAUDE,
            "https://copilot.com/shares/1" to AiApp.COPILOT,
            "https://copilot.new.microsoft/shares/1" to AiApp.COPILOT,
            "https://chat.deepseek.com/share/xyz" to AiApp.DEEPSEEK,
            "https://www.kimi.com/share/d0" to AiApp.KIMI,
            "https://kimi.moonshot.cn/share/d0" to AiApp.KIMI,
            "https://grok.com/share/bGVn" to AiApp.GROK,
            "https://x.com/i/grok/share/abc" to AiApp.GROK,
            "https://www.perplexity.ai/search/what-is-x" to AiApp.PERPLEXITY,
            "https://copilot.microsoft.com/shares/abc" to AiApp.COPILOT,
            "https://www.meta.ai/share/abc" to AiApp.META_AI,
            "https://chat.mistral.ai/chat/abc" to AiApp.MISTRAL,
            "https://chat.qwen.ai/s/abc" to AiApp.QWEN,
            "https://chat.z.ai/s/abc" to AiApp.ZAI,
            "https://poe.com/s/abc" to AiApp.POE,
            "https://notebooklm.google.com/notebook/abc" to AiApp.NOTEBOOKLM,
            "https://aistudio.google.com/app/prompts/abc" to AiApp.AI_STUDIO,
            "https://huggingface.co/chat/r/abc" to AiApp.HUGGING_CHAT,
        ).forEach { (url, app) -> assertEquals(url, app, AiApp.fromUrl(url)) }
    }

    @Test
    fun `look-alike addresses aren't mistaken for an AI app`() {
        listOf(
            "https://notclaude.ai/share/1",
            "https://chatgpt.com.evil.example/share/1",
            "https://evil.example/chatgpt.com",
            "https://x.com/someone/status/1",
            "https://g.co/maps",
            "https://share.google/aBc123",
            "https://www.google.com/search?q=gemini",
            "https://gemini.google.evil.example/share/1",
            "https://gemini.notgoogle/share/1",
            "https://support.google.com/gemini/answer/1",
            "https://google.evil/search?udm=50",
            "https://microsoft.com/windows",
            "https://huggingface.co/models",
            "https://netflix.com",
            "https://amazon.in/dp/B0",
        ).forEach { assertEquals(it, AiApp.OTHER, AiApp.fromUrl(it)) }
    }

    @Test
    fun `a bare link has no title`() {
        assertEquals(ChatLink("https://claude.ai/share/8f1c", ""), ChatLinkParser.parse("https://claude.ai/share/8f1c"))
    }

    @Test
    fun `the title comes from the subject or the text around the link`() {
        assertEquals("Trip to Spiti", ChatLinkParser.parse("https://chatgpt.com/share/1", "Trip to Spiti")!!.title)
        assertEquals("Trip to Spiti", ChatLinkParser.parse("https://chatgpt.com/share/1", "ChatGPT - Trip to Spiti")!!.title)
        assertEquals("Trip to Spiti", ChatLinkParser.parse("Trip to Spiti - Claude\nhttps://claude.ai/share/1")!!.title)
        assertEquals("Trip to Spiti", ChatLinkParser.parse("\"Trip to Spiti\" https://grok.com/share/1")!!.title)
        assertEquals("How heat pumps work", ChatLinkParser.parse("Check out this chat: How heat pumps work https://poe.com/s/1")!!.title)
    }

    @Test
    fun `wording added by the app isn't a title`() {
        listOf(
            "Check out this chat https://chatgpt.com/share/1",
            "Here's a link to our conversation: https://gemini.google.com/share/1",
            "Shared via Perplexity\nhttps://perplexity.ai/search/1",
            "Google Gemini\nhttps://g.co/gemini/share/1",
            "Google Gemini\nhttps://share.gemini.google/1",
        ).forEach { assertEquals(it, "", ChatLinkParser.parse(it)!!.title) }
    }

    @Test
    fun `a real title that starts like the wording survives`() {
        assertEquals("See how tax slabs changed", ChatLinkParser.parse("See how tax slabs changed https://claude.ai/share/1")!!.title)
    }

    @Test
    fun `links without https and with trailing punctuation work`() {
        assertEquals("https://chatgpt.com/share/1", ChatLinkParser.parse("chatgpt.com/share/1")!!.url)
        assertEquals("https://claude.ai/share/1", ChatLinkParser.parse("(https://claude.ai/share/1).")!!.url)
    }

    @Test
    fun `the AI link wins when there are several`() {
        assertEquals("https://claude.ai/share/1", ChatLinkParser.parse("from https://example.com see https://claude.ai/share/1")!!.url)
    }

    @Test
    fun `text without a link is nothing`() {
        assertNull(ChatLinkParser.parse("just some words. And more"))
        assertNull(ChatLinkParser.parse("mail me at a@b.com"))
        assertNull(ChatLinkParser.parse(""))
    }

    @Test
    fun `the same chat is recognised through tracking bits`() {
        assertTrue(ChatLinkParser.sameChat("https://chatgpt.com/share/1?utm=a", "https://www.chatgpt.com/share/1/"))
        assertFalse(ChatLinkParser.sameChat("https://chatgpt.com/share/1", "https://chatgpt.com/share/2"))
    }
}
