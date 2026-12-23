package com.gerwinkuijntjes.hours.data

/**
 * The backup format, used both for the file export and for the upload to the server.
 *
 * Weekdays are ISO numbers (1 = Monday ... 7 = Sunday), dates are ISO yyyy-MM-dd.
 * Everything a restore needs is in here; there is no hidden state elsewhere.
 *
 * Fields added after the first version come out of an older backup as null, false
 * or 0, because Gson does not apply the defaults below.
 */
data class BackupPayload(
    val clients: List<BackupClient>,
    val visits: List<BackupVisit>,
    val skips: List<BackupSkip>? = null,
    val vacations: List<BackupVacation>? = null,
    val savedAt: String? = null,
    val appVersion: String? = null
)

data class BackupClient(
    val id: String,
    val name: String,
    val rate: Double,
    val defaultHours: Double,
    val days: List<Int>,
    val extra: Double,
    val color: String,
    val archived: Boolean = false,
    val weekInterval: Int = 1,
    val weekAnchor: String? = null
)

data class BackupSkip(
    val date: String,
    val clientId: String
)

data class BackupVisit(
    val id: String,
    val date: String,
    val clientId: String,
    val hours: Double,
    val amount: Double,
    val extra: Double,
    val rate: Double
)

data class BackupVacation(
    val id: String,
    val start: String,
    val end: String
)

fun BackupClient.toEntity(sortOrder: Int): Client = Client(
    id = id,
    name = name,
    rate = rate,
    defaultHours = defaultHours,
    fixedDays = days.filter { it in 1..7 }.sorted().joinToString(","),
    extra = extra,
    color = parseColor(color),
    sortOrder = sortOrder,
    archived = archived,
    weekInterval = weekInterval.coerceAtLeast(1),
    weekAnchor = weekAnchor?.also { it.toLocalDate() }
)

fun BackupVisit.toEntity(): Visit = Visit(
    id = id,
    // Parsed only to reject a malformed date here, where the restore can still be
    // refused. Once stored it would crash every screen that reads it.
    date = date.also { it.toLocalDate() },
    clientId = clientId,
    hours = hours,
    amount = amount,
    extra = extra,
    rate = rate
)

fun BackupSkip.toEntity(): Skip = Skip(date = date.also { it.toLocalDate() }, clientId = clientId)

fun Skip.toBackup(): BackupSkip = BackupSkip(date = date, clientId = clientId)

fun BackupVacation.toEntity(): Vacation = Vacation(
    id = id,
    start = start.also { it.toLocalDate() },
    end = end.also { it.toLocalDate() }
)

fun Vacation.toBackup(): BackupVacation = BackupVacation(id = id, start = start, end = end)

fun Client.toBackup(): BackupClient = BackupClient(
    id = id,
    name = name,
    rate = rate,
    defaultHours = defaultHours,
    days = days.map { it.value }.sorted(),
    extra = extra,
    color = formatColor(color),
    archived = archived,
    weekInterval = weekInterval,
    weekAnchor = weekAnchor
)

fun Visit.toBackup(): BackupVisit = BackupVisit(
    id = id,
    date = date,
    clientId = clientId,
    hours = hours,
    amount = amount,
    extra = extra,
    rate = rate
)

private fun parseColor(hex: String): Long =
    hex.removePrefix("#").toLongOrNull(16)?.or(0xFF000000L) ?: 0xFF888888L

private fun formatColor(color: Long): String =
    "#%06X".format(color and 0xFFFFFF)
