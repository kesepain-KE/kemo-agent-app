package com.kesepain.kemoapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.remote.BridgeHttpException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.time.DayOfWeek
import java.time.format.TextStyle

internal data class ScheduledTask(
    val id: String,
    val title: String,
    val type: String,
    val status: String,
    val nextRun: String,
    val lastRun: String,
    val userDefined: Boolean?,
    val times: List<String>,
    val weekdays: List<Int>,
    val monthDays: List<Int>,
    val intervalSeconds: Long?,
    val startDate: String,
    val endDate: String,
    val runs: String,
    val maxRuns: String,
) {
    companion object {
        fun fromSummary(record: JsonRecord): ScheduledTask? {
            val id = record.text("task_id").takeIf(String::isNotBlank) ?: return null
            return ScheduledTask(
                id, record.text("title").ifBlank { id }, record.text("type"), record.text("status"),
                record.text("next_run_at"), record.text("latest_run_at"), record.boolean("user_defined"),
                record.element("times").stringItems().ifEmpty { listOfNotNull(record.text("time").takeIf(String::isNotBlank)) },
                record.element("weekdays").stringItems().mapNotNull(String::toIntOrNull).filter { it in 1..7 },
                record.element("month_days").stringItems().mapNotNull(String::toIntOrNull).filter { it in 1..31 },
                record.text("interval_seconds").toLongOrNull()?.takeIf { it > 0 },
                record.text("start_date"), record.text("end_date"),
                record.text("successful_runs"), record.text("max_runs").takeUnless { it == "0" }.orEmpty(),
            )
        }
    }
}

internal data class CronAttempt(
    val time: String,
    val status: String,
    val duration: Long?,
    val number: String,
    val error: String,
    val retry: String,
)

internal data class ScheduledTaskContent(
    val system: Boolean,
    val prompt: String,
    val occurrences: List<List<CronAttempt>>? = null,
) {
    companion object {
        fun fromDetail(value: JsonElement, id: String): ScheduledTaskContent {
            val task = ((value as? JsonObject)?.get("cron_task") as? JsonObject)?.let(::JsonRecord)
            require(task?.text("task_id") == id) { "unexpected scheduled task detail" }
            val system = task.boolean("user_defined") == false || task.text("exec_mode") == "system"
            val runs = if (task.element("occurrences") is kotlinx.serialization.json.JsonArray) {
                task.children("occurrences").map { occurrence ->
                    occurrence.children("attempts").map { row ->
                        CronAttempt(row.text("executed_at"), row.text("attempt_status", "status"),
                            row.text("duration_ms").toLongOrNull()?.takeIf { it >= 0 }, row.text("run_attempt"),
                            row.text("failure_code", "failure_category"), row.text("next_retry_at"))
                    }
                }.filter { it.isNotEmpty() }
            } else null
            return ScheduledTaskContent(system, if (system) "" else task.text("prompt"), runs)
        }
    }
}

@Composable
internal fun CronTaskCard(
    task: ScheduledTask,
    readCron: suspend (String) -> JsonElement,
    available: Boolean,
    onOpenDetails: (() -> Unit)? = null,
    inPane: Boolean = false,
) {
    var open by remember(task.id) { mutableStateOf(false) }
    val mobile = com.kesepain.kemoapp.ui.theme.LocalKemoDesign.current && !com.kesepain.kemoapp.ui.theme.LocalTabletDesign.current
    val cadence = scheduleText(task)
    val details: @Composable ColumnScope.() -> Unit = {
        Text(stringResource(R.string.cron_execution_content), style = MaterialTheme.typography.titleSmall)
        CronContent(task, readCron, available)
        HorizontalDivider()
        DetailRow(stringResource(R.string.cron_status)) { StatusChip(task.status) }
        if (cadence.isNotBlank()) DetailRow(stringResource(R.string.cron_schedule)) { Text(cadence) }
        if (task.nextRun.isNotBlank()) DetailRow(stringResource(R.string.cron_next_run)) { Text(formatRunTime(task.nextRun)) }
        if (task.lastRun.isNotBlank()) DetailRow(stringResource(R.string.cron_last_run)) { Text(formatRunTime(task.lastRun)) }
        val dates = listOf(task.startDate, task.endDate).filter(String::isNotBlank)
        if (dates.isNotEmpty()) DetailRow(stringResource(R.string.cron_active_dates)) { Text(dates.joinToString(" — ")) }
        if (task.runs.isNotBlank() || task.maxRuns.isNotBlank()) DetailRow(stringResource(R.string.cron_execution_progress)) {
            Text(listOf(task.runs.ifBlank { "0" }, task.maxRuns).filter(String::isNotBlank).joinToString(" / "))
        }
    }
    if (inPane) {
        TabletDetailContent(details)
        return
    }
    Card(
        onClick = onOpenDetails ?: { open = true },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        border = if (mobile) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        colors = CardDefaults.cardColors(containerColor = if (mobile) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(task.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                StatusChip(task.status)
            }
            if (cadence.isNotBlank()) Text(cadence, style = MaterialTheme.typography.bodyMedium)
            if (task.type != "once" && task.nextRun.isNotBlank()) {
                Text(
                    "${stringResource(R.string.cron_next_run)} · ${formatRunTime(task.nextRun)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (open) DetailBottomSheet(task.title, onDismissRequest = { open = false }, content = details)
}

@Composable
private fun CronContent(task: ScheduledTask, readCron: suspend (String) -> JsonElement, available: Boolean) {
    val mobile = com.kesepain.kemoapp.ui.theme.LocalKemoDesign.current && !com.kesepain.kemoapp.ui.theme.LocalTabletDesign.current
    if (task.userDefined == false) {
        Text(stringResource(R.string.cron_system_content), style = MaterialTheme.typography.bodyMedium)
        if (!mobile || !available) return
    }
    if (!available) {
        Text(stringResource(R.string.reference_read_failed), style = MaterialTheme.typography.bodyMedium)
        return
    }
    var attempt by remember(task.id) { mutableIntStateOf(0) }
    var loaded by remember(task.id) { mutableStateOf<ScheduledTaskContent?>(null) }
    var issue by remember(task.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(task.id, attempt) {
        issue = null
        try {
            loaded = ScheduledTaskContent.fromDetail(readCron(task.id), task.id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            issue = when {
                failure is BridgeHttpException && failure.code == "capability_not_granted" -> R.string.reference_not_exposed
                failure is BridgeHttpException && failure.status == 404 -> R.string.cron_task_missing
                else -> R.string.cron_content_failed
            }
        }
    }
    val content = loaded
    val message = issue
    when {
        content != null && task.userDefined == false -> Unit
        content != null -> when {
            content.system -> Text(stringResource(R.string.cron_system_content), style = MaterialTheme.typography.bodyMedium)
            content.prompt.isBlank() -> Text(stringResource(R.string.cron_empty_content), style = MaterialTheme.typography.bodyMedium)
            else -> SelectionContainer {
                SafeMarkdown(content.prompt, streaming = false, compact = true, modifier = Modifier.fillMaxWidth(), loadRemoteImages = false)
            }
        }
        message != null -> {
            Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
            if (message == R.string.cron_content_failed) TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.retry)) }
        }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.cron_content_loading), style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (mobile) content?.occurrences?.let { runs ->
        HorizontalDivider()
        Text(stringResource(R.string.m_attempts), style = MaterialTheme.typography.titleSmall)
        if (runs.isEmpty()) Text(stringResource(R.string.m_empty), style = MaterialTheme.typography.bodySmall)
        runs.forEachIndexed { index, attempts ->
            if (index != 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            attempts.forEach { run ->
                DetailRow(formatRunTime(run.time).take(19).ifEmpty { "—" }) {
                    StatusChip(run.status.ifBlank { "—" })
                    val details = listOfNotNull(run.number.takeIf(String::isNotBlank)?.let { "#$it" },
                        run.duration?.let { "${it} ms" }, run.error.takeIf(String::isNotBlank))
                    if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
                if (run.retry.isNotEmpty()) DetailRow(stringResource(R.string.cron_next_run)) { Text(formatRunTime(run.retry)) }
            }
        }
    }
}

@Composable
private fun scheduleText(task: ScheduledTask): String {
    val times = task.times.joinToString(" · ")
    return when (task.type) {
        "once" -> formatRunTime(task.nextRun)
        "daily" -> stringResource(R.string.cron_daily_at, times).trim()
        "weekly" -> {
            val locale = LocalConfiguration.current.locales[0]
            val days = task.weekdays.joinToString(" · ") { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, locale) }
            stringResource(R.string.cron_weekly_at, days, times).trim()
        }
        "monthly" -> stringResource(R.string.cron_monthly_at, task.monthDays.joinToString(", "), times).trim()
        "recurring" -> task.intervalSeconds?.let { seconds ->
            if (seconds % 60 == 0L) stringResource(R.string.cron_every_minutes, seconds / 60)
            else stringResource(R.string.cron_every_seconds, seconds)
        }.orEmpty()
        else -> times
    }
}

private fun formatRunTime(value: String): String = value.replace('T', ' ')

@Composable
private fun DetailRow(label: String, value: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) { value() }
    }
}
