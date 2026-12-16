package io.github.chsssssss.moneybook.testing

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.chsssssss.moneybook.core.database.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

fun createTestDatabase(): AppDatabase =
    inMemoryDatabaseBuilder()
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
