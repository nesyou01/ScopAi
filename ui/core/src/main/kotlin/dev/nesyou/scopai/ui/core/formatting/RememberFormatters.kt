package dev.nesyou.scopai.ui.core.formatting

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import java.text.NumberFormat
import kotlin.time.Instant

/** Remembers a Kotlin date formatter, for example "Dec 14, 2026". */
@Composable
fun rememberFormattedDate(millis: Long): String = remember(millis) {
    val date = Instant.fromEpochMilliseconds(millis)
        .toLocalDateTime(TimeZone.currentSystemDefault()).date
    DateFormatter.format(date)
}

/** Formats bytes using Android units, updating when the value or locale changes. */
@Composable
fun rememberFormatShortFileSize(sizeBytes: Long): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration, sizeBytes) {
        Formatter.formatShortFileSize(context, sizeBytes)
    }
}

/** Formats model parameter counts in billions or millions. */
@Composable
fun rememberFormatParameterCount(count: Long): String {
    val configuration = LocalConfiguration.current
    return remember(count, configuration) {
        val locale = configuration.locales[0]

        val format = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }
        if (count >= 100_000_000L) {
            format.format(count / 1_000_000_000.0) + "B"
        } else {
            format.format(count / 1_000_000.0) + "M"
        }
    }
}

/** Formats an integer with the current locale's grouping separators. */
@Composable
fun rememberFormatInteger(value: Int): String {
    val configuration = LocalConfiguration.current
    return remember(value, configuration) {
        val locale = configuration.locales[0]
        NumberFormat.getIntegerInstance(locale).format(value)
    }
}

private val DateFormatter = LocalDate.Format {
    monthName(MonthNames.ENGLISH_ABBREVIATED)
    char(' ')
    day(Padding.NONE)
    chars(", ")
    year()
}
