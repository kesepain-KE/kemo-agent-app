package com.kesepain.kemoapp.ui.screens.modules

import com.kesepain.kemoapp.ui.components.JsonRecord
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

internal data class ModuleReference(
    val key: String,
    val name: String,
    val description: String,
    val updatedAt: String,
    val markdown: String,
    val health: String,
    val registered: Int?,
    val injectedItems: Int?,
    val interval: Long?,
) {
    val injected: Boolean get() = markdown.isNotBlank()
}

internal fun expansionReferences(value: JsonElement?): List<ModuleReference> =
    value.directArray("expands").flatMap { group ->
        val scope = JsonRecord(group).text("scope")
        group.directArray("items").mapNotNull { JsonRecord(it).toReference(scope) }
    }.distinctBy(ModuleReference::key)

internal fun perceptionReferences(value: JsonElement?): List<ModuleReference> =
    value.directArray("sources").mapNotNull { JsonRecord(it).toReference("sense") }
        .distinctBy(ModuleReference::key)

private fun JsonElement?.directArray(key: String): List<JsonObject> =
    ((this as? JsonObject)?.get(key) as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

private fun JsonRecord.toReference(scope: String): ModuleReference? {
    val id = text("id", "name").takeIf(String::isNotBlank) ?: return null
    return ModuleReference(
        key = "$scope:$id",
        name = text("display_name", "name").ifBlank { id },
        description = text("description"),
        updatedAt = text("updated_at").takeUnless { it.isBlank() || it == "0" } ?: text("recent_update"),
        markdown = text("data"),
        health = text("health"),
        registered = number("registered_items")?.toInt(),
        injectedItems = number("injected_items")?.toInt(),
        interval = number("update_interval_seconds")?.toLong()?.takeIf { it > 0 },
    )
}
