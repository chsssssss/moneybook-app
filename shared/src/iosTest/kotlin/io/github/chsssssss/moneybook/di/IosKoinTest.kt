package io.github.chsssssss.moneybook.di

import io.github.chsssssss.moneybook.core.util.DocumentPicker
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextSource
import kotlin.test.Test
import kotlin.test.assertNotNull
import org.koin.dsl.koinApplication

class IosKoinTest {
    /** NSObject를 상속한 타입을 Koin에 등록하면 모듈을 만들 때 죽어 앱이 켜지지 않는다. */
    @Test
    fun platformModuleLoads() {
        val app = koinApplication { modules(appModules(iosPlatformModule)) }
        try {
            assertNotNull(app.koin.get<DocumentPicker>())
            assertNotNull(app.koin.get<CaptureTextSource>())
        } finally {
            app.close()
        }
    }
}
