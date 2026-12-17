package io.github.chsssssss.moneybook

import android.app.Application
import io.github.chsssssss.moneybook.core.util.DocumentPicker
import io.github.chsssssss.moneybook.di.initKoin
import org.koin.dsl.bind
import org.koin.dsl.module

class MoneybookApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin(
            this,
            module { single { ActivityDocumentPicker(this@MoneybookApplication) } bind DocumentPicker::class },
        )
    }
}
