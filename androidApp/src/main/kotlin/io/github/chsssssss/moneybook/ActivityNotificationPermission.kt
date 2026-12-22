package io.github.chsssssss.moneybook

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import io.github.chsssssss.moneybook.feature.settings.domain.repository.NotificationPermission
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android 13부터는 알림 권한을 실행 중에 묻는다. 그 아래 버전은 기본 허용이고 기기 설정에서만 끌 수 있다.
 * [MainActivity.onCreate]에서 [attach]로 런처를 등록한다([ActivityDocumentPicker]와 같은 방식).
 */
class ActivityNotificationPermission(private val context: Context) : NotificationPermission {
    private var launcher: ActivityResultLauncher<String>? = null
    private var pending: CompletableDeferred<Unit>? = null

    fun attach(activity: ComponentActivity) {
        pending?.complete(Unit)
        pending = null
        launcher = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { pending?.complete(Unit) }
    }

    override suspend fun isGranted(): Boolean =
        context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    override suspend fun request(): Boolean = withContext(Dispatchers.Main) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || isGranted()) return@withContext isGranted()
        val launcher = launcher ?: return@withContext false
        if (pending != null) return@withContext false
        val deferred = CompletableDeferred<Unit>()
        pending = deferred
        try {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            deferred.await()
        } finally {
            pending = null
        }
        isGranted()
    }
}
