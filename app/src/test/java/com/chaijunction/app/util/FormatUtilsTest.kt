package com.chaijunction.app.util

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Spec D1-8 — DONE WHEN: "Unit test passes for each function".
 *
 * Pins the JVM default timezone to Asia/Kolkata and locale to ENGLISH so that date assertions are
 * deterministic regardless of the developer machine.
 */
class FormatUtilsTest {

    private lateinit var originalTz: TimeZone
    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        originalTz = TimeZone.getDefault()
        originalLocale = Locale.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
        Locale.setDefault(Locale.ENGLISH)
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalTz)
        Locale.setDefault(originalLocale)
    }

    // ---------- formatCurrency ----------

    @Test
    fun `formatCurrency zero`() {
        assertEquals("₹0.00", FormatUtils.formatCurrency(0.0))
    }

    @Test
    fun `formatCurrency under thousand`() {
        assertEquals("₹100.00", FormatUtils.formatCurrency(100.0))
        assertEquals("₹999.99", FormatUtils.formatCurrency(999.99))
    }

    @Test
    fun `formatCurrency thousands uses standard comma`() {
        assertEquals("₹1,000.00", FormatUtils.formatCurrency(1000.0))
        assertEquals("₹12,345.00", FormatUtils.formatCurrency(12345.0))
    }

    @Test
    fun `formatCurrency lakhs uses indian grouping`() {
        // Spec example: ₹1,23,456.00
        assertEquals("₹1,23,456.00", FormatUtils.formatCurrency(123456.0))
    }

    @Test
    fun `formatCurrency crores uses indian grouping`() {
        assertEquals("₹1,23,45,678.00", FormatUtils.formatCurrency(12345678.0))
    }

    @Test
    fun `formatCurrency rounds to two decimals`() {
        assertEquals("₹123.46", FormatUtils.formatCurrency(123.456))
        assertEquals("₹123.45", FormatUtils.formatCurrency(123.454))
    }

    // ---------- formatDate ----------

    @Test
    fun `formatDate spec example 12 Apr 2025`() {
        val ts = istCalendar(2025, Calendar.APRIL, 12, 0, 0).timeInMillis
        assertEquals("12 Apr 2025", FormatUtils.formatDate(ts))
    }

    @Test
    fun `formatDate pads single digit day`() {
        val ts = istCalendar(2025, Calendar.JANUARY, 5, 14, 30).timeInMillis
        assertEquals("05 Jan 2025", FormatUtils.formatDate(ts))
    }

    // ---------- formatDateTime ----------

    @Test
    fun `formatDateTime spec example 02-14 AM`() {
        val ts = istCalendar(2025, Calendar.APRIL, 12, 2, 14).timeInMillis
        assertEquals("12 Apr 2025, 02:14 AM", FormatUtils.formatDateTime(ts))
    }

    @Test
    fun `formatDateTime PM uses 12 hour clock`() {
        val ts = istCalendar(2025, Calendar.APRIL, 12, 14, 5).timeInMillis
        assertEquals("12 Apr 2025, 02:05 PM", FormatUtils.formatDateTime(ts))
    }

    @Test
    fun `formatDateTime midnight is 12 AM`() {
        val ts = istCalendar(2025, Calendar.APRIL, 12, 0, 0).timeInMillis
        assertEquals("12 Apr 2025, 12:00 AM", FormatUtils.formatDateTime(ts))
    }

    @Test
    fun `formatDateTime noon is 12 PM`() {
        val ts = istCalendar(2025, Calendar.APRIL, 12, 12, 0).timeInMillis
        assertEquals("12 Apr 2025, 12:00 PM", FormatUtils.formatDateTime(ts))
    }

    private fun istCalendar(
        year: Int,
        month: Int,
        day: Int,
        hour24: Int,
        minute: Int
    ): Calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
        set(year, month, day, hour24, minute, 0)
        set(Calendar.MILLISECOND, 0)
    }
}
