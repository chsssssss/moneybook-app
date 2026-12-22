package io.github.chsssssss.moneybook.feature.settings.data

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.feature.settings.data.repository.RoomSettingsRepository
import io.github.chsssssss.moneybook.feature.settings.domain.model.EntryReminder
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.testing.FixedClock
import io.github.chsssssss.moneybook.testing.createTestDatabase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalTime

class RoomSettingsRepositoryTest {
    private lateinit var db: AppDatabase
    private val clock = FixedClock(Instant.fromEpochMilliseconds(1_000))

    @BeforeTest
    fun setUp() {
        db = createTestDatabase()
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun themeModeDefaultsToSystemWhenNothingStored() = runTest {
        val repository = RoomSettingsRepository(db.appSettingsDao(), clock)
        assertEquals(ThemeMode.SYSTEM, repository.observeThemeMode().first())
    }

    @Test
    fun storedThemeModeIsReadBack() = runTest {
        val repository = RoomSettingsRepository(db.appSettingsDao(), clock)
        repository.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, repository.observeThemeMode().first())
    }

    @Test
    fun unknownStoredValueFallsBackToSystem() = runTest {
        val dao = db.appSettingsDao()
        dao.put("theme_mode", "PURPLE", clock.now())
        val repository = RoomSettingsRepository(dao, clock)
        assertEquals(ThemeMode.SYSTEM, repository.observeThemeMode().first())
    }

    @Test
    fun updateKeepsCreatedAtAndRefreshesUpdatedAt() = runTest {
        val dao = db.appSettingsDao()
        assertNull(dao.find("theme_mode"))
        val repository = RoomSettingsRepository(dao, clock)

        repository.setThemeMode(ThemeMode.LIGHT)
        clock.current = Instant.fromEpochMilliseconds(5_000)
        repository.setThemeMode(ThemeMode.DARK)

        val stored = dao.find("theme_mode")!!
        assertEquals("DARK", stored.value)
        assertEquals(Instant.fromEpochMilliseconds(1_000), stored.createdAt)
        assertEquals(Instant.fromEpochMilliseconds(5_000), stored.updatedAt)
    }

    @Test
    fun monthStartDayDefaultsToOneAndIsReadBack() = runTest {
        val repository = RoomSettingsRepository(db.appSettingsDao(), clock)
        assertEquals(1, repository.observeMonthStartDay().first())
        repository.setMonthStartDay(25)
        assertEquals(25, repository.observeMonthStartDay().first())
    }

    @Test
    fun outOfRangeStoredMonthStartDayFallsBackToOne() = runTest {
        val dao = db.appSettingsDao()
        dao.put("month_start_day", "31", clock.now())
        assertEquals(1, RoomSettingsRepository(dao, clock).observeMonthStartDay().first())
        dao.put("month_start_day", "abc", clock.now())
        assertEquals(1, RoomSettingsRepository(dao, clock).observeMonthStartDay().first())
    }

    @Test
    fun entryReminderDefaultsToOffAtNineAndIsReadBack() = runTest {
        val repository = RoomSettingsRepository(db.appSettingsDao(), clock)
        assertEquals(EntryReminder(enabled = false, time = LocalTime(21, 0)), repository.observeEntryReminder().first())
        repository.setEntryReminderEnabled(true)
        repository.setEntryReminderTime(LocalTime(22, 30))
        assertEquals(EntryReminder(enabled = true, time = LocalTime(22, 30)), repository.observeEntryReminder().first())
    }

    @Test
    fun unreadableEntryReminderFallsBackToDefault() = runTest {
        val dao = db.appSettingsDao()
        dao.put("entry_reminder_enabled", "yes", clock.now())
        dao.put("entry_reminder_time", "25:99", clock.now())
        assertEquals(EntryReminder(), RoomSettingsRepository(dao, clock).observeEntryReminder().first())
    }
}
