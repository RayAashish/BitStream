package app.veyra.player.di

import androidx.room.Room
import app.veyra.player.data.db.VeyraDatabase
import app.veyra.player.data.media.MediaLibraryRepository
import app.veyra.player.data.media.ThumbnailLoader
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.engine.SmbProxyServer
import app.veyra.player.engine.VeyraPlayerEngine
import app.veyra.player.ui.library.LibraryViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single {
        Room.databaseBuilder(
            androidContext(),
            VeyraDatabase::class.java,
            "veyra.db",
        ).fallbackToDestructiveMigration(true).build()
    }
    single { get<VeyraDatabase>().playbackDao() }
    single { get<VeyraDatabase>().networkStreamDao() }

    single { UserPreferencesRepository(androidContext()) }
    single { MediaLibraryRepository(androidContext(), get()) }
    single { ThumbnailLoader(androidContext()) }

    single { SmbProxyServer() }
    single { VeyraPlayerEngine(androidContext(), get(), get(), get()) }

    viewModel { LibraryViewModel(androidContext(), get(), get(), get(), get(), get()) }
}
