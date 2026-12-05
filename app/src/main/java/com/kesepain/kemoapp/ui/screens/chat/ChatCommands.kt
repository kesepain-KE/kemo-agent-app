package com.kesepain.kemoapp.ui.screens.chat

import com.kesepain.kemoapp.R

internal enum class ChatCommand(val token: String, val label: Int, val detail: Int) {
    New("/new", R.string.new_conversation, R.string.command_new_detail),
    Save("/save", R.string.save_and_new, R.string.command_save_detail),
    Clear("/clear", R.string.clear_conversation, R.string.command_clear_detail),
    Compress("/compress", R.string.compress_context, R.string.command_compress_detail),
    Retry("/retry", R.string.regenerate_response, R.string.command_retry_detail),
    Undo("/undo", R.string.tablet_undo_round, R.string.command_undo_detail),
    Workbench("/workbench", R.string.phone_workbench, R.string.command_workbench_detail);

    companion object {
        private val phoneCommands = entries.filterNot { it == Undo || it == Workbench }
        private val tabletCommands = listOf(Compress, Undo, Workbench) + phoneCommands.filterNot { it == Compress }

        private fun commands(tablet: Boolean) = if (tablet) tabletCommands else phoneCommands

        private fun normalize(text: String, tablet: Boolean): String {
            val trimmed = text.trim()
            return if (tablet && trimmed.startsWith('\\')) trimmed.replaceFirstChar { '/' } else trimmed
        }

        fun exact(text: String, tablet: Boolean = false): ChatCommand? {
            val token = normalize(text, tablet)
            return commands(tablet).firstOrNull { it.token.equals(token, ignoreCase = true) }
        }

        fun matches(text: String, tablet: Boolean = false): List<ChatCommand> {
            val prefix = normalize(text, tablet)
            if (!prefix.startsWith('/') || prefix.any(Char::isWhitespace)) return emptyList()
            return commands(tablet).filter { it.token.startsWith(prefix, ignoreCase = true) }
        }
    }
}
