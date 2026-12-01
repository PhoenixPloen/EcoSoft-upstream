package com.ecosoft.app.data.catalog

import com.ecosoft.app.core.network.CatalogApi
import com.ecosoft.app.core.network.DomainError
import com.ecosoft.app.core.network.dto.CategoryDto
import com.ecosoft.app.core.network.dto.StreamDto
import com.ecosoft.app.core.network.dto.toDomain
import com.ecosoft.app.data.drafts.CatalogCacheDao
import com.ecosoft.app.data.drafts.CatalogCacheEntity
import com.ecosoft.app.data.auth.AuthRepositoryImpl
import com.ecosoft.app.domain.repository.Catalog
import com.ecosoft.app.domain.repository.CatalogRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Network-first catalog with a Room cache so the confirm screen works in
 * airplane mode once the catalog has been seen (D4-T3).
 */
@Singleton
class CatalogRepositoryImpl @Inject constructor(
    private val api: CatalogApi,
    private val cache: CatalogCacheDao,
) : CatalogRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): Catalog {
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
        } catch (error: Throwable) {
            val cached = cachedCatalog() ?: throw when (error) {
                is DomainError -> error
                is IOException -> DomainError.Network
                else -> DomainError.Unexpected(error)
            }
            cached
        }
    }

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
