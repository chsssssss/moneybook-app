package io.github.chsssssss.moneybook.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.GetNextDayStartUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.ObserveSpendingSummaryUseCase
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SpendingSummary
import io.github.chsssssss.moneybook.feature.purchase.domain.model.UnlockStatus
import io.github.chsssssss.moneybook.feature.purchase.domain.usecase.ObserveUnlockStatusUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update

/** 위젯에 보일 합계를 들고, 거래나 날짜가 바뀔 때 다시 그린다. 앱에 하나만 둔다. */
class HomeWidgetUpdater(
    private val context: Context,
    observeSpendingSummary: ObserveSpendingSummaryUseCase,
    private val getNextDayStart: GetNextDayStartUseCase,
    observeUnlockStatus: ObserveUnlockStatusUseCase,
) {
    private val refreshes = MutableStateFlow(0)

    /** 보일 합계. 위젯이 잠겨 있으면 null이다. 구매 상태를 확인하는 동안에는 값을 내지 않는다. */
    val content: Flow<SpendingSummary?> =
        combine(observeSpendingSummary(refreshes), observeUnlockStatus().filter { it != UnlockStatus.CHECKING }) { summary, unlock ->
            summary.takeUnless { unlock.isLocked }
        }.distinctUntilChanged()

    /** 앱 프로세스가 살아 있는 동안 합계가 바뀔 때마다 다시 그린다. 거래는 이 프로세스에서만 바뀐다. */
    suspend fun keepUpdated() = content.collect { HomeWidget().updateAll(context) }

    /** 날짜·시각·시간대가 바뀌었을 때 부른다. */
    suspend fun refreshToday() {
        refreshes.update { it + 1 }
        HomeWidget().updateAll(context)
    }

    /** 다음 자정 무렵에 [refreshToday]를 예약한다. 화면을 깨우지 않으므로 꺼져 있으면 다음에 켤 때 온다. */
    fun scheduleNextDay() {
        alarmManager().setWindow(AlarmManager.RTC, getNextDayStart().toEpochMilliseconds(), WINDOW_MILLIS, nextDayIntent())
    }

    fun cancelNextDay() = alarmManager().cancel(nextDayIntent())

    private fun alarmManager() = context.getSystemService(AlarmManager::class.java)

    private fun nextDayIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, HomeWidgetReceiver::class.java).setAction(HomeWidgetReceiver.ACTION_NEXT_DAY),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        /** Android 12부터 허용되는 가장 짧은 범위. */
        const val WINDOW_MILLIS = 10 * 60 * 1000L
    }
}
