package io.github.chsssssss.moneybook

import android.app.Application
import io.github.chsssssss.moneybook.di.initKoin

class MoneybookApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin(this)
    }
}
