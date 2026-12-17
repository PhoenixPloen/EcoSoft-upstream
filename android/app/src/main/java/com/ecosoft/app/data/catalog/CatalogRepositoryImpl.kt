package com.ecosoft.app.data.catalog

import android.content.Context
import com.ecosoft.app.core.network.CatalogApi
import com.ecosoft.app.core.session.SessionManager
import com.ecosoft.app.data.sync.ConnectivityObserver
import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.core.network.dto.CategoryDto
import com.ecosoft.app.core.network.dto.StreamDto
import com.ecosoft.app.core.network.dto.toDomain
import com.ecosoft.app.data.drafts.CatalogCacheDao
import com.ecosoft.app.data.drafts.CatalogCacheEntity
import com.ecosoft.app.data.auth.AuthRepositoryImpl
import com.ecosoft.app.domain.repository.Catalog
import com.ecosoft.app.domain.repository.CatalogRepository
import javax.inject.Inject
import javax.inject.Singleton
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Network-first catalog with a Room cache so the confirm screen works in
 * airplane mode, including a bundled baseline for the first launch.
 */
@Singleton
class CatalogRepositoryImpl @Inject constructor(
    private val api: CatalogApi,
    private val cache: CatalogCacheDao,
    @ApplicationContext private val context: Context,
    private val sessions: SessionManager,
    private val connectivity: ConnectivityObserver,
) : CatalogRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): Catalog {
        if (!connectivity.isOnline.value || sessions.currentUser.value == null) return localCatalog()
        return try {
            val categoriesResponse = api.categories()
            val streamsResponse = api.streams()
            if (!categoriesResponse.isSuccessful) throw AuthRepositoryImpl.toDomainError(categoriesResponse)
            if (!streamsResponse.isSuccessful) throw AuthRepositoryImpl.toDomainError(streamsResponse)
            val categories = categoriesResponse.body().orEmpty()
            val streams = streamsResponse.body().orEmpty()
            if (categories.isEmpty()) throw DomainError.Server(200, "Catálogo vacío")
            cache.put(
                CatalogCacheEntity(
                    cacheKey = KEY_CATEGORIES,
                    payload = json.encodeToString(ListSerializer(CategoryDto.serializer()), categories),
                    fetchedAtEpochMs = System.currentTimeMillis(),
                ),
            )
            cache.put(
                CatalogCacheEntity(
                    cacheKey = KEY_STREAMS,
                    payload = json.encodeToString(ListSerializer(StreamDto.serializer()), streams),
                    fetchedAtEpochMs = System.currentTimeMillis(),
                ),
            )
            Catalog(
                categories = categories.map { it.toDomain() },
                streams = streams.map { it.toDomain() },
                fromCache = false,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            localCatalog()
        }
    }

    private suspend fun localCatalog(): Catalog = cachedCatalog() ?: withContext(Dispatchers.IO) {
        val payload = context.assets.open("catalogo-residuos.json").bufferedReader().use { it.readText() }
        val catalog = json.decodeFromString<BundledCatalog>(payload)
        Catalog(catalog.categories.map { it.toDomain() }, catalog.streams.map { it.toDomain() }, fromCache = true)
    }

    @Serializable
    private data class BundledCatalog(val categories: List<CategoryDto>, val streams: List<StreamDto>)

    private suspend fun cachedCatalog(): Catalog? {
        val categoriesEntity = cache.get(KEY_CATEGORIES) ?: return null
        val streamsEntity = cache.get(KEY_STREAMS) ?: return null
        return runCatching {
            val categories = json.decodeFromString(
                ListSerializer(CategoryDto.serializer()),
                categoriesEntity.payload,
            )
            val streams = json.decodeFromString(
                ListSerializer(StreamDto.serializer()),
                streamsEntity.payload,
            )
            Catalog(
                categories = categories.map { it.toDomain() },
                streams = streams.map { it.toDomain() },
                fromCache = true,
            )
        }.getOrNull()
    }

    private companion object {
        const val KEY_CATEGORIES = "categories"
        const val KEY_STREAMS = "streams"
    }
}
