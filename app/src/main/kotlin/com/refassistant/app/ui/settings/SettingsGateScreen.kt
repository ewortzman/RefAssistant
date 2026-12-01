package com.refassistant.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Icon
import com.refassistant.app.R
import com.refassistant.app.ui.common.ConfirmDialog

/** Settings page: gear (open settings) on the left, exit (close the app) on the right. */
@Composable
fun SettingsGateScreen(
    onOpen: () -> Unit,
    onExit: () -> Unit,
    isAmbient: Boolean = false
) {
    var showExitConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GateButton(
                iconRes = R.drawable.ic_cog,
                description = "Settings",
                onClick = onOpen,
                isAmbient = isAmbient
            )
            GateButton(
                iconRes = R.drawable.ic_exit,
                description = "Exit",
                onClick = { showExitConfirm = true },
                isAmbient = isAmbient
            )
        }

        if (!isAmbient && showExitConfirm) {
            ConfirmDialog(
                message = "Exit app? Running clocks stop.",
                onConfirm = {
                    showExitConfirm = false
                    onExit()
                },
                onDismiss = { showExitConfirm = false }
            )
        }
    }
}

@Composable
private fun GateButton(
    iconRes: Int,
    description: String,
    onClick: () -> Unit,
    isAmbient: Boolean
) {
    if (!isAmbient) {
        Button(
            onClick = onClick,
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            colors = ButtonDefaults.secondaryButtonColors()
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = description,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    } else {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = description,
            tint = Color.DarkGray,
            modifier = Modifier.size(24.dp)
        )
    }
}
