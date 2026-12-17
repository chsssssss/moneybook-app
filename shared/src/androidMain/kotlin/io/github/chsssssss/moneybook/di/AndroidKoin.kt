package io.github.chsssssss.moneybook.di

import android.content.Context
import io.github.chsssssss.moneybook.core.database.appDatabaseBuilder
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.context.startKoin
import org.koin.dsl.module

private val androidPlatformModule = module {
    single { appDatabaseBuilder(get<Context>()) }
}

/**
 * Android Application.onCreate에서 한 번 호출한다.
 * [appModule]은 액티비티에 묶인 구현(파일 선택 `DocumentPicker` 등)처럼 androidApp에서만 만들 수 있는 것을 넣는다.
 */
fun initKoin(context: Context, appModule: Module) {
    startKoin {
        androidContext(context)
        modules(appModules(androidPlatformModule) + appModule)
    }
}
