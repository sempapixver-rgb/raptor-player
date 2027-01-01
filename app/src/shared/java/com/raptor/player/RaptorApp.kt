package com.raptor.player

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

class RaptorApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    /**
     * Cache próprio para as capas: sem ele, cada rolagem baixa e decodifica
     * o mesmo pôster de novo, o que deixa a navegação pesada.
     */
    override fun newImageLoader(): ImageLoader = runCatching {
        ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(160L * 1024 * 1024)
                    .build()
            }
            .crossfade(false)
            .build()
    }.getOrElse {
        // Em sticks com pouco espaço o cache em disco pode falhar: continua
        // funcionando só com memória, sem derrubar o app ao abrir as capas.
        ImageLoader.Builder(this).crossfade(false).build()
    }

    companion object {
        lateinit var instance: RaptorApp
            private set
    }
}
