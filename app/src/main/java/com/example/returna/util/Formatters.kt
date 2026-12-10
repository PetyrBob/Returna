package com.example.returna.util

import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Formatters {

    const val DAY_MILLIS = 86_400_000L

    private val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).apply {
        // Dates from the DatePicker are UTC midnight, so format them in UTC.
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())

    fun date(utcMillis: Long): String = dateFormat.format(Date(utcMillis))

    private val shortDateFormat = SimpleDateFormat("MMM d", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val longDateFormat = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    /** "Nov 21" – used on item cards. */
    fun shortDate(utcMillis: Long): String = shortDateFormat.format(Date(utcMillis))

    /** "Saturday, November 21, 2026" – used on the item details screen. */
    fun longDate(utcMillis: Long): String = longDateFormat.format(Date(utcMillis))

    fun time(millis: Long): String = timeFormat.format(Date(millis))

    fun relative(millis: Long): String =
        DateUtils.getRelativeTimeSpanString(
            millis,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS
        ).toString()

    /** Today's local date expressed as UTC midnight (what the DatePicker uses). */
    fun todayUtc(): Long {
        val local = Calendar.getInstance()
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                local.get(Calendar.YEAR),
                local.get(Calendar.MONTH),
                local.get(Calendar.DAY_OF_MONTH)
            )
        }.timeInMillis
    }

    fun initials(name: String): String =
        name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "?" }
}
