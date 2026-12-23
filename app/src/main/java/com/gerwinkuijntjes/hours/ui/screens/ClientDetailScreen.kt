package com.gerwinkuijntjes.hours.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gerwinkuijntjes.hours.HoursViewModel
import com.gerwinkuijntjes.hours.R
import com.gerwinkuijntjes.hours.data.Client
import com.gerwinkuijntjes.hours.data.mondayOfWeek
import com.gerwinkuijntjes.hours.ui.components.ClientDot
import com.gerwinkuijntjes.hours.ui.components.SectionHeader
import com.gerwinkuijntjes.hours.ui.components.onFocusLost
import com.gerwinkuijntjes.hours.ui.currentLocale
import com.gerwinkuijntjes.hours.ui.formatHours
import com.gerwinkuijntjes.hours.ui.parseNumber
import com.gerwinkuijntjes.hours.ui.weekRangeText
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientDetailScreen(
    viewModel: HoursViewModel,
    clientId: String,
    onBack: () -> Unit
) {
    val locale = currentLocale()
    val clientFlow = remember(clientId) { viewModel.clientFlowById(clientId) }
    val client by clientFlow.collectAsState()
    val counts by viewModel.visitCounts.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }

    val current = client
    if (current == null) {
        // The client was deleted from under us; nothing left to show.
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(current.name) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    val hasVisits = (counts[current.id] ?: 0) > 0
                    when {
                        current.archived -> TextButton(
                            onClick = { viewModel.unarchiveClient(current) }
                        ) { Text(stringResource(R.string.unarchive)) }

                        hasVisits -> IconButton(onClick = { confirmDelete = true }) {
                            Icon(
                                Icons.Default.Archive,
                                contentDescription = stringResource(R.string.archive)
                            )
                        }

                        else -> IconButton(onClick = { confirmDelete = true }) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClientDot(current.color, size = 13)
                Spacer(Modifier.padding(horizontal = 6.dp))
                Text(
                    text = pluralStringResource(R.plurals.visits_recorded, counts[current.id] ?: 0, counts[current.id] ?: 0),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))

            TextSetting(
                label = stringResource(R.string.client_name),
                value = current.name,
                onCommit = { if (it.isNotBlank()) viewModel.updateClient(current.copy(name = it.trim())) }
            )
            NumberSetting(
                label = stringResource(R.string.client_rate),
                value = formatHours(current.rate, locale),
                onCommit = { viewModel.updateClient(current.copy(rate = it)) }
            )
            NumberSetting(
                label = stringResource(R.string.client_default_hours),
                value = formatHours(current.defaultHours, locale),
                onCommit = { viewModel.updateClient(current.copy(defaultHours = it)) }
            )
            NumberSetting(
                label = stringResource(R.string.client_extra),
                value = formatHours(current.extra, locale),
                onCommit = { viewModel.updateClient(current.copy(extra = it)) }
            )

            SectionHeader(stringResource(R.string.client_fixed_days))

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DayOfWeek.entries.forEach { day ->
                    val selected = day in current.days
                    val shape = RoundedCornerShape(10.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface,
                                shape
                            )
                            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                            .clickable { viewModel.toggleClientDay(current, day) }
                    ) {
                        Text(
                            text = day.getDisplayName(TextStyle.SHORT, locale).take(2),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            WeekRhythm(
                client = current,
                locale = locale,
                onChange = { interval, week -> viewModel.setWeekRhythm(current, interval, week) }
            )

            Text(
                text = stringResource(R.string.rate_change_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp, bottom = 32.dp)
            )
        }
    }

    if (confirmDelete) {
        val count = counts[current.id] ?: 0
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = {
                Text(
                    stringResource(
                        if (count > 0) R.string.archive_client_title
                        else R.string.delete_client_title,
                        current.name
                    )
                )
            },
            text = {
                Text(
                    if (count > 0) stringResource(R.string.archive_client_message)
                    else stringResource(R.string.delete_client_message_empty)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.removeClient(current)
                    onBack()
                }) {
                    if (count > 0) Text(stringResource(R.string.archive))
                    else Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/**
 * Every how many weeks, and which week is the next one. That week is named by its
 * dates: a week number means nothing to somebody without a week calendar.
 */
@Composable
private fun WeekRhythm(client: Client, locale: Locale, onChange: (Int, LocalDate) -> Unit) {
    val interval = client.weekInterval
    val thisWeek = LocalDate.now().mondayOfWeek()
    val nextVisit = client.nextWeekFrom(thisWeek)

    Spacer(Modifier.height(12.dp))
    StepRow(
        label = stringResource(R.string.repeat_label),
        value = pluralStringResource(R.plurals.every_weeks, interval, interval),
        lessDescription = stringResource(R.string.weeks_less),
        moreDescription = stringResource(R.string.weeks_more),
        lessIcon = Icons.Default.Remove,
        moreIcon = Icons.Default.Add,
        onLess = { onChange(interval - 1, nextVisit) }.takeIf { interval > 1 },
        onMore = { onChange(interval + 1, nextVisit) }.takeIf { interval < MAX_WEEK_INTERVAL }
    )

    if (interval > 1) {
        // Only the weeks up to one full round are a real choice; after that the
        // same rhythm starts over.
        val lastChoice = thisWeek.plusWeeks(interval - 1L)
        StepRow(
            label = stringResource(R.string.next_visit_week),
            value = weekRangeText(nextVisit, locale, short = true),
            lessDescription = stringResource(R.string.previous_week),
            moreDescription = stringResource(R.string.next_week),
            lessIcon = Icons.Default.ChevronLeft,
            moreIcon = Icons.Default.ChevronRight,
            onLess = { onChange(interval, nextVisit.minusWeeks(1)) }.takeIf { nextVisit > thisWeek },
            onMore = { onChange(interval, nextVisit.plusWeeks(1)) }.takeIf { nextVisit < lastChoice }
        )
    }
}

private const val MAX_WEEK_INTERVAL = 52

/** A label with a value between two buttons. A null action disables its button. */
@Composable
private fun StepRow(
    label: String,
    value: String,
    lessDescription: String,
    moreDescription: String,
    lessIcon: ImageVector,
    moreIcon: ImageVector,
    onLess: (() -> Unit)?,
    onMore: (() -> Unit)?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(text = value, style = MaterialTheme.typography.titleMedium)
        }
        FilledTonalIconButton(onClick = { onLess?.invoke() }, enabled = onLess != null) {
            Icon(lessIcon, contentDescription = lessDescription)
        }
        FilledTonalIconButton(onClick = { onMore?.invoke() }, enabled = onMore != null) {
            Icon(moreIcon, contentDescription = moreDescription)
        }
    }
}

/**
 * Settings fields keep their own draft text and only report upward when focus
 * leaves, so a half-typed "13," is never parsed and written back as 13.
 */
@Composable
private fun TextSetting(label: String, value: String, onCommit: (String) -> Unit) {
    var draft by remember(value) { mutableStateOf(value) }
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(11.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .onFocusLost { if (draft != value) onCommit(draft) }
    )
}

@Composable
private fun NumberSetting(label: String, value: String, onCommit: (Double) -> Unit) {
    var draft by remember(value) { mutableStateOf(value) }
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(11.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .onFocusLost { if (draft != value) parseNumber(draft)?.let(onCommit) }
    )
}
