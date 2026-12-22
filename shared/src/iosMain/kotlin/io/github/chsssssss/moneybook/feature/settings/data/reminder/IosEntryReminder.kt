package io.github.chsssssss.moneybook.feature.settings.data.reminder

import io.github.chsssssss.moneybook.core.navigation.NewEntryRequests
import io.github.chsssssss.moneybook.feature.settings.domain.repository.EntryReminderScheduler
import io.github.chsssssss.moneybook.feature.settings.domain.repository.EntryReminderTextProvider
import io.github.chsssssss.moneybook.feature.settings.domain.repository.NotificationPermission
import kotlin.coroutines.resume
import kotlin.time.Instant
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject

/**
 * iOS는 알림이 뜨는 시각에 앱 코드를 실행할 수 없다. 그래서 날마다 하나씩 미리 예약하고,
 * 그날 거래를 입력하면(앱이 떠 있을 때) 예약을 다시 만들어 그날 것을 뺀다.
 */
class IosEntryReminderScheduler(private val textProvider: EntryReminderTextProvider) : EntryReminderScheduler {
    override suspend fun replaceAll(triggers: List<Instant>) {
        val text = textProvider.text()
        val center = UNUserNotificationCenter.currentNotificationCenter()
        // 이 앱의 예약 알림은 기록 알림뿐이다.
        center.removeAllPendingNotificationRequests()
        val content = UNMutableNotificationContent().apply {
            setTitle(text.title)
            setBody(text.body)
            setSound(UNNotificationSound.defaultSound)
        }
        triggers.forEach { at ->
            val request = UNNotificationRequest.requestWithIdentifier(
                identifier = "$ID_PREFIX${at.epochSeconds}",
                content = content,
                trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(at.toComponents(), repeats = false),
            )
            center.addNotificationRequest(request, withCompletionHandler = null)
        }
    }

    private fun Instant.toComponents() =
        NSCalendar.calendarWithIdentifier(NSCalendarIdentifierGregorian)!!.let { calendar ->
            val units = NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or NSCalendarUnitHour or NSCalendarUnitMinute
            calendar.components(units, fromDate = NSDate.dateWithTimeIntervalSince1970(epochSeconds.toDouble()))
                .also { it.calendar = calendar }
        }

    private companion object {
        const val ID_PREFIX = "entry-reminder-"
    }
}

class IosNotificationPermission : NotificationPermission {
    private val center get() = UNUserNotificationCenter.currentNotificationCenter()

    override suspend fun isGranted(): Boolean = suspendCancellableCoroutine { continuation ->
        center.getNotificationSettingsWithCompletionHandler { settings ->
            if (continuation.isActive) continuation.resume(settings?.authorizationStatus == UNAuthorizationStatusAuthorized)
        }
    }

    override suspend fun request(): Boolean = suspendCancellableCoroutine { continuation ->
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { granted, _ ->
            if (continuation.isActive) continuation.resume(granted)
        }
    }
}

/** 기록 알림을 누르면 새 거래 입력을 열도록 요청한다. */
class ReminderTapDelegate(private val requests: NewEntryRequests) : NSObject(), UNUserNotificationCenterDelegateProtocol {
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        didReceiveNotificationResponse: UNNotificationResponse,
        withCompletionHandler: () -> Unit,
    ) {
        requests.request()
        withCompletionHandler()
    }
}
