package io.github.chsssssss.moneybook

import android.app.Application
import io.github.chsssssss.moneybook.core.util.DocumentPicker
import io.github.chsssssss.moneybook.di.initKoin
import io.github.chsssssss.moneybook.feature.settings.domain.repository.EntryReminderScheduler
import io.github.chsssssss.moneybook.feature.settings.domain.repository.NotificationPermission
import org.koin.dsl.bind
import org.koin.dsl.module

class MoneybookApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin(
            this,
            module {
                single { ActivityDocumentPicker(this@MoneybookApplication) } bind DocumentPicker::class
                single { ActivityNotificationPermission(this@MoneybookApplication) } bind NotificationPermission::class
                single<EntryReminderScheduler> { AlarmEntryReminderScheduler(this@MoneybookApplication) }
            },
        )
    }
}
