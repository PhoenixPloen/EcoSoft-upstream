package com.ecosoft.app.data.drafts

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room row for a report in progress. Statuses are strings so D6 can add
 * retry metadata without a migration of the enum values.
 */
@Entity(
    tableName = "draft_reports",
    indices = [Index("status"), Index("capturedAtEpochMs"), Index("userId")],
)
data class DraftReportEntity(
    @PrimaryKey val clientUuid: String,
    val imagePath: String,
    val thumbPath: String,
    val imageWidth: Int,
    val imageHeight: Int,
    val imageBytes: Long,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyM: Float?,
    val capturedAtEpochMs: Long,
    val categoryId: Int?,
    val categorySlug: String?,
    val severity: String,
    val notes: String,
    val aiLabelsJson: String,
    val aiSuggested: Boolean,
    val status: String,
    val serverReportId: String?,
    val lastError: String?,
    val lastErrorCode: String? = null,
    val attempts: Int = 0,
    val nextAttemptAtEpochMs: Long? = null,
    val userId: String? = null,
    val updatedAtEpochMs: Long,
    val endLatitude: Double? = null,
    val endLongitude: Double? = null,
    @ColumnInfo(defaultValue = "'POINT'") val area: String = "POINT",
)

/** Raw JSON cache for the catalog (`GET /categories`, `GET /streams`). */
@Entity(tableName = "catalog_cache")
data class CatalogCacheEntity(
    @PrimaryKey val cacheKey: String,
    val payload: String,
    val fetchedAtEpochMs: Long,
)
