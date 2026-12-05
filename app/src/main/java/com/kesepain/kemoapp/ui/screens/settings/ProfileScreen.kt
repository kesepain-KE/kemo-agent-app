package com.kesepain.kemoapp.ui.screens.settings

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.local.AccountConfig
import com.kesepain.kemoapp.data.local.AccountTransferCodec
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon
import com.kesepain.kemoapp.ui.components.LoadingOutlinedButton
import com.kesepain.kemoapp.ui.components.SectionHeader
import com.kesepain.kemoapp.ui.components.StatusChip
import com.kesepain.kemoapp.ui.theme.LocalKemoDesign

@Composable
fun ProfileScreen(
    accounts: List<AccountConfig>,
    currentId: String,
    connected: Boolean,
    avatarBytes: ByteArray?,
    accountImportBusy: Boolean,
    accountExportBusy: Boolean,
    onSwitch: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: () -> Unit,
    onImport: (Uri, String) -> Unit,
    onExport: (String, Uri, String) -> Unit,
    connectionIssue: Int?,
    connectionCheckMessage: Int?,
    checkingConnection: Boolean,
    onCheckConnection: () -> Unit,
    footer: LazyListScope.() -> Unit = {},
) {
    val phone = LocalKemoDesign.current
    val accountTransferBusy = accountImportBusy || accountExportBusy
    val current = accounts.firstOrNull { it.id == currentId }
    var actionAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    var exportPasswordAccountId by remember { mutableStateOf<String?>(null) }
    var exportPassword by remember { mutableStateOf("") }
    var exportPasswordConfirmation by remember { mutableStateOf("") }
    var pendingExport by remember { mutableStateOf<PendingAccountExport?>(null) }
    var importSource by remember { mutableStateOf<Uri?>(null) }
    var importPassword by remember { mutableStateOf("") }
    val createAccountFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AccountTransferCodec.MIME_TYPE),
    ) { destination ->
        val request = pendingExport
        pendingExport = null
        if (destination != null && request != null) {
            onExport(request.accountId, destination, request.password)
        }
    }
    val openAccountFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source ->
        if (source != null) {
            importPassword = ""
            importSource = source
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (phone) item {
            val colors = MaterialTheme.colorScheme
            Surface(color = colors.surfaceContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UserAvatar(avatarBytes, current?.label.orEmpty())
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(current?.label ?: stringResource(R.string.phone_no_account), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (current != null) {
                            Text(
                                stringResource(R.string.bridge_bound_user, current.boundUser),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val check = connectionCheckMessage
                            if (check != null) Text(
                                stringResource(check),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (check == R.string.connection_check_success) colors.primary else colors.error,
                            ) else StatusChip(if (connected) "connected" else stringResource(R.string.disconnected))
                        }
                    }
                    if (current != null) IconButton(onClick = onCheckConnection, enabled = !checkingConnection) {
                        if (checkingConnection) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else KemoIcon(KemoGlyph.Refresh, stringResource(R.string.connection_check))
                    }
                }
            }
        } else item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(avatarBytes, current?.label.orEmpty())
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(current?.label ?: stringResource(R.string.profile_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.kemo_account), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusChip(if (connected) "connected" else stringResource(R.string.disconnected))
            }
        }

        item { SectionHeader(stringResource(R.string.account), glyph = KemoGlyph.Account) }
        items(accounts, key = { it.id }) { account ->
            Card(
                modifier = Modifier.fillMaxWidth().combinedClickable(
                    onClick = { actionAccountId = account.id },
                    onLongClick = { actionAccountId = account.id },
                ),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = if (account.id == currentId) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(account.label, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(account.baseUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val issue = when {
                            account.peerId.isBlank() -> R.string.bridge_binding_pending
                            account.id == currentId -> connectionIssue
                            else -> null
                        }
                        if (issue != null) Text(
                            stringResource(issue),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (account.id != currentId) TextButton(onClick = { onSwitch(account.id) }) { Text(stringResource(R.string.switch_account)) }
                    if (phone) IconButton(onClick = { actionAccountId = account.id }) {
                        KemoIcon(KemoGlyph.More, stringResource(R.string.phone_account_actions, account.label))
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = onAdd, enabled = !accountTransferBusy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.add_account))
            }
        }
        item {
            LoadingOutlinedButton(
                onClick = {
                    openAccountFile.launch(
                        arrayOf(AccountTransferCodec.MIME_TYPE, "application/octet-stream"),
                    )
                },
                enabled = !accountTransferBusy,
                loading = accountImportBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.import_account))
            }
        }

        footer()
    }
    val actionAccount = accounts.firstOrNull { it.id == actionAccountId }
    if (actionAccount != null) {
        AlertDialog(
            onDismissRequest = { actionAccountId = null },
            title = { Text(actionAccount.label) },
            text = {
                Column {
                    Text(stringResource(R.string.account_long_press_hint))
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { actionAccountId = null; onEdit(actionAccount.id) },
                        enabled = !accountTransferBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        KemoIcon(KemoGlyph.Rename, null, Modifier.padding(end = 6.dp).size(18.dp), enabled = !accountTransferBusy)
                        Text(stringResource(R.string.edit_account))
                    }
                    TextButton(
                        onClick = {
                            actionAccountId = null
                            exportPassword = ""
                            exportPasswordConfirmation = ""
                            exportPasswordAccountId = actionAccount.id
                        },
                        enabled = !accountTransferBusy && actionAccount.peerId.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.export_account))
                    }
                    TextButton(
                        onClick = { actionAccountId = null; onDelete(actionAccount.id) },
                        enabled = !accountTransferBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        KemoIcon(KemoGlyph.Delete, null, Modifier.padding(end = 6.dp).size(18.dp), enabled = !accountTransferBusy)
                        Text(stringResource(R.string.delete_account), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { actionAccountId = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    val exportAccount = accounts.firstOrNull { it.id == exportPasswordAccountId }
    if (exportAccount != null) {
        ExportAccountPasswordDialog(
            accountName = exportAccount.label,
            password = exportPassword,
            confirmation = exportPasswordConfirmation,
            onPasswordChange = { exportPassword = it },
            onConfirmationChange = { exportPasswordConfirmation = it },
            onDismiss = {
                exportPasswordAccountId = null
                exportPassword = ""
                exportPasswordConfirmation = ""
            },
            onConfirm = {
                pendingExport = PendingAccountExport(exportAccount.id, exportPassword)
                exportPasswordAccountId = null
                exportPassword = ""
                exportPasswordConfirmation = ""
                createAccountFile.launch(exportFileName(exportAccount))
            },
        )
    }

    if (importSource != null) {
        ImportAccountPasswordDialog(
            password = importPassword,
            onPasswordChange = { importPassword = it },
            onDismiss = {
                importSource = null
                importPassword = ""
            },
            onConfirm = {
                val source = importSource
                val password = importPassword
                importSource = null
                importPassword = ""
                if (source != null) onImport(source, password)
            },
        )
    }
}

private data class PendingAccountExport(val accountId: String, val password: String)

private fun exportFileName(account: AccountConfig): String {
    val label = account.label
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .trim()
        .take(48)
        .ifBlank { "account" }
    return "kemo-account-$label.${AccountTransferCodec.FILE_EXTENSION}"
}

@Composable
private fun ExportAccountPasswordDialog(
    accountName: String,
    password: String,
    confirmation: String,
    onPasswordChange: (String) -> Unit,
    onConfirmationChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val passwordLongEnough = password.length >= AccountTransferCodec.MIN_PASSWORD_LENGTH
    val passwordsMatch = password == confirmation
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_account)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.account_export_description, accountName))
                OutlinedTextField(
                    value = password,
                    onValueChange = onPasswordChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.account_transfer_password)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = onConfirmationChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.confirm_account_transfer_password)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    isError = confirmation.isNotEmpty() && !passwordsMatch,
                    singleLine = true,
                )
                Text(
                    stringResource(R.string.account_transfer_password_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = passwordLongEnough && passwordsMatch) {
                Text(stringResource(R.string.choose_export_file))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ImportAccountPasswordDialog(
    password: String,
    onPasswordChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_account)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.account_import_description))
                OutlinedTextField(
                    value = password,
                    onValueChange = onPasswordChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.account_transfer_password)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = password.isNotEmpty()) {
                Text(stringResource(R.string.import_account))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun UserAvatar(bytes: ByteArray?, username: String, size: Dp = 56.dp, describe: Boolean = true) {
    val bitmap = remember(bytes?.contentHashCode()) {
        bytes?.let { value -> runCatching { BitmapFactory.decodeByteArray(value, 0, value.size)?.asImageBitmap() }.getOrNull() }
    }
    Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap, if (describe) stringResource(R.string.user_avatar) else null, Modifier.fillMaxSize())
        else Text(
            username.take(1).uppercase().ifBlank { "K" },
            style = if (size >= 56.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleSmall,
        )
    }
}
