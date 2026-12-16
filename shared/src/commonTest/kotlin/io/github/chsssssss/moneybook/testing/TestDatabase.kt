package io.github.chsssssss.moneybook.testing

import androidx.room3.RoomDatabase
import io.github.chsssssss.moneybook.core.database.AppDatabase

/** 플랫폼별 인메모리 DB 빌더. 드라이버 설정은 [createTestDatabase]에서 공통으로 한다. */
expect fun inMemoryDatabaseBuilder(): RoomDatabase.Builder<AppDatabase>
