package io.github.chsssssss.moneybook.testing

import androidx.room3.Room
import androidx.room3.RoomDatabase
import io.github.chsssssss.moneybook.core.database.AppDatabase

actual fun inMemoryDatabaseBuilder(): RoomDatabase.Builder<AppDatabase> =
    Room.inMemoryDatabaseBuilder<AppDatabase>()
