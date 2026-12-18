package com.refassistant.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Picker
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.rememberPickerState

/**
 * Set an exact fee with spinner pickers for dollars and cents. Anything above [maxCents] is
 * rejected (✓ disabled).
 */
@Composable
fun FeeEditDialog(
    title: String,
    initialCents: Int,
    maxCents: Int,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val maxDollars = maxCents / 100
    val dollarState = rememberPickerState(maxDollars + 1, (initialCents / 100).coerceAtMost(maxDollars), false)
    val centState = rememberPickerState(100, initialCents % 100, true)
    val cents = dollarState.selectedOption * 100 + centState.selectedOption
    val valid = cents <= maxCents

    BackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.caption1,
                color = Color.Gray
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$", style = MaterialTheme.typography.display3, color = Color.White)
                Picker(
                    state = dollarState,
                    contentDescription = "Dollars",
                    modifier = Modifier.size(width = 64.dp, height = 76.dp)
                ) { i ->
                    Text(
                        "$i",
                        style = MaterialTheme.typography.display3,
                        color = if (valid) Color.White else Color.Red
                    )
                }
                Text(".", style = MaterialTheme.typography.display3, color = Color.White)
                Picker(
                    state = centState,
                    contentDescription = "Cents",
                    modifier = Modifier.size(width = 52.dp, height = 76.dp)
                ) { i ->
                    Text(
                        "%02d".format(i),
                        style = MaterialTheme.typography.display3,
                        color = if (valid) Color.White else Color.Red
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.size(40.dp),
                    colors = ButtonDefaults.secondaryButtonColors(),
                    shape = CircleShape
                ) {
                    Text("✕", style = MaterialTheme.typography.title3, color = Color.White)
                }
                Spacer(Modifier.width(20.dp))
                Button(
                    onClick = { onSave(cents) },
                    enabled = valid,
                    modifier = Modifier.size(40.dp),
                    colors = ButtonDefaults.primaryButtonColors(),
                    shape = CircleShape
                ) {
                    Text("✓", style = MaterialTheme.typography.title3)
                }
            }
        }
    }
}
