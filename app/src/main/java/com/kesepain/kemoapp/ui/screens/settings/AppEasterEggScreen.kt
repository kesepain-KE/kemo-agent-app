package com.kesepain.kemoapp.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R

internal const val APP_EASTER_EGG_ROUTE = "app-easter-egg"

@Composable
internal fun AppEasterEggScreen(onFinish: () -> Unit) {
    var answer by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val selected = answer
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.surface.copy(alpha = 1f),
        contentColor = colors.onSurface,
    ) {
        Box(
            Modifier.fillMaxSize().displayCutoutPadding().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 360.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (selected == null) {
                    Text(
                        stringResource(R.string.app_easter_egg_greeting),
                        style = MaterialTheme.typography.displaySmall,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(R.string.app_easter_egg_question),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        modifier = Modifier.widthIn(max = 256.dp).fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(onClick = { answer = true }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.app_easter_egg_yes))
                        }
                        OutlinedButton(onClick = { answer = false }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.app_easter_egg_no))
                        }
                    }
                } else {
                    Text(
                        stringResource(if (selected) R.string.app_easter_egg_yes_reply else R.string.app_easter_egg_no_reply),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = onFinish, modifier = Modifier.padding(top = 8.dp)) {
                        Text(stringResource(R.string.app_easter_egg_finish))
                    }
                }
            }
        }
    }
}
