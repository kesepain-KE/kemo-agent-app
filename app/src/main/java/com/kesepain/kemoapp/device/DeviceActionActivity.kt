package com.kesepain.kemoapp.device

import android.os.Bundle
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.theme.KemoTheme
import com.kesepain.kemoapp.ui.theme.KemoTone

class DeviceActionActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val command = DeviceActionStore.getPending(this, intent.getStringExtra(EXTRA_COMMAND_ID).orEmpty())
        if (command == null) {
            finish()
            return
        }
        val tablet = resources.configuration.smallestScreenWidthDp >= 600
        val cancel = { finishCommand(command, DeviceActionResult("cancelled")) }
        val confirm = { finishCommand(command, DeviceActionExecutor.execute(this, command)) }
        val title = DeviceActionExecutor.title(this, command.action)
        val summary = DeviceActionExecutor.summary(this, command)
        if (tablet) {
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.setDimAmount(.32f)
            window.setGravity(Gravity.CENTER)
            setFinishOnTouchOutside(false)
        }
        setContent {
            KemoTheme(
                KemoTone.Purple, darkTheme = tablet && isSystemInDarkTheme(),
                dynamicColor = !tablet, tabletDesign = tablet,
            ) {
                if (tablet) {
                    BackHandler(onBack = cancel)
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(title, style = MaterialTheme.typography.titleLarge)
                            Text(
                                summary, style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = cancel, modifier = Modifier.heightIn(min = 48.dp)) { Text(getString(R.string.cancel)) }
                                TextButton(onClick = confirm, modifier = Modifier.heightIn(min = 48.dp)) { Text(getString(R.string.device_action_continue)) }
                            }
                        }
                    }
                } else {
                    AlertDialog(
                        onDismissRequest = cancel,
                        title = { Text(title) },
                        text = { Text(summary) },
                        dismissButton = { TextButton(onClick = cancel) { Text(getString(R.string.cancel)) } },
                        confirmButton = { TextButton(onClick = confirm) { Text(getString(R.string.device_action_continue)) } },
                    )
                }
            }
        }
        if (tablet) window.setLayout(
            (360 * resources.displayMetrics.density).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
        )
    }

    private fun finishCommand(command: DeviceActionCommand, result: DeviceActionResult) {
        if (DeviceActionStore.isProcessed(this, command.commandId)) {
            finish()
            return
        }
        DeviceActionStore.markProcessed(this, command.commandId)
        DeviceActionStore.removePending(this, command.commandId)
        DeviceActionReporter.report(this, command, result)
        finish()
    }

    companion object { const val EXTRA_COMMAND_ID = "device_command_id" }
}
