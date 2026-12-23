package com.gerwinkuijntjes.hours.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerwinkuijntjes.hours.R
import com.gerwinkuijntjes.hours.data.Vacation
import com.gerwinkuijntjes.hours.data.toLocalDate
import com.gerwinkuijntjes.hours.ui.currentLocale
import com.gerwinkuijntjes.hours.ui.dateRangeText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Picks the first and last day off, for a new vacation or an [existing] one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VacationDialog(
    existing: Vacation?,
    onDismiss: () -> Unit,
    onSave: (LocalDate, LocalDate) -> Unit,
    onDelete: () -> Unit
) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = existing?.start?.toLocalDate()?.toPickerMillis(),
        initialSelectedEndDateMillis = existing?.end?.toLocalDate()?.toPickerMillis()
    )
    val start = state.selectedStartDateMillis?.toPickedDate()
    // One tap is a single day off.
    val end = state.selectedEndDateMillis?.toPickedDate() ?: start

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = start != null,
                onClick = { if (start != null && end != null) onSave(start, end) }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            if (existing != null) {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    ) {
        DateRangePicker(
            state = state,
            title = {
                Text(
                    stringResource(R.string.vacation_section),
                    modifier = Modifier.padding(start = 24.dp, top = 20.dp)
                )
            },
            headline = {
                // The built-in headline sets two dates side by side and wraps them.
                Text(
                    text = if (start != null && end != null) {
                        dateRangeText(start, end, currentLocale())
                    } else {
                        stringResource(R.string.vacation_pick)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 24.dp, bottom = 12.dp)
                )
            },
            showModeToggle = false,
            modifier = Modifier.weight(1f)
        )
    }
}

/** The picker works in UTC midnights, whatever zone the phone is in. */
private fun LocalDate.toPickerMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toPickedDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
