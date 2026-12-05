package com.kesepain.kemoapp.ui.screens.connect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.local.AccountConfig
import com.kesepain.kemoapp.data.remote.bridgeBaseUrl
import com.kesepain.kemoapp.data.remote.bridgePeerId
import com.kesepain.kemoapp.data.remote.canUpdateBinding
import com.kesepain.kemoapp.ui.components.LoadingButton
import com.kesepain.kemoapp.ui.components.LoadingFilledTonalButton
import com.kesepain.kemoapp.ui.components.LoadingOutlinedButton
import com.kesepain.kemoapp.ui.components.RefreshButton

@Composable
fun ConnectScreen(
    current: AccountConfig?,
    busy: Boolean,
    error: String,
    onConnect: (String, String, String, String) -> Unit,
    onExit: () -> Unit,
    exitLabel: Int = R.string.enter_app_directly,
    onRename: ((String) -> Unit)? = null,
    onCheck: suspend (String, String, String) -> Int,
) {
    var displayName by remember(current) { mutableStateOf(current?.label.orEmpty()) }
    var baseUrl by remember(current?.id) { mutableStateOf(current?.baseUrl.orEmpty()) }
    var peerId by remember(current?.id) { mutableStateOf(current?.peerId.orEmpty()) }
    var connectionKey by remember(current?.id) { mutableStateOf("") }
    val keepsAccount = remember(current, baseUrl, peerId) {
        current != null && runCatching { current.canUpdateBinding(bridgeBaseUrl(baseUrl), bridgePeerId(peerId)) }
            .getOrDefault(false)
    }
    val scope = rememberCoroutineScope()
    var checking by remember(current?.id) { mutableStateOf(false) }
    var checkResult by remember(current?.id, baseUrl, peerId, connectionKey) { mutableStateOf<Int?>(null) }
    val editable = !busy && !checking
    val canKeepKey = current?.peerId?.isNotBlank() == true && keepsAccount

    val ready = baseUrl.isNotBlank() && peerId.isNotBlank() && (canKeepKey || connectionKey.isNotBlank())
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(stringResource(R.string.connect_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.connect_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Field(displayName, { displayName = it }, R.string.account_name, editable)
            if (current != null && onRename != null) {
                LoadingOutlinedButton(
                    onClick = { onRename(displayName) },
                    enabled = editable && displayName.isNotBlank() && displayName.trim() != current.label,
                    modifier = Modifier.fillMaxWidth().height(48.dp).padding(bottom = 10.dp),
                    shape = RoundedCornerShape(18.dp),
                ) { Text(stringResource(R.string.save_account_name)) }
            }
            Field(baseUrl, { baseUrl = it }, R.string.server_url, editable, KeyboardType.Uri)
            Field(peerId, { peerId = it }, R.string.mobile_binding_uuid, editable, KeyboardType.Ascii)
            Field(
                connectionKey, { connectionKey = it }, R.string.bridge_connection_key, editable, KeyboardType.Password,
                hint = if (canKeepKey) R.string.bridge_keep_connection_key else null,
            )
            val details = when {
                current == null -> null
                current.peerId.isBlank() && peerId.isBlank() -> stringResource(R.string.bridge_binding_upgrade_hint)
                !keepsAccount && peerId.isNotBlank() -> stringResource(R.string.bridge_new_binding_hint)
                current.peerId.isNotBlank() -> stringResource(R.string.bridge_bound_user, current.boundUser)
                else -> null
            }
            if (details != null) Text(
                details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            if (error.isNotBlank()) Text(
                error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            val result = checkResult
            if (result != null) Text(
                stringResource(result),
                style = MaterialTheme.typography.bodySmall,
                color = if (result == R.string.connection_check_success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            RefreshButton(
                onClick = {
                    checking = true
                    checkResult = null
                    scope.launch {
                        try {
                            checkResult = onCheck(baseUrl, peerId, connectionKey)
                        } finally {
                            checking = false
                        }
                    }
                },
                enabled = ready && !busy,
                loading = checking,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                label = R.string.connection_check,
            )
            Spacer(Modifier.height(10.dp))
            LoadingButton(
                onClick = { onConnect(displayName, baseUrl, peerId, connectionKey) },
                enabled = ready && !checking,
                loading = busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text(stringResource(if (busy) R.string.connecting else R.string.connect)) }
            Spacer(Modifier.height(10.dp))
            LoadingFilledTonalButton(
                onClick = onExit,
                enabled = editable,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text(stringResource(exitLabel)) }
        }
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: Int,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    hint: Int? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        supportingText = if (hint == null) null else { { Text(stringResource(hint)) } },
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(20.dp),
        visualTransformation = if (keyboardType == KeyboardType.Password) PasswordVisualTransformation() else VisualTransformation.None,
    )
}
