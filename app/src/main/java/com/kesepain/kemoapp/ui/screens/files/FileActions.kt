package com.kesepain.kemoapp.ui.screens.files

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.repo.FileChange
import com.kesepain.kemoapp.data.repo.FilePreviewPayload
import com.kesepain.kemoapp.data.repo.RemoteFile

internal data class FileActions(
    val pendingKeys: Set<String>,
    val read: suspend (RemoteFile) -> FilePreviewPayload,
    val download: (RemoteFile) -> Unit,
    val change: (RemoteFile, FileChange, String) -> Unit,
    val copied: () -> Unit,
)

@Composable
internal fun FileActionsMenu(file: RemoteFile, actions: FileActions, online: Boolean) {
    val context = LocalContext.current
    var menu by remember(file) { mutableStateOf(false) }
    var operation by remember(file) { mutableStateOf<FileChange?>(null) }
    var name by remember(file) { mutableStateOf("") }
    val busy = "file:${file.key}" in actions.pendingKeys || "download:${file.key}" in actions.pendingKeys
    Box {
        IconButton(onClick = { menu = true }, enabled = !busy) {
            Icon(Icons.Default.MoreVert, stringResource(R.string.file_actions, file.name))
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.file_copy_relative_path)) },
                enabled = file.workspacePath.isNotBlank(),
                onClick = {
                    menu = false
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText(file.name, file.workspacePath))
                    actions.copied()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.download)) },
                enabled = online,
                onClick = { menu = false; actions.download(file) },
            )
            if (file.area.writable) {
                for (change in FileChange.entries) {
                    DropdownMenuItem(
                        text = { Text(stringResource(change.label())) },
                        enabled = online,
                        onClick = {
                            menu = false
                            name = if (change == FileChange.Copy) copyName(file.name) else file.name
                            operation = change
                        },
                    )
                }
            }
        }
    }
    operation?.let { change ->
        AlertDialog(
            onDismissRequest = { operation = null },
            title = { Text(stringResource(change.label())) },
            text = {
                if (change == FileChange.Trash) {
                    Text(stringResource(R.string.file_trash_confirmation, file.workspacePath.ifBlank { file.path }))
                } else {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.file_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = online && !busy && (change == FileChange.Trash || (name.isNotBlank() && name.trim() != file.name)),
                    onClick = {
                        operation = null
                        actions.change(file, change, if (change == FileChange.Trash) "" else name.trim())
                    },
                ) { Text(stringResource(change.label())) }
            },
            dismissButton = {
                TextButton(onClick = { operation = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private fun FileChange.label(): Int = when (this) {
    FileChange.Copy -> R.string.file_copy
    FileChange.Rename -> R.string.file_rename
    FileChange.Trash -> R.string.delete
}

private fun copyName(name: String): String {
    val stem = name.substringBeforeLast('.')
    val extension = name.substringAfterLast('.', "")
    return if (extension.isEmpty()) "$name (2)" else "$stem (2).$extension"
}
