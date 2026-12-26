package io.github.chsssssss.moneybook

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.chsssssss.moneybook.core.navigation.NewEntryRequests
import io.github.chsssssss.moneybook.core.navigation.UnlockRequests
import org.koin.mp.KoinPlatform

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        KoinPlatform.getKoin().get<ActivityDocumentPicker>().attach(this)
        KoinPlatform.getKoin().get<ActivityNotificationPermission>().attach(this)
        KoinPlatform.getKoin().get<ActivityCaptureTextSource>().attach(this)
        // 판매를 켜지 않았으면 등록되어 있지 않다.
        KoinPlatform.getKoin().getOrNull<PlayPurchaseStore>()?.attach(this)
        // 화면 회전 등으로 다시 만들어질 때나 최근 앱에서 다시 열 때는 같은 인텐트가 또 오므로 무시한다.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) openRequestedScreen(intent)

        setContent {
            App(onDarkThemeChange = ::applySystemBarTheme)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequestedScreen(intent)
    }

    /** 시스템 막대 글자색을 시스템 설정이 아니라 앱 테마에 맞춘다(앱만 다크일 때 상태 표시줄 글자가 안 보이던 문제). */
    private fun applySystemBarTheme(isDark: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark },
            navigationBarStyle = SystemBarStyle.auto(LIGHT_NAVIGATION_SCRIM, DARK_NAVIGATION_SCRIM) { isDark },
        )
    }

    private fun openRequestedScreen(intent: Intent) {
        when (intent.action) {
            ACTION_NEW_ENTRY -> KoinPlatform.getKoin().get<NewEntryRequests>().request()
            ACTION_UNLOCK -> KoinPlatform.getKoin().get<UnlockRequests>().request()
        }
    }

    companion object {
        // enableEdgeToEdge의 기본 내비게이션 막대 색과 같은 값(라이브러리에서 공개하지 않아 옮겨 적음).
        private val LIGHT_NAVIGATION_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        private val DARK_NAVIGATION_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

        /** 기록 알림을 눌렀을 때: 새 거래 입력을 연다. */
        const val ACTION_NEW_ENTRY = "io.github.chsssssss.moneybook.action.NEW_ENTRY"

        /** 잠긴 위젯을 눌렀을 때: 결제 안내를 연다. */
        const val ACTION_UNLOCK = "io.github.chsssssss.moneybook.action.UNLOCK"
    }
}
