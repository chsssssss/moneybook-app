package io.github.chsssssss.moneybook

import android.app.Application
import io.github.chsssssss.moneybook.core.util.DocumentPicker
import io.github.chsssssss.moneybook.di.initKoin
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextSource
import io.github.chsssssss.moneybook.feature.purchase.data.PurchaseConfig
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.PurchaseStore
import io.github.chsssssss.moneybook.feature.purchase.domain.repository.UnlockCopy
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.RefreshUnlockUseCase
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
                single { HomeWidgetUpdater(this@MoneybookApplication, get(), get(), get()) }
                if (PurchaseConfig.IS_ON_SALE_GOOGLE_PLAY) {
                    single { PlayPurchaseStore(this@MoneybookApplication) } bind PurchaseStore::class
                    single<UnlockCopy> { FileUnlockCopy(this@MoneybookApplication) }
                }
            },
        )
        // 위젯만 켜진 경우에도 구매 상태를 확인한다. 화면이 열리면 AppViewModel이 다시 확인한다.
        applicationScope.launch { KoinPlatform.getKoin().get<RefreshUnlockUseCase>()() }
        applicationScope.launch { KoinPlatform.getKoin().get<HomeWidgetUpdater>().keepUpdated() }
    }
}
