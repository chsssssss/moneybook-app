package io.github.chsssssss.moneybook.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

/** 위젯 추가·크기 변경·삭제는 Glance가 처리하고, 여기서는 날짜가 바뀔 때의 갱신만 더한다. */
class HomeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HomeWidget()

    private val updater: HomeWidgetUpdater get() = KoinPlatform.getKoin().get()

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_NEXT_DAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> if (hasWidgets(context)) refreshToday()
        }
    }

    /** 위젯을 처음 놓을 때, 부팅 뒤, 앱 업데이트 뒤에 온다. 부팅하면 예약이 사라지므로 여기서 다시 예약한다. */
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        updater.scheduleNextDay()
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        updater.cancelNextDay()
    }

    /** 시각·시간대 변경은 위젯을 놓지 않아도 온다. */
    private fun hasWidgets(context: Context): Boolean =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, HomeWidgetReceiver::class.java)).isNotEmpty()

    private fun refreshToday() {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                updater.refreshToday()
                updater.scheduleNextDay()
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_NEXT_DAY = "io.github.chsssssss.moneybook.action.WIDGET_NEXT_DAY"
    }
}
