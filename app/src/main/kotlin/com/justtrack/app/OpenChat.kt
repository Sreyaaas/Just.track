package com.justtrack.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.AiApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Opens a chat link in its own app when that's installed, otherwise wherever links open. */
object OpenChat {

    private fun packagesFor(app: AiApp): List<String> = when (app) {
        AiApp.CHATGPT -> listOf("com.openai.chatgpt")
        AiApp.CLAUDE -> listOf("com.anthropic.claude")
        AiApp.GEMINI -> listOf("com.google.android.apps.bard")
        AiApp.DEEPSEEK -> listOf("com.deepseek.chat")
        AiApp.KIMI -> listOf("com.moonshot.kimichat", "com.moonshot.kimi")
        AiApp.GROK -> listOf("ai.x.grok", "com.twitter.android")
        AiApp.PERPLEXITY -> listOf("ai.perplexity.app.android")
        AiApp.COPILOT -> listOf("com.microsoft.copilot")
        AiApp.META_AI -> listOf("com.facebook.stella")
        AiApp.MISTRAL -> listOf("ai.mistral.chat")
        AiApp.QWEN -> listOf("ai.qwenlm.chat.android")
        AiApp.POE -> listOf("com.poe.android")
        AiApp.NOTEBOOKLM -> listOf("com.google.android.apps.labs.language.tailwind")
        AiApp.MANUS -> listOf("tech.butterfly.app")
        else -> emptyList()
    }

    /** Returns false when nothing on the phone can open the link. */
    fun open(context: Context, url: String): Boolean {
        val uri = Uri.parse(url)
        // A package name that's wrong or not installed just falls through to the next one.
        (packagesFor(AiApp.fromUrl(url)) + null).forEach { pkg ->
            val view = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(view)
                return true
            } catch (_: ActivityNotFoundException) {
                // Try the next one.
            } catch (_: SecurityException) {
                // The app has a screen for this link but doesn't let others open it.
            }
        }
        Toast.makeText(context, "Nothing on this phone can open that link", Toast.LENGTH_LONG).show()
        return false
    }
}

/** Where a reminder's notification lands: opens the chat and is gone, without showing just.track. */
class OpenChatActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent?.getStringExtra(EXTRA_URL)
        val id = intent?.getLongExtra(EXTRA_ID, 0L) ?: 0L
        if (url != null && OpenChat.open(this, url) && id != 0L) {
            val appContext = applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { JustTrackDatabase.getInstance(appContext).savedChatDao().markOpened(id, System.currentTimeMillis()) }
            }
        }
        finish()
    }

    companion object {
        private const val EXTRA_URL = "extra_url"
        private const val EXTRA_ID = "extra_id"

        fun intent(context: Context, chat: SavedChatEntity): Intent =
            Intent(context, OpenChatActivity::class.java)
                // Keeps each chat's notification pointing at its own link.
                .setData(Uri.parse("justtrack-chat://${chat.id}"))
                .putExtra(EXTRA_URL, chat.url)
                .putExtra(EXTRA_ID, chat.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
