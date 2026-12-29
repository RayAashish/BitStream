package app.veyra.player.di

import androidx.room.Room
import app.veyra.player.data.db.VeyraDatabase
import app.veyra.player.data.iptv.ChannelsRepository
import app.veyra.player.data.media.FileManagerHelper
import app.veyra.player.data.media.MediaLibraryRepository
import app.veyra.player.data.media.ThumbnailLoader
import app.veyra.player.data.prefs.UserPreferencesRepository
import app.veyra.player.data.radio.RadioRepository
import app.veyra.player.data.sports.SportsRepository
import app.veyra.player.data.youtube.YouTubeStreamExtractor
import app.veyra.player.engine.SmbProxyServer
import app.veyra.player.engine.VeyraPlayerEngine
import app.veyra.player.ui.library.LibraryViewModel
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import java.util.concurrent.TimeUnit

val appModule = module {
    single {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    single {
        Room.databaseBuilder(
            androidContext(),
            VeyraDatabase::class.java,
            "veyra.db",
        )
            .addMigrations(
                VeyraDatabase.MIGRATION_1_2,
                VeyraDatabase.MIGRATION_2_3,
                VeyraDatabase.MIGRATION_3_4,
            )
            .fallbackToDestructiveMigration(true)
            .build()
    }
    single { get<VeyraDatabase>().playbackDao() }
    single { get<VeyraDatabase>().networkStreamDao() }
    single { get<VeyraDatabase>().channelDao() }
    single { get<VeyraDatabase>().customPlaylistDao() }
    single { get<VeyraDatabase>().radioStationDao() }
    single { get<VeyraDatabase>().recycleBinDao() }

    single { UserPreferencesRepository(androidContext()) }
    single { MediaLibraryRepository(androidContext(), get(), get()) }
    single { FileManagerHelper(androidContext(), get(), get()) }
    single { ThumbnailLoader(androidContext()) }
    single { YouTubeStreamExtractor(get()) }
    single { ChannelsRepository(get(), get(), get()) }
    single { RadioRepository(get(), get()) }
    single { SportsRepository(get()) }

    single { SmbProxyServer() }
    single { VeyraPlayerEngine(androidContext(), get(), get(), get(), get()) }

    viewModel { LibraryViewModel(androidContext(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
}
