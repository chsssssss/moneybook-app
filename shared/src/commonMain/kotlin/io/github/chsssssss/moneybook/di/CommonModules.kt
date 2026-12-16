package io.github.chsssssss.moneybook.di

import io.github.chsssssss.moneybook.AppViewModel
import io.github.chsssssss.moneybook.core.database.AppDatabase
import io.github.chsssssss.moneybook.core.database.createAppDatabase
import io.github.chsssssss.moneybook.feature.settings.data.repository.RoomSettingsRepository
import io.github.chsssssss.moneybook.feature.settings.domain.repository.SettingsRepository
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.ObserveThemeModeUseCase
import io.github.chsssssss.moneybook.feature.settings.domain.usecase.SetThemeModeUseCase
import io.github.chsssssss.moneybook.feature.settings.presentation.SettingsViewModel
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** Clock.System·현재 시간대는 여기서만 만든다(테스트에서 고정 가능하게). */
val coreModule = module {
    single<Clock> { Clock.System }
    factory<TimeZone> { TimeZone.currentSystemDefault() }
}

/** 플랫폼 모듈이 제공하는 `RoomDatabase.Builder<AppDatabase>`로 DB를 만든다. */
val databaseModule = module {
    single<AppDatabase> { createAppDatabase(get()) }
    single { get<AppDatabase>().appSettingsDao() }
}

val settingsModule = module {
    singleOf(::RoomSettingsRepository) bind SettingsRepository::class
    factoryOf(::ObserveThemeModeUseCase)
    factoryOf(::SetThemeModeUseCase)
    viewModelOf(::SettingsViewModel)
}

val appModule = module {
    viewModelOf(::AppViewModel)
}

/** 플랫폼 모듈(`RoomDatabase.Builder<AppDatabase>` 등)을 받아 전체 모듈 목록을 만든다. */
fun appModules(platformModule: Module): List<Module> =
    listOf(platformModule, coreModule, databaseModule, settingsModule, appModule)
