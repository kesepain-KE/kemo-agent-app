package com.kesepain.kemoapp.ui.screens.chat

import com.kesepain.kemoapp.R

internal enum class ChatCommand(val token: String, val label: Int, val detail: Int) {
    New("/new", R.string.new_conversation, R.string.command_new_detail),
    Save("/save", R.string.save_and_new, R.string.command_save_detail),
    Clear("/clear", R.string.clear_conversation, R.string.command_clear_detail),
    Compress("/compress", R.string.compress_context, R.string.command_compress_detail),
    Retry("/retry", R.string.regenerate_response, R.string.command_retry_detail);

    companion object {
        fun exact(text: String): ChatCommand? = entries.firstOrNull { it.token.equals(text.trim(), ignoreCase = true) }

        fun matches(text: String): List<ChatCommand> {
            val prefix = text.trim()
            if (!prefix.startsWith('/') || prefix.any(Char::isWhitespace)) return emptyList()
            return entries.filter { it.token.startsWith(prefix, ignoreCase = true) }
        }
    }
}
