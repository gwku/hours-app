package com.gerwinkuijntjes.hours.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

/**
 * A household she cleans for.
 *
 * [fixedDays] is a comma separated list of ISO day numbers (1 = Monday ... 7 = Sunday).
 * On those days the client is suggested automatically on the day screen.
 *
 * [weekInterval] is 1 for every week, 2 for every other week, and so on. Above 1,
 * [weekAnchor] is the Monday of any week the client does come; the rhythm counts
 * from there in both directions.
 *
 * An [archived] client is no longer suggested, but still gives past visits a name.
 */
@Entity(tableName = "clients")
data class Client(
    @PrimaryKey val id: String,
    val name: String,
    val rate: Double,
    val defaultHours: Double,
    val fixedDays: String,
    val extra: Double,
    val color: Long,
    val sortOrder: Int,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
    @ColumnInfo(defaultValue = "1") val weekInterval: Int = 1,
    val weekAnchor: String? = null
) {
    val days: Set<DayOfWeek>
        get() = fixedDays.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .map { DayOfWeek.of(it) }
            .toSet()

    /** Whether this client is due on [date], going by weekday and by week. */
    fun isExpectedOn(date: LocalDate): Boolean =
        !archived && date.dayOfWeek in days && comesInWeekOf(date)

    fun comesInWeekOf(date: LocalDate): Boolean {
        val anchor = weekAnchor?.toLocalDate()
        if (weekInterval <= 1 || anchor == null) return true
        return ChronoUnit.WEEKS.between(anchor.mondayOfWeek(), date.mondayOfWeek()) % weekInterval == 0L
    }

    /** The Monday of the first week, from the one [date] is in, that this client comes. */
    fun nextWeekFrom(date: LocalDate): LocalDate =
        generateSequence(date.mondayOfWeek()) { it.plusWeeks(1) }.first(::comesInWeekOf)

    fun amountFor(hours: Double): Double = roundToCents(hours * rate + extra)

    companion object {
        fun daysToText(days: Set<DayOfWeek>): String =
            days.map { it.value }.sorted().joinToString(",")
    }
}

/**
 * One cleaning session: a single client on a single day.
 *
 * [rate] and [extra] are snapshots of what applied when the visit was entered, so
 * raising a client's rate later never rewrites what is already recorded.
 */
@Entity(
    tableName = "visits",
    indices = [Index("date"), Index("clientId")]
)
data class Visit(
    @PrimaryKey val id: String,
    val date: String,
    val clientId: String,
    val hours: Double,
    val amount: Double,
    val extra: Double,
    val rate: Double
) {
    /** The amount that follows from the hours, using the rate that applied back then. */
    fun recalculated(newHours: Double): Double = roundToCents(newHours * rate + extra)
}

/**
 * A regular client who was not visited on a day they were expected.
 *
 * Kept apart from [Visit] rather than stored as a visit of zero hours, so no total,
 * count or average has to remember to leave it out.
 */
@Entity(tableName = "skips", primaryKeys = ["date", "clientId"])
data class Skip(
    val date: String,
    val clientId: String
)

/**
 * A period off, [start] and [end] included. Nobody is expected and no reminder is
 * sent, but a visit can still be recorded for somebody who does work a day.
 */
@Entity(tableName = "vacations")
data class Vacation(
    @PrimaryKey val id: String,
    val start: String,
    val end: String
) {
    // ISO dates sort as text, so they can be compared without parsing them.
    operator fun contains(date: LocalDate): Boolean = date.iso() in start..end
}

fun LocalDate.mondayOfWeek(): LocalDate = minusDays((dayOfWeek.value - 1).toLong())

/** Round to whole cents, so 3 × 13.3333 lands on € 40.00 rather than € 39.9999. */
fun roundToCents(amount: Double): Double = (amount * 100).roundToLong() / 100.0
