package com.kesepain.kemoapp.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R

@Composable
fun LoadingButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    shape: Shape = ButtonDefaults.shape,
    content: @Composable RowScope.() -> Unit,
) {
    Button(onClick = onClick, modifier = modifier.sizeIn(minHeight = 48.dp), enabled = enabled && !loading, shape = shape) {
        LoadingButtonContent(loading, content)
    }
}

@Composable
fun LoadingOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    shape: Shape = ButtonDefaults.shape,
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(onClick = onClick, modifier = modifier.sizeIn(minHeight = 48.dp), enabled = enabled && !loading, shape = shape) {
        LoadingButtonContent(loading, content)
    }
}

@Composable
fun LoadingFilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    shape: Shape = ButtonDefaults.shape,
    content: @Composable RowScope.() -> Unit,
) {
    FilledTonalButton(onClick = onClick, modifier = modifier.sizeIn(minHeight = 48.dp), enabled = enabled && !loading, shape = shape) {
        LoadingButtonContent(loading, content)
    }
}

@Composable
internal fun RefreshButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    enabled: Boolean = true,
    @StringRes label: Int = R.string.refresh,
) {
    LoadingOutlinedButton(onClick, modifier, enabled, loading) {
        if (!loading) {
            KemoIcon(KemoGlyph.Refresh, null, Modifier.size(18.dp), enabled = enabled)
            Spacer(Modifier.width(6.dp))
        }
        Text(stringResource(label))
    }
}

@Composable
private fun RowScope.LoadingButtonContent(
    loading: Boolean,
    content: @Composable RowScope.() -> Unit,
) {
    if (loading) {
        CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            color = LocalContentColor.current,
            strokeWidth = 2.dp,
        )
        Spacer(Modifier.width(8.dp))
    }
    content()
}

