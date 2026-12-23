package io.github.chsssssss.moneybook

import android.app.Application
import io.github.chsssssss.moneybook.core.util.DocumentPicker
import io.github.chsssssss.moneybook.di.initKoin
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextSource
import io.github.chsssssss.moneybook.feature.settings.domain.repository.EntryReminderScheduler
import io.github.chsssssss.moneybook.feature.settings.domain.repository.NotificationPermission
import io.github.chsssssss.moneybook.widget.HomeWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

class MoneybookApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        initKoin(
            this,
            module {
                single { ActivityDocumentPicker(this@MoneybookApplication) } bind DocumentPicker::class
                single { ActivityNotificationPermission(this@MoneybookApplication) } bind NotificationPermission::class
                single { ActivityCaptureTextSource(this@MoneybookApplication) } bind CaptureTextSource::class
                single<EntryReminderScheduler> { AlarmEntryReminderScheduler(this@MoneybookApplication) }
                single { HomeWidgetUpdater(this@MoneybookApplication, get(), get()) }
            },
        )
        applicationScope.launch { KoinPlatform.getKoin().get<HomeWidgetUpdater>().keepUpdated() }
    }
}
