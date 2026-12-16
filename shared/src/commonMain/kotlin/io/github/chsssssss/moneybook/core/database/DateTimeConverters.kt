package io.github.chsssssss.moneybook.core.database

import androidx.room3.ColumnTypeConverter
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * 저장 형식(ADR-0008):
 * - [LocalDate]: ISO-8601 TEXT (예: 2026-12-16)
 * - [Instant]: epoch millis INTEGER
 */
class DateTimeConverters {
    @ColumnTypeConverter
    fun localDateToText(value: LocalDate?): String? = value?.toString()

    @ColumnTypeConverter
    fun textToLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @ColumnTypeConverter
    fun instantToEpochMillis(value: Instant?): Long? = value?.toEpochMilliseconds()

    @ColumnTypeConverter
    fun epochMillisToInstant(value: Long?): Instant? = value?.let(Instant::fromEpochMilliseconds)
}
