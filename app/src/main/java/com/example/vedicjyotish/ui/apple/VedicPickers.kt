package com.example.vedicjyotish.ui.apple

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Shared birth date/time pickers. Replaces hand-typed "DD/MM/YYYY" and
 * "HH:MM" text fields — removing the most common data-entry errors.
 */

/** "DD/MM/YYYY" -> UTC epoch millis (Material3 DatePicker works in UTC). */
fun parseDdMmYyyyToUtcMillis(s: String): Long? {
    val parts = s.trim().split("/")
    if (parts.size != 3) return null
    val d = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val y = parts[2].toIntOrNull() ?: return null
    if (y !in 1800..2200 || m !in 1..12 || d !in 1..31) return null
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.clear()
    cal.set(y, m - 1, d)
    return cal.timeInMillis
}

fun utcMillisToDdMmYyyy(millis: Long): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.timeInMillis = millis
    return String.format(
        Locale.US, "%02d/%02d/%04d",
        cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR)
    )
}

fun parseHhMm(s: String): Pair<Int, Int> {
    val parts = s.trim().split(":")
    val h = (parts.getOrNull(0)?.toIntOrNull() ?: 10).coerceIn(0, 23)
    val m = (parts.getOrNull(1)?.toIntOrNull() ?: 30).coerceIn(0, 59)
    return h to m
}

/**
 * Outlined-looking clickable row that mimics a TextField but opens a picker.
 */
@Composable
fun PickerFieldRow(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
            )
        }
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Material3 date picker wrapper: rounds back to the app's "DD/MM/YYYY" format.
 * [initial] is the current value; [onConfirm] receives the newly picked value.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VedicDatePickerDialog(
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = parseDdMmYyyyToUtcMillis(initial)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { onConfirm(utcMillisToDdMmYyyy(it)) }
                    onDismiss()
                }
            ) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        DatePicker(state = state)
    }
}

/** Material3 24h time picker wrapper returning "HH:MM". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VedicTimePickerDialog(
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val (initH, initM) = remember(initial) { parseHhMm(initial) }
    val state = rememberTimePickerState(
        initialHour = initH,
        initialMinute = initM,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Birth Time") },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(String.format(Locale.US, "%02d:%02d", state.hour, state.minute))
                    onDismiss()
                }
            ) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/** Convenience pair of picker fields for birth date + time. */
@Composable
fun BirthDateTimeFields(
    date: String,
    time: String,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit
) {
    PickerFieldRow(label = "Birth Date", value = date, icon = Icons.Rounded.Event, onClick = onDateClick)
    PickerFieldRow(label = "Birth Time (24h)", value = time, icon = Icons.Rounded.Schedule, onClick = onTimeClick)
}
