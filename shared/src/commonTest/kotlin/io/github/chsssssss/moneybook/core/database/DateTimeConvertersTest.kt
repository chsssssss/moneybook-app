package io.github.chsssssss.moneybook.core.database

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

class DateTimeConvertersTest {
    private val converters = DateTimeConverters()

    @Test
    fun localDateRoundTripsAsIsoText() {
        val date = LocalDate(2028, 2, 29)
        assertEquals("2028-02-29", converters.localDateToText(date))
        assertEquals(date, converters.textToLocalDate("2028-02-29"))
    }

    @Test
    fun instantRoundTripsAsEpochMillis() {
        val instant = Instant.fromEpochMilliseconds(1_781_000_000_123)
        assertEquals(1_781_000_000_123, converters.instantToEpochMillis(instant))
        assertEquals(instant, converters.epochMillisToInstant(1_781_000_000_123))
    }

    @Test
    fun nullsPassThrough() {
        assertNull(converters.localDateToText(null))
        assertNull(converters.textToLocalDate(null))
        assertNull(converters.instantToEpochMillis(null))
        assertNull(converters.epochMillisToInstant(null))
    }
}
