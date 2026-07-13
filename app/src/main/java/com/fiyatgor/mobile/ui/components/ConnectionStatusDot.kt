package com.fiyatgor.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fiyatgor.mobile.ui.theme.StatusError
import com.fiyatgor.mobile.ui.theme.StatusOk
import com.fiyatgor.mobile.ui.theme.StatusWarn

enum class ConnectionStatus { GREEN, ORANGE, RED }

fun ConnectionStatus.toColor(): Color = when (this) {
    ConnectionStatus.GREEN -> StatusOk
    ConnectionStatus.ORANGE -> StatusWarn
    ConnectionStatus.RED -> StatusError
}

@Composable
fun ConnectionStatusDot(status: ConnectionStatus, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(status.toColor()),
    )
}
