package com.gerwinkuijntjes.hours.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ClientScheduleTest {

    private val monday = LocalDate.of(2026, 12, 21)
    private val weekly = Client("a", "A", 15.0, 3.0, "1,4", 0.0, 0L, 0)
    private val everyOther = weekly.copy(weekInterval = 2, weekAnchor = monday.toString())

    @Test
    fun `weekly client is expected on regular days every week`() {
        assertTrue(weekly.isExpectedOn(monday))
        assertTrue(weekly.isExpectedOn(monday.plusWeeks(1)))
        assertFalse(weekly.isExpectedOn(monday.plusDays(1)))
    }

    @Test
    fun `every other week alternates for all regular days, in both directions`() {
        for (day in listOf(monday, monday.plusDays(3))) {
            assertTrue(everyOther.isExpectedOn(day))
            assertFalse(everyOther.isExpectedOn(day.plusWeeks(1)))
            assertTrue(everyOther.isExpectedOn(day.plusWeeks(2)))
            assertFalse(everyOther.isExpectedOn(day.minusWeeks(1)))
            assertTrue(everyOther.isExpectedOn(day.minusWeeks(2)))
        }
    }

    @Test
    fun `every other week keeps its rhythm across a 53 week year`() {
        // 2026 has a week 53, so counting odd and even week numbers would slip here.
        assertFalse(everyOther.isExpectedOn(LocalDate.of(2026, 12, 28)))
        assertTrue(everyOther.isExpectedOn(LocalDate.of(2027, 1, 4)))
        assertFalse(everyOther.isExpectedOn(LocalDate.of(2027, 1, 11)))
    }

    @Test
    fun `any interval comes round exactly once per round, before and after the anchor`() {
        for (interval in 1..8) {
            val client = weekly.copy(weekInterval = interval, weekAnchor = monday.toString())
            for (week in -20L..20L) {
                assertEquals(
                    "interval $interval, week $week",
                    week % interval == 0L,
                    client.isExpectedOn(monday.plusWeeks(week))
                )
            }
        }
    }

    @Test
    fun `next week is the first one that is due`() {
        val client = weekly.copy(weekInterval = 4, weekAnchor = monday.toString())
        assertEquals(monday, client.nextWeekFrom(monday.plusDays(6)))
        assertEquals(monday.plusWeeks(4), client.nextWeekFrom(monday.plusWeeks(1)))
        assertEquals(monday, weekly.nextWeekFrom(monday.plusDays(2)))
    }

    @Test
    fun `archived client is never expected`() {
        assertFalse(weekly.copy(archived = true).isExpectedOn(monday))
    }
}
