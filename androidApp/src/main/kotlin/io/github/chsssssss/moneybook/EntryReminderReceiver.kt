package io.github.chsssssss.moneybook

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.chsssssss.moneybook.feature.settings.domain.repository.EntryReminderScheduler
import io.github.chsssssss.moneybook.feature.settings.domain.repository.EntryReminderTextProvider
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.IsEntryReminderDueUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SyncEntryReminderUseCase
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

/**
 * 가장 이른 알림 하나만 AlarmManager에 예약한다. 울리면 [EntryReminderReceiver]가 다음 것을 예약한다.
 * 정확한 알람 권한 없이 쓰는 대신 시스템 사정에 따라 몇 분 늦을 수 있다.
 */
class AlarmEntryReminderScheduler(private val context: Context) : EntryReminderScheduler {
    override suspend fun replaceAll(triggers: List<Instant>) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val next = triggers.firstOrNull()
        if (next == null) {
            alarmManager.cancel(alarmIntent(0))
        } else {
            val at = next.toEpochMilliseconds()
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(at))
        }
    }

    /** 부가 정보만 다르면 같은 예약으로 보므로 새 예약이 이전 예약을 대신한다. */
    private fun alarmIntent(scheduledAtMillis: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, EntryReminderReceiver::class.java)
            .setAction(EntryReminderReceiver.ACTION_REMIND)
            .putExtra(EntryReminderReceiver.EXTRA_SCHEDULED_AT, scheduledAtMillis),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** 예약 시각에 그날 기록이 없으면 알림을 띄운다. 재부팅·앱 업데이트·시각 변경 때는 예약만 다시 맞춘다. */
class EntryReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val koin = KoinPlatform.getKoin()
        val scheduledAt = intent.takeIf { it.action == ACTION_REMIND }
            ?.getLongExtra(EXTRA_SCHEDULED_AT, 0)
            ?.let(Instant::fromEpochMilliseconds)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (scheduledAt != null && koin.get<IsEntryReminderDueUseCase>()(scheduledAt)) {
                    showNotification(context, koin.get<EntryReminderTextProvider>())
                }
                koin.get<SyncEntryReminderUseCase>()()
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun showNotification(context: Context, textProvider: EntryReminderTextProvider) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        val text = textProvider.text()
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, text.channelName, NotificationManager.IMPORTANCE_DEFAULT),
        )
        val openEntry = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .setAction(MainActivity.ACTION_NEW_ENTRY)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_reminder)
                .setContentTitle(text.title)
                .setContentText(text.body)
                .setContentIntent(openEntry)
                .setAutoCancel(true)
                .build(),
        )
    }

    companion object {
        const val ACTION_REMIND = "io.github.chsssssss.moneybook.action.ENTRY_REMINDER"
        const val EXTRA_SCHEDULED_AT = "scheduled_at"
        private const val CHANNEL_ID = "entry_reminder"
        private const val NOTIFICATION_ID = 1
    }
}
