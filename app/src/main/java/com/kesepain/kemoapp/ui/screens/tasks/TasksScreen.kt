package com.kesepain.kemoapp.ui.screens.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.CronTaskCard
import com.kesepain.kemoapp.ui.components.IllustratedEmptyState
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.PlanCard
import com.kesepain.kemoapp.ui.components.PlanStepUi
import com.kesepain.kemoapp.ui.components.RefreshButton
import com.kesepain.kemoapp.ui.components.ScheduledTask
import com.kesepain.kemoapp.ui.components.SectionHeader
import com.kesepain.kemoapp.ui.components.TabletDetail
import com.kesepain.kemoapp.ui.components.pretty
import com.kesepain.kemoapp.ui.components.records
import com.kesepain.kemoapp.ui.components.JsonRecord
import com.kesepain.kemoapp.ui.theme.LocalKemoDesign
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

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
    onPausePlan: ((String) -> Unit)? = null,
    detail: TabletDetail? = null,
    onDetail: ((TabletDetail) -> Unit)? = null,
    headerInToolbar: Boolean = false,
    sectionCard: (@Composable () -> Unit)? = null,
) {
    val plans = tasks.records("plans", "task_plans", "items").filter { it.text("plan_id", "id").isNotBlank() }
    val cronItems = cron.records("cron_tasks").mapNotNull(ScheduledTask::fromSummary).distinctBy(ScheduledTask::id)
    val listState = rememberLazyListState()
    if (detail != null) {
        val plan = plans.firstOrNull { "plan:${it.text("plan_id", "id")}" == detail.key }
        val task = cronItems.firstOrNull { "cron:${it.id}" == detail.key }
        when {
            plan != null -> PlanItem(plan, pendingKeys, onPausePlan, inPane = true)
            task != null -> CronTaskCard(task, readCron, canRefresh, inPane = true)
            else -> IllustratedEmptyState(stringResource(R.string.reference_read_failed))
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (sectionCard != null) item { sectionCard() }
        if (!headerInToolbar) item {
            SectionHeader(
                stringResource(if (showPlans) R.string.tasks_title else R.string.cron_title),
                glyph = if (showPlans) KemoGlyph.TaskPlan else KemoGlyph.Cron,
            ) {
                if (canRefresh) RefreshButton(onClick = onRefresh, loading = ("refresh:tasks" in pendingKeys || !showPlans && "refresh:cron" in pendingKeys))
            }
        }
        if (showPlans && plans.isEmpty()) item {
            IllustratedEmptyState(stringResource(if (LocalKemoDesign.current && tasks == null) R.string.phone_data_waiting else R.string.no_tasks))
        }
        if (showPlans) items(plans, key = { "plan:${it.text("plan_id", "id")}" }) { plan ->
            PlanItem(plan, pendingKeys, onPausePlan, onDetail)
        }

        if (showPlans && showScheduled) item { SectionHeader(stringResource(R.string.cron_title), glyph = KemoGlyph.Cron) }
        if (showScheduled && cronIssue != null) item {
            Text(stringResource(cronIssue))
        } else if (showScheduled && cronItems.isEmpty()) item {
            IllustratedEmptyState(stringResource(if (cron == null) R.string.phone_data_waiting else R.string.no_scheduled_tasks))
        }
        if (showScheduled) items(cronItems, key = { "cron:${it.id}" }) { item ->
            CronTaskCard(
                item, readCron = readCron, available = canRefresh,
                onOpenDetails = onDetail?.let { show -> { show(TabletDetail("cron:${item.id}", item.title)) } },
            )
        }
    }
}

@Composable
private fun PlanItem(
    plan: JsonRecord,
    pendingKeys: Set<String>,
    onPausePlan: ((String) -> Unit)?,
    onDetail: ((TabletDetail) -> Unit)? = null,
    inPane: Boolean = false,
) {
    val steps = plan.children("steps", "items").map { step ->
        PlanStepUi(
            step.text("title", "name", "description"),
            step.boolean("done", "completed") == true || step.text("status") in setOf("done", "completed"),
            description = step.text("description", "detail", "summary"),
            reference = step.element("reference", "references", "source")?.pretty().orEmpty(),
        )
    }
    val percent = (plan.element("progress") as? JsonObject)?.let(::JsonRecord)?.number("percent")
    val progress = percent?.let { (it / 100.0).toFloat() }
        ?: plan.number("progress", "percent", "completion")?.let { if (it > 1.0) (it / 100.0).toFloat() else it.toFloat() }
    val id = plan.text("plan_id", "id")
    val status = plan.text("status", "state")
    PlanCard(
        id = id,
        title = plan.text("title", "name"),
        status = status,
        progress = progress,
        steps = steps,
        description = plan.text("description", "summary", "objective"),
        reference = plan.element("reference", "references", "source", "context")?.pretty().orEmpty(),
        pause = if (onPausePlan != null && status in setOf("approved", "running")) {
            { onPausePlan(id) }
        } else null,
        pausing = "task:$id:pause" in pendingKeys,
        onOpenDetails = onDetail?.let { show ->
            { show(TabletDetail("plan:$id", plan.text("title", "name").ifBlank { id })) }
        },
        inPane = inPane,
    )
}
