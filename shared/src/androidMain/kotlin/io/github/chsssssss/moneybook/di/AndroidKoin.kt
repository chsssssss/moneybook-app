package io.github.chsssssss.moneybook.di

import android.content.Context
import io.github.chsssssss.moneybook.core.database.appDatabaseBuilder
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

private val androidPlatformModule = module {
    single { appDatabaseBuilder(get<Context>()) }
}

/** Android Application.onCreate에서 한 번 호출한다. */
fun initKoin(context: Context) {
    startKoin {
        androidContext(context)
        modules(appModules(androidPlatformModule))
    }
}
