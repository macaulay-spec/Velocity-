package com.velocity.ui.common

import android.content.Context
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PosterPrefetcher @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun enqueue(urls: Iterable<String?>) {
        urls.asSequence()
            .filterNotNull()
            .filter { it.startsWith("https://") }
            .distinct()
            .take(MAX_PREFETCH_ITEMS)
            .forEach { url ->
                context.imageLoader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .size(PREFETCH_WIDTH, PREFETCH_HEIGHT)
                        .build(),
                )
            }
    }

    private companion object {
        const val MAX_PREFETCH_ITEMS = 48
        const val PREFETCH_WIDTH = 360
        const val PREFETCH_HEIGHT = 540
    }
}
