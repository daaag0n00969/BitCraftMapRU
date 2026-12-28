package io.bitcraftmap.ru

import android.app.Application
import androidx.room.Room
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import io.bitcraftmap.ru.data.BitCraftHttp
import io.bitcraftmap.ru.data.SettingsStore
import io.bitcraftmap.ru.data.TileCache
import io.bitcraftmap.ru.data.WorldRepository
import io.bitcraftmap.ru.data.db.AppDatabase
import io.bitcraftmap.ru.update.UpdateManager

class BitCraftApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(context: android.content.Context): ImageLoader {
        return ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { container.http.client })) }
            .build()
    }
}

class AppContainer(app: Application) {
    val http = BitCraftHttp(app.cacheDir)
    val tiles = TileCache(http, app.cacheDir)
    val repository = WorldRepository(app, http)
    val settings = SettingsStore(app)
    val database = Room.databaseBuilder(app, AppDatabase::class.java, "bitcraftmap.db").build()
    val updates = UpdateManager(app, http)
}
