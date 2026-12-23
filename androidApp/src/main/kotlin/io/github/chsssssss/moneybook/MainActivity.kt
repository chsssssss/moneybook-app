package io.github.chsssssss.moneybook

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.chsssssss.moneybook.core.navigation.NewEntryRequests
import org.koin.mp.KoinPlatform

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        KoinPlatform.getKoin().get<ActivityDocumentPicker>().attach(this)
        KoinPlatform.getKoin().get<ActivityNotificationPermission>().attach(this)
        KoinPlatform.getKoin().get<ActivityCaptureTextSource>().attach(this)
        // 화면 회전 등으로 다시 만들어질 때나 최근 앱에서 다시 열 때는 같은 인텐트가 또 오므로 무시한다.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) openNewEntryIfRequested(intent)

        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openNewEntryIfRequested(intent)
    }

    private fun openNewEntryIfRequested(intent: Intent) {
        if (intent.action == ACTION_NEW_ENTRY) KoinPlatform.getKoin().get<NewEntryRequests>().request()
    }

    companion object {
        /** 기록 알림을 눌렀을 때: 새 거래 입력을 연다. */
        const val ACTION_NEW_ENTRY = "io.github.chsssssss.moneybook.action.NEW_ENTRY"
    }
}
