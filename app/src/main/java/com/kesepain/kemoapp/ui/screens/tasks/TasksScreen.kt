package com.kesepain.kemoapp.ui.screens.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.CronTaskCard
import com.kesepain.kemoapp.ui.components.IllustratedEmptyState
import com.kesepain.kemoapp.ui.components.LoadingOutlinedButton
import com.kesepain.kemoapp.ui.components.PlanCard
import com.kesepain.kemoapp.ui.components.PlanStepUi
import com.kesepain.kemoapp.ui.components.ScheduledTask
import com.kesepain.kemoapp.ui.components.SectionHeader
import com.kesepain.kemoapp.ui.components.pretty
import com.kesepain.kemoapp.ui.components.records
import com.kesepain.kemoapp.ui.theme.LocalPhoneDesign
import kotlinx.serialization.json.JsonElement

@Composable
internal fun TasksScreen(
    tasks: JsonElement?,
    cron: JsonElement?,
    pendingKeys: Set<String>,
    onRefresh: () -> Unit,
    readCron: suspend (String) -> JsonElement,
    showPlans: Boolean = true,
    showScheduled: Boolean = true,
    canRefresh: Boolean = true,
    cronIssue: Int? = null,
    sectionCard: (@Composable () -> Unit)? = null,
) {
    val plans = tasks.records("plans", "task_plans", "items").filter { it.text("plan_id", "id").isNotBlank() }
    val cronItems = cron.records("cron_tasks").mapNotNull(ScheduledTask::fromSummary).distinctBy(ScheduledTask::id)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (sectionCard != null) item { sectionCard() }
        item {
            SectionHeader(stringResource(if (showPlans) R.string.tasks_title else R.string.cron_title)) {
                if (canRefresh) LoadingOutlinedButton(onClick = onRefresh, loading = ("refresh:tasks" in pendingKeys || !showPlans && "refresh:cron" in pendingKeys)) { Text(stringResource(R.string.refresh)) }
            }
        }
        if (showPlans && plans.isEmpty()) item {
            IllustratedEmptyState(stringResource(if (LocalPhoneDesign.current && tasks == null) R.string.phone_data_waiting else R.string.no_tasks))
        }
        if (showPlans) items(plans, key = { "plan:${it.text("plan_id", "id")}" }) { plan ->
            val steps = plan.children("steps", "items").map { step ->
                PlanStepUi(
                    step.text("title", "name", "description"),
                    step.boolean("done", "completed") == true || step.text("status") in setOf("done", "completed"),
                    description = step.text("description", "detail", "summary"),
                    reference = step.element("reference", "references", "source")?.pretty().orEmpty(),
                )
            }
            val rawProgress = plan.number("progress", "percent", "completion")
            val progress = rawProgress?.let { if (it > 1.0) (it / 100.0).toFloat() else it.toFloat() }
            PlanCard(
                id = plan.text("plan_id", "id"),
                title = plan.text("title", "name"),
                status = plan.text("status", "state"),
                progress = progress,
                steps = steps,
                description = plan.text("description", "summary", "objective"),
                reference = plan.element("reference", "references", "source", "context")?.pretty().orEmpty(),
            )
        }

        if (showPlans && showScheduled) item { SectionHeader(stringResource(R.string.cron_title)) }
        if (showScheduled && cronIssue != null) item {
            Text(stringResource(cronIssue))
        } else if (showScheduled && cronItems.isEmpty()) item {
            IllustratedEmptyState(stringResource(if (cron == null) R.string.phone_data_waiting else R.string.no_scheduled_tasks))
        }
        if (showScheduled) items(cronItems, key = { "cron:${it.id}" }) { item ->
            CronTaskCard(item, readCron = readCron, available = canRefresh)
        }
    }
}
