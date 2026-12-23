package io.github.chsssssss.moneybook.di

import io.github.chsssssss.moneybook.core.database.appDatabaseBuilder
import io.github.chsssssss.moneybook.core.util.DocumentPicker
import io.github.chsssssss.moneybook.core.util.IosDocumentPicker
import io.github.chsssssss.moneybook.feature.ledger.data.capture.IosCaptureTextSource
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextSource
import io.github.chsssssss.moneybook.feature.settings.data.reminder.IosEntryReminderScheduler
import io.github.chsssssss.moneybook.feature.settings.data.reminder.IosNotificationPermission
import io.github.chsssssss.moneybook.feature.settings.data.reminder.ReminderTapDelegate
import io.github.chsssssss.moneybook.feature.settings.domain.repository.EntryReminderScheduler
import io.github.chsssssss.moneybook.feature.settings.domain.repository.NotificationPermission
import org.koin.core.context.startKoin
import org.koin.dsl.module
import platform.UserNotifications.UNUserNotificationCenter

internal val iosPlatformModule = module {
    single { appDatabaseBuilder() }
    single<DocumentPicker> { IosDocumentPicker() }
    single<CaptureTextSource> { IosCaptureTextSource() }
    single<EntryReminderScheduler> { IosEntryReminderScheduler(get()) }
    single<NotificationPermission> { IosNotificationPermission() }
}

/**
 * 알림 센터의 delegate는 약한 참조라 앱이 켜져 있는 동안 여기서 붙잡는다.
 * NSObject를 상속한 타입은 KClass를 쓸 수 없어 Koin에 등록하면 앱이 켜지지 않는다.
 */
private var reminderTapDelegate: ReminderTapDelegate? = null

/** iOS 앱 시작 시(SwiftUI App init) 한 번 호출한다. Swift에서는 `IosKoinKt.doInitKoin()`. */
fun initKoin() {
    val koin = startKoin {
        modules(appModules(iosPlatformModule))
    }.koin
    // 알림을 눌러 앱이 새로 켜진 경우도 받으려면 앱 시작이 끝나기 전에 등록해야 한다.
    val delegate = ReminderTapDelegate(koin.get())
    reminderTapDelegate = delegate
    UNUserNotificationCenter.currentNotificationCenter().delegate = delegate
}
