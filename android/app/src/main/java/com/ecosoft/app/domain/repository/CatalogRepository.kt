package com.ecosoft.app.domain.repository

import com.ecosoft.app.domain.model.ReportCategory
import com.ecosoft.app.domain.model.StreamInfo

data class Catalog(
    val categories: List<ReportCategory>,
    val streams: List<StreamInfo>,
    val fromCache: Boolean,
)

interface CatalogRepository {
    /** @throws com.ecosoft.app.core.network.DomainError when offline with no cache. */
    suspend fun load(): Catalog
}
