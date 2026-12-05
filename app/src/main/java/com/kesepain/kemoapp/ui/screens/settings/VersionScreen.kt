package com.kesepain.kemoapp.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.records
import com.kesepain.kemoapp.ui.components.JsonRecord
import com.kesepain.kemoapp.ui.components.LoadingOutlinedButton
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Composable
internal fun VersionScreen(value: JsonElement?, issue: Int?, loading: Boolean, onRefresh: () -> Unit) {
    val root = (value as? JsonObject)?.let(::JsonRecord)
    val name = root?.text("name").orEmpty().ifBlank { "kemo-agent" }
    val mainVersion = root?.text("version").orEmpty()
    val compatibility = (root?.element("compatibility") as? JsonObject)?.let(::JsonRecord)
    val adapter = compatibility?.text("kemo-adapter-api").orEmpty()
    val components = value.records("components").filter { it.text("id").isNotBlank() }.distinctBy { it.text("id") }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(
                Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Image(
                    painterResource(R.drawable.kemo_brand_internal), contentDescription = null,
                    modifier = Modifier.size(96.dp), contentScale = ContentScale.Fit,
                )
                Text(name, style = MaterialTheme.typography.headlineSmall)
                if (mainVersion.isNotBlank()) Text(mainVersion, style = MaterialTheme.typography.titleLarge)
                LoadingOutlinedButton(onClick = onRefresh, loading = loading) { Text(stringResource(R.string.refresh)) }
            }
        }
        if (loading && value == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (issue != null) item { Text(stringResource(issue), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (!loading && value != null && mainVersion.isBlank() && components.isEmpty() && adapter.isBlank()) {
            item { Text(stringResource(R.string.framework_version_empty)) }
        }
        items(components, key = { it.text("id") }) { component ->
            val id = component.text("id")
            val label = when (id) {
                "core" -> R.string.core_version
                "web" -> R.string.web_version
                "agents" -> R.string.agent_version
                "plugins" -> R.string.tools_version
                else -> null
            }
            VersionCard(label?.let { stringResource(it) } ?: id, component.text("version"), component.text("description"))
        }
        if (adapter.isNotBlank()) item {
            VersionCard(stringResource(R.string.framework_adapter_version), adapter)
        }
    }
}

@Composable
private fun VersionCard(name: String, version: String, description: String = "") {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(version.ifBlank { stringResource(R.string.framework_version_empty) }, style = MaterialTheme.typography.titleMedium)
            if (description.isNotBlank()) Text(description, style = MaterialTheme.typography.bodySmall)
        }
    }
}
