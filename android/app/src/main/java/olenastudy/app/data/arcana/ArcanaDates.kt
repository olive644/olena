package olenastudy.app.data.arcana

import java.time.Instant
import java.time.ZoneId
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

object ArcanaDates {
    /**
     * Data numérica com ano de quatro dígitos, como `Intl.DateTimeFormat(locale)` do site (27/11/2026 em português do
     * Brasil). O formato curto do Java usa dois dígitos de ano; aqui ele é ampliado para quatro.
     */
    fun numeric(epochMs: Long, locale: Locale = Locale.getDefault(), zone: ZoneId = ZoneId.systemDefault()): String {
        val short = DateTimeFormatterBuilder.getLocalizedDateTimePattern(FormatStyle.SHORT, null, IsoChronology.INSTANCE, locale)
        val pattern = short.replace(Regex("(?<!y)yy(?!y)"), "yyyy")
        return DateTimeFormatter.ofPattern(pattern, locale).withZone(zone).format(Instant.ofEpochMilli(epochMs))
    }
}
