package com.gerwinkuijntjes.hours.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gerwinkuijntjes.hours.HoursViewModel
import com.gerwinkuijntjes.hours.R
import com.gerwinkuijntjes.hours.data.Client
import com.gerwinkuijntjes.hours.data.Vacation
import com.gerwinkuijntjes.hours.data.iso
import com.gerwinkuijntjes.hours.data.toLocalDate
import com.gerwinkuijntjes.hours.ui.components.ClientDot
import com.gerwinkuijntjes.hours.ui.components.SectionHeader
import com.gerwinkuijntjes.hours.ui.components.VacationDialog
import com.gerwinkuijntjes.hours.ui.currentLocale
import com.gerwinkuijntjes.hours.ui.dateRangeText
import com.gerwinkuijntjes.hours.ui.formatMoney
import com.gerwinkuijntjes.hours.ui.shortDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: HoursViewModel,
    contentPadding: PaddingValues,
    onOpenClient: (String) -> Unit,
    onOpenBackup: () -> Unit
) {
    val locale = currentLocale()
    val clients by viewModel.clients.collectAsState()
    val counts by viewModel.visitCounts.collectAsState()
    val lastBackup by viewModel.lastBackupMillis.collectAsState()

    val today by viewModel.today.collectAsState()
    val vacations by viewModel.vacations.collectAsState()
    var vacationOpen by remember { mutableStateOf(false) }
    var editedVacation by remember { mutableStateOf<Vacation?>(null) }

    var addingClient by remember { mutableStateOf(false) }

    // A newly added client only has a name; send the user straight to its details
    // so the rate and days can be filled in while they are still thinking about it.
    val newClientId by viewModel.openClientId.collectAsState()
    LaunchedEffect(newClientId) {
        newClientId?.let {
            viewModel.consumeOpenClient()
            onOpenClient(it)
        }
    }
    var confirmErase by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val reminderEnabled by viewModel.reminderEnabled.collectAsState()
    val reminderTime by viewModel.reminderTime.collectAsState()
    val notificationsAllowed by viewModel.notificationsAllowed.collectAsState()
    var pickingTime by remember { mutableStateOf(false) }

    // Notifications can be switched off in system settings while the app is in
    // the background, so look again whenever this screen comes back.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) viewModel.refreshNotificationsAllowed()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val askNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshNotificationsAllowed() }

    fun toggleReminder(on: Boolean) {
        viewModel.setReminderEnabled(on)
        if (on && !notificationsAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val appBarState = rememberTopAppBarState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(appBarState)

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.tab_settings)) },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 24.dp),
            modifier = Modifier.padding(top = innerPadding.calculateTopPadding())
        ) {
            item { SectionHeader(stringResource(R.string.settings_clients), Modifier.padding(horizontal = 18.dp)) }

            items(clients.filterNot { it.archived }, key = { it.id }) { client ->
                ClientListItem(client, counts[client.id] ?: 0, locale) { onOpenClient(client.id) }
            }

            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.add_client)) },
                    leadingContent = { Icon(Icons.Default.Add, contentDescription = null) },
                    colors = ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.background,
                        headlineColor = MaterialTheme.colorScheme.primary,
                        leadingIconColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.clickable { addingClient = true }
                )
            }

            val archived = clients.filter { it.archived }
            if (archived.isNotEmpty()) {
                item {
                    SectionHeader(
                        stringResource(R.string.archived_clients),
                        Modifier.padding(horizontal = 18.dp)
                    )
                }
                items(archived, key = { it.id }) { client ->
                    ClientListItem(client, counts[client.id] ?: 0, locale) { onOpenClient(client.id) }
                }
            }

            item { SectionHeader(stringResource(R.string.vacation_section), Modifier.padding(horizontal = 18.dp)) }

            // Past ones stay on the days they cover, where they can still be changed.
            items(vacations.filter { it.end >= today.iso() }, key = { it.id }) { vacation ->
                ListItem(
                    headlineContent = {
                        Text(
                            dateRangeText(
                                vacation.start.toLocalDate(), vacation.end.toLocalDate(), locale
                            )
                        )
                    },
                    supportingContent = if (today in vacation) {
                        { Text(stringResource(R.string.vacation_now)) }
                    } else null,
                    leadingContent = { Icon(Icons.Default.BeachAccess, contentDescription = null) },
                    trailingContent = {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    modifier = Modifier.clickable {
                        editedVacation = vacation
                        vacationOpen = true
                    }
                )
            }

            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.vacation_add)) },
                    supportingContent = { Text(stringResource(R.string.vacation_explanation)) },
                    leadingContent = { Icon(Icons.Default.Add, contentDescription = null) },
                    colors = ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.background,
                        headlineColor = MaterialTheme.colorScheme.primary,
                        leadingIconColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.clickable {
                        editedVacation = null
                        vacationOpen = true
                    }
                )
            }

            item { SectionHeader(stringResource(R.string.reminder_section), Modifier.padding(horizontal = 18.dp)) }

            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.reminder_switch)) },
                    supportingContent = {
                        Text(
                            if (reminderEnabled) {
                                stringResource(R.string.reminder_summary, timeText(reminderTime, locale))
                            } else {
                                stringResource(R.string.reminder_summary_off)
                            }
                        )
                    },
                    leadingContent = { Icon(Icons.Default.NotificationsActive, contentDescription = null) },
                    trailingContent = {
                        Switch(checked = reminderEnabled, onCheckedChange = { toggleReminder(it) })
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    modifier = Modifier.clickable { toggleReminder(!reminderEnabled) }
                )
            }

            if (reminderEnabled) {
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.reminder_time)) },
                        leadingContent = { Icon(Icons.Default.Schedule, contentDescription = null) },
                        trailingContent = {
                            Text(
                                timeText(reminderTime, locale),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        colors = ListItemDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        modifier = Modifier.clickable { pickingTime = true }
                    )
                }
            }

            if (reminderEnabled && !notificationsAllowed) {
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.reminder_notifications_blocked)) },
                        leadingContent = { Icon(Icons.Default.NotificationsOff, contentDescription = null) },
                        colors = ListItemDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.background,
                            headlineColor = MaterialTheme.colorScheme.error,
                            leadingIconColor = MaterialTheme.colorScheme.error
                        ),
                        // Once refused, Android no longer shows the question, so
                        // send the user to the one place it can still be changed.
                        modifier = Modifier.clickable {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            )
                        }
                    )
                }
            }

            item { SectionHeader(stringResource(R.string.backup_section), Modifier.padding(horizontal = 18.dp)) }

            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.backup_section)) },
                    supportingContent = {
                        Text(
                            if (lastBackup == 0L) stringResource(R.string.backup_subtitle_never)
                            else stringResource(R.string.backup_subtitle_ok, shortDate(lastBackup, locale))
                        )
                    },
                    leadingContent = { Icon(Icons.Default.CloudUpload, contentDescription = null) },
                    trailingContent = {
                        Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = null)
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    modifier = Modifier.clickable { onOpenBackup() }
                )
            }

            item { SectionHeader(stringResource(R.string.erase_section), Modifier.padding(horizontal = 18.dp)) }

            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.erase_all)) },
                    leadingContent = { Icon(Icons.Default.DeleteForever, contentDescription = null) },
                    colors = ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.background,
                        headlineColor = MaterialTheme.colorScheme.error,
                        leadingIconColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.clickable { confirmErase = true }
                )
            }
        }
    }

    if (vacationOpen) {
        val edited = editedVacation
        VacationDialog(
            existing = edited,
            onDismiss = { vacationOpen = false },
            onSave = { start, end ->
                viewModel.saveVacation(edited, start, end)
                vacationOpen = false
            },
            onDelete = {
                edited?.let(viewModel::deleteVacation)
                vacationOpen = false
            }
        )
    }

    if (addingClient) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addingClient = false },
            title = { Text(stringResource(R.string.add_client)) },
            text = {
                Column {
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.new_client_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addClient(name)
                        addingClient = false
                    },
                    enabled = name.isNotBlank()
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { addingClient = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (pickingTime) {
        val state = rememberTimePickerState(
            initialHour = reminderTime.hour,
            initialMinute = reminderTime.minute,
            is24Hour = DateFormat.is24HourFormat(context)
        )
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text(stringResource(R.string.reminder_pick_time)) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setReminderTime(LocalTime.of(state.hour, state.minute))
                    pickingTime = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { pickingTime = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (confirmErase) {
        AlertDialog(
            onDismissRequest = { confirmErase = false },
            title = { Text(stringResource(R.string.erase_title)) },
            text = { Text(stringResource(R.string.erase_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.eraseAll()
                    confirmErase = false
                }) {
                    Text(
                        stringResource(R.string.erase_all),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmErase = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun ClientListItem(client: Client, visitCount: Int, locale: Locale, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(client.name, style = MaterialTheme.typography.titleMedium) },
        supportingContent = {
            Text(clientSummary(client, locale), style = MaterialTheme.typography.bodyMedium)
        },
        leadingContent = { ClientDot(client.color, size = 13) },
        trailingContent = {
            Text(
                text = pluralStringResource(R.plurals.visit_count, visitCount, visitCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.background
        ),
        modifier = Modifier.clickable(onClick = onClick)
    )
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}

private fun timeText(time: LocalTime, locale: Locale): String =
    time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))

@Composable
private fun clientSummary(client: Client, locale: Locale): String {
    val rate = formatMoney(client.rate, locale)
    val days = client.days.sortedBy { it.value }
        .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
    return if (days.isEmpty()) {
        stringResource(R.string.client_summary_no_days, rate)
    } else if (client.weekInterval > 1) {
        stringResource(R.string.client_summary_interval, rate, days, client.weekInterval)
    } else {
        stringResource(R.string.client_summary_days, rate, days)
    }
}
