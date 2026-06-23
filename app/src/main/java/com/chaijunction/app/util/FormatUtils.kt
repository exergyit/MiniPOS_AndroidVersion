package com.chaijunction.app.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Spec Section 7 — Data Formatting (Indian locale) + D1-8.
 *
 *   formatCurrency(amount)   → "₹1,23,456.00"   (Indian lakhs/crores grouping)
 *   formatDate(timestamp)    → "12 Apr 2025"
 *   formatDateTime(timestamp)→ "12 Apr 2025, 02:14 AM"
 *
 * Implementation notes:
 *  - Currency grouping is implemented MANUALLY rather than via `DecimalFormat` / `NumberFormat`
 *    because the JDK's behaviour is inconsistent across vendors:
 *      · `DecimalFormat("##,##,##0.00")` stores a single groupingSize and collapses to Western
 *        thousands grouping (only the rightmost comma counts).
 *      · `NumberFormat.getNumberInstance(Locale("en","IN"))` DEPENDS on which CLDR snapshot the
 *        JDK ships. On this build it returns Western grouping — observed as `12,345,678.00`.
 *    A hand-rolled "last 3 then 2s" formatter is deterministic everywhere and trivially small.
 *  - `SimpleDateFormat` is not thread-safe, so date calls wrap the formatter in `synchronized`.
 *    `java.time` is not used because spec minSdk = 21 and we have not opted into core library
 *    desugaring (would require a Gradle change not present in Section 1.2).
 *  - Date formatting uses the device's default `TimeZone` so users see local times for sales etc.
 *    Tests pin the timezone to "Asia/Kolkata" to keep assertions deterministic.
 */
object FormatUtils {

    private val dateFmt: SimpleDateFormat =
        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private val dateTimeFmt: SimpleDateFormat =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)

    fun formatCurrency(amount: Double): String {
        val negative = amount < 0.0
        // "%.2f" rounds half-up. Locale.ENGLISH pins '.' as the decimal separator so we can split it.
        val cents = String.format(Locale.ENGLISH, "%.2f", abs(amount))
        val dotIdx = cents.indexOf('.')
        val intPart = cents.substring(0, dotIdx)
        val decPart = cents.substring(dotIdx + 1)

        val grouped = if (intPart.length <= 3) {
            intPart
        } else {
            val tail = intPart.takeLast(3)                     // rightmost 3 digits
            val head = intPart.dropLast(3)                     // remaining digits, grouped in 2s
            val headGrouped = head.reversed()
                .chunked(2)
                .joinToString(",")
                .reversed()
            "$headGrouped,$tail"
        }
        val sign = if (negative) "-" else ""
        return "$sign₹$grouped.$decPart"
    }

    fun formatDate(timestamp: Long): String = synchronized(dateFmt) {
        dateFmt.format(Date(timestamp))
    }

    fun formatDateTime(timestamp: Long): String = synchronized(dateTimeFmt) {
        dateTimeFmt.format(Date(timestamp))
    }
}
