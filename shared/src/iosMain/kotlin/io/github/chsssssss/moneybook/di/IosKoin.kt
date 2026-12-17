package io.github.chsssssss.moneybook.di

import io.github.chsssssss.moneybook.core.database.appDatabaseBuilder
import io.github.chsssssss.moneybook.core.util.DocumentPicker
import io.github.chsssssss.moneybook.core.util.IosDocumentPicker
import org.koin.core.context.startKoin
import org.koin.dsl.module

private val iosPlatformModule = module {
    single { appDatabaseBuilder() }
    single<DocumentPicker> { IosDocumentPicker() }
}

/** iOS 앱 시작 시(SwiftUI App init) 한 번 호출한다. Swift에서는 `IosKoinKt.doInitKoin()`. */
fun initKoin() {
    startKoin {
        modules(appModules(iosPlatformModule))
    }
}
