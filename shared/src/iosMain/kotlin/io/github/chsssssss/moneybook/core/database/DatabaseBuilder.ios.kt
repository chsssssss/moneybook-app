package io.github.chsssssss.moneybook.core.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

/**
 * iOS DB 위치: Application Support/moneybook.db
 * Documents와 달리 사용자에게 파일 앱으로 노출되지 않고, iCloud 기기 백업에는 포함된다.
 */
fun appDatabaseBuilder(): RoomDatabase.Builder<AppDatabase> {
    val dbPath = "${applicationSupportDirectory()}/${AppDatabase.FILE_NAME}"
    return Room.databaseBuilder<AppDatabase>(name = dbPath)
}

@OptIn(ExperimentalForeignApi::class)
private fun applicationSupportDirectory(): String {
    val url: NSURL? = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    return requireNotNull(url?.path) { "Application Support 디렉터리를 찾을 수 없습니다." }
}
