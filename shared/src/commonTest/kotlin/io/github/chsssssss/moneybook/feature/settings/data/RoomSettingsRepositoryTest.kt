package io.github.chsssssss.moneybook.feature.settings.data

import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.feature.settings.data.repository.RoomSettingsRepository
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
}
