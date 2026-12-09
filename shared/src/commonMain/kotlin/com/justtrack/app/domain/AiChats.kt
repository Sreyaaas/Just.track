package com.justtrack.app.domain

/**
 * The AI apps a saved chat can come from, told apart by the web address of the link.
 * A host matches itself and its subdomains; "host/path" also needs the start of the path.
 */
enum class AiApp(val label: String, vararg val addresses: String) {
    CHATGPT("ChatGPT", "chatgpt.com", "chat.openai.com"),
    CLAUDE("Claude", "claude.ai"),
    GEMINI("Gemini", "gemini.google.com", "g.co/gemini", "bard.google.com"),
    DEEPSEEK("DeepSeek", "deepseek.com"),
    KIMI("Kimi", "kimi.com", "kimi.ai", "kimi.moonshot.cn"),
    GROK("Grok", "grok.com", "x.com/i/grok", "twitter.com/i/grok", "x.ai"),
    PERPLEXITY("Perplexity", "perplexity.ai", "pplx.ai"),
    COPILOT("Copilot", "copilot.microsoft.com", "copilot.cloud.microsoft", "m365.cloud.microsoft", "github.com/copilot"),
    META_AI("Meta AI", "meta.ai"),
    MISTRAL("Mistral", "mistral.ai"),
    QWEN("Qwen", "qwen.ai", "qwenlm.ai", "tongyi.aliyun.com", "tongyi.com", "qianwen.com"),
    ZAI("Z.ai", "z.ai", "chatglm.cn"),
    MINIMAX("MiniMax", "minimax.io", "minimaxi.com"),
    DOUBAO("Doubao", "doubao.com", "dola.com"),
    MANUS("Manus", "manus.im"),
    POE("Poe", "poe.com"),
    NOTEBOOKLM("NotebookLM", "notebooklm.google.com", "notebooklm.google"),
    AI_STUDIO("AI Studio", "aistudio.google.com", "ai.studio"),
    HUGGING_CHAT("HuggingChat", "huggingface.co/chat", "hf.co/chat"),
    PI("Pi", "pi.ai"),
    YUANBAO("Yuanbao", "yuanbao.tencent.com"),
    OTHER("Chat"),
    ;

    companion object {
        fun fromUrl(url: String): AiApp {
            val address = url.trim().lowercase()
                .substringAfter("://")
                .substringBefore("?").substringBefore("#")
            val host = address.substringBefore("/").substringAfterLast("@").substringBefore(":").removePrefix("www.")
            val path = "/" + address.substringAfter("/", "")
            return entries.firstOrNull { app ->
                app.addresses.any { known ->
                    val knownHost = known.substringBefore("/")
                    val knownPath = known.substringAfter("/", "")
                    (host == knownHost || host.endsWith(".$knownHost")) &&
                        (knownPath.isEmpty() || path == "/$knownPath" || path.startsWith("/$knownPath/"))
                }
            } ?: OTHER
        }
    }
}

/** A link, and the title that came with it if any. */
data class ChatLink(val url: String, val title: String) {
    val app: AiApp get() = AiApp.fromUrl(url)
}

object ChatLinkParser {
    private val fullLink = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val bareLink = Regex("""(?<![\w@./-])(?:[a-z0-9-]+\.)+[a-z]{2,}(?:/[^\s<>"]*)?""", RegexOption.IGNORE_CASE)

    /** Wording the apps add around a shared link, which says nothing about the chat. */
    private val filler = listOf(
        Regex("""^(?:check out|take a look at|have a look at|look at|see|read|view|open|here(?:'|’)?s|here is|sharing)(?:\s+(?:a|an|the|this|my|our|your|public|shared|link|to|chatgpt|claude|gemini|grok|kimi|deepseek|perplexity))*\s+(?:chat|conversation|thread|answer|response|link)\b(?:\s+(?:on|with|from|in|by)\s+[\w. ]{1,20})?\s*[:.!-]*\s*""", RegexOption.IGNORE_CASE),
        Regex("""^(?:shared|sent)\s+(?:via|from|with|by)\s+[\w. ]{1,20}$""", RegexOption.IGNORE_CASE),
        Regex("""\s*[-|·–—]\s*(?:shared (?:via|from) )?(?:chatgpt|openai|claude|google gemini|gemini|deepseek|kimi|grok|perplexity|microsoft copilot|copilot|meta ai|le chat|mistral|qwen|poe)\s*$""", RegexOption.IGNORE_CASE),
        Regex("""^(?:chatgpt|openai|claude|google gemini|gemini|deepseek|kimi|grok|perplexity|microsoft copilot|copilot|meta ai|le chat|mistral|qwen|poe)\s*[-|·–—:]\s*""", RegexOption.IGNORE_CASE),
    )

    /** Finds the chat link in pasted or shared text. An AI link wins over any other link in there. */
    fun parse(text: String, subject: String? = null): ChatLink? {
        val found = fullLink.findAll(text).map { it.value to cleanEnd(it.value) }.toList()
            .ifEmpty { bareLink.findAll(text).map { it.value to "https://" + cleanEnd(it.value) }.toList() }
        val (raw, url) = found.firstOrNull { AiApp.fromUrl(it.second) != AiApp.OTHER } ?: found.firstOrNull() ?: return null
        val around = text.replace(raw, "\n").lines().map(::cleanTitle).firstOrNull { it.length > 2 }
        val title = subject?.let(::cleanTitle)?.takeIf { it.length > 2 && fullLink.find(it) == null } ?: around.orEmpty()
        return ChatLink(url = url, title = title.take(120).trim())
    }

    /** Same chat, whatever tracking bits the link carries. */
    fun sameChat(a: String, b: String): Boolean = key(a) == key(b)

    private fun key(url: String) = url.trim().substringAfter("://").removePrefix("www.")
        .substringBefore("?").substringBefore("#").trimEnd('/')
        // Search-style links keep the conversation in the query.
        .let { if ('/' in it) it else url.trim() }

    private fun cleanEnd(link: String) = link.trimEnd('.', ',', ';', ':', '!', '\'', ')', ']', '}', '*')

    private fun cleanTitle(line: String): String {
        var text = line.trim().trim('"', '“', '”', '*', '-', '|', ':', ' ')
        filler.forEach { text = text.replace(it, "").trim() }
        val lone = text.trim('.', '!', ' ')
        return if (AiApp.entries.any { it.label.equals(lone, ignoreCase = true) } || lone.equals("Google Gemini", ignoreCase = true)) "" else text
    }
}
