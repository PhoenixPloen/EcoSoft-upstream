package com.ecosoft.app.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class PageDto<T>(
    val items: List<T> = emptyList(),
    val page: Int = 1,
    val pageSize: Int = 20,
    val total: Int = 0,
)

@Serializable
data class CategoryRefDto(
    val id: Int,
    val slug: String,
    val name: String,
    val iconKey: String = "",
    val stream: StreamDto,
)

@Serializable
data class LocationDto(
    val latitude: Double,
    val longitude: Double,
    val accuracyM: Float? = null,
    val extentEnd: LocationDto? = null,
)

@Serializable
data class RecurrenceDto(
    val clusterId: String? = null,
    val activeCount: Int = 0,
    val windowDays: Int = 30,
)

@Serializable
data class ReportSummaryDto(
    val id: String,
    val thumbUrl: String? = null,
    val category: CategoryRefDto,
    val priority: ReportPriorityDto = ReportPriorityDto(),
    val status: String = "pendiente",
    val location: LocationDto,
    val capturedAt: String,
    val recurrence: RecurrenceDto? = null,
    val distanceToNearestZoneM: Double? = null,
    val nearestZone: NearestZoneDto? = null,
)

@Serializable
data class StatusEventDto(
    val id: String? = null,
    val fromStatus: String? = null,
    val toStatus: String,
    val note: String? = null,
    val createdAt: String,
    val changedBy: String? = null,
    val categoryChange: CategoryChangeDto? = null,
)

@Serializable
data class CategorySnapshotDto(val id: Int, val name: String)

@Serializable
data class CategoryChangeDto(
    val previousCategory: CategorySnapshotDto,
    val newCategory: CategorySnapshotDto,
    val previousPriorityScore: Double,
    val newPriorityScore: Double,
)

@Serializable
data class CorrectReportCategoryRequest(val categoryId: Int, val expectedCategoryId: Int)

@Serializable
data class ClusterDto(
    val id: String,
    val centroid: LocationDto? = null,
    val radiusM: Int = 75,
    val reportCount: Int = 0,
    val activeCount: Int = 0,
)

@Serializable
data class ReportDetailDto(
    val id: String,
    val category: CategoryRefDto,
    val imageUrl: String? = null,
    val thumbUrl: String? = null,
    val location: LocationDto,
    val capturedAt: String,
    val severity: Int = 2,
    val status: String = "pendiente",
    val priority: ReportPriorityDto = ReportPriorityDto(),
    val recurrence: RecurrenceDto? = null,
    val distanceToNearestZoneM: Double? = null,
    val aiLabels: List<AiLabelDto> = emptyList(),
    val aiSuggested: Boolean = false,
    val cluster: ClusterDto? = null,
    val createdAt: String? = null,
    val resolvedAt: String? = null,
    val notes: String? = null,
    val statusHistory: List<StatusEventDto> = emptyList(),
    val nearestZone: NearestZoneDto? = null,
    val canEditCategory: Boolean = false,
)

fun CategoryRefDto.toDomain(): com.ecosoft.app.domain.model.CategoryRef =
    com.ecosoft.app.domain.model.CategoryRef(
        id = id,
        slug = slug,
        name = name,
        iconKey = iconKey,
        stream = stream.toDomain(),
    )

fun LocationDto.toDomain(): com.ecosoft.app.domain.model.GeoPoint =
    com.ecosoft.app.domain.model.GeoPoint(
        latitude = latitude,
        longitude = longitude,
        accuracyM = accuracyM,
        capturedAtEpochMs = 0,
    )

fun statusToDomain(value: String): com.ecosoft.app.domain.model.ReportStatus = when (value) {
    "en_atencion" -> com.ecosoft.app.domain.model.ReportStatus.IN_ATTENTION
    "resuelto" -> com.ecosoft.app.domain.model.ReportStatus.RESOLVED
    else -> com.ecosoft.app.domain.model.ReportStatus.PENDING
}

fun priorityToDomain(value: String): com.ecosoft.app.domain.model.Priority = when (value) {
    "alta" -> com.ecosoft.app.domain.model.Priority.HIGH
    "media" -> com.ecosoft.app.domain.model.Priority.MEDIUM
    else -> com.ecosoft.app.domain.model.Priority.LOW
}

fun ReportSummaryDto.toReportSummary(mediaUrl: (String?) -> String?): com.ecosoft.app.domain.model.ReportSummary =
    com.ecosoft.app.domain.model.ReportSummary(
        id = id,
        thumbUrl = mediaUrl(thumbUrl),
        category = category.toDomain(),
        priority = priorityToDomain(priority.level),
        priorityScore = priority.score,
        status = statusToDomain(status),
        location = location.toDomain(),
        extentEnd = location.extentEnd?.toDomain(),
        capturedAtEpochMs = parseInstant(capturedAt),
        activeCount = recurrence?.activeCount ?: 0,
        distanceToNearestZoneM = distanceToNearestZoneM,
        nearestZone = nearestZone?.toDomain(),
        breakdown = priority.breakdown?.toDomain(),
    )

fun ReportDetailDto.toReportDetail(mediaUrl: (String?) -> String?): com.ecosoft.app.domain.model.ReportDetail =
    com.ecosoft.app.domain.model.ReportDetail(
        id = id,
        category = category.toDomain(),
        imageUrl = mediaUrl(imageUrl),
        thumbUrl = mediaUrl(thumbUrl),
        location = location.toDomain(),
        extentEnd = location.extentEnd?.toDomain(),
        capturedAtEpochMs = parseInstant(capturedAt),
        createdAtEpochMs = createdAt?.let(::parseInstant),
        severity = severityToDomain(severity),
        status = statusToDomain(status),
        priority = priorityToDomain(priority.level),
        priorityScore = priority.score,
        activeCount = recurrence?.activeCount ?: cluster?.activeCount ?: 0,
        clusterRadiusM = cluster?.radiusM ?: 75,
        aiLabels = aiLabels.map { com.ecosoft.app.domain.model.DetectedLabel(it.text, it.confidence) },
        aiSuggested = aiSuggested,
        canEditCategory = canEditCategory,
        notes = notes,
        timeline = statusHistory.map { event ->
            com.ecosoft.app.domain.model.StatusEvent(
                toStatus = statusToDomain(event.toStatus),
                fromStatus = event.fromStatus?.let(::statusToDomain),
                note = event.note,
                createdAtEpochMs = parseInstant(event.createdAt),
                changedBy = event.changedBy,
                categoryChange = event.categoryChange?.let { change ->
                    com.ecosoft.app.domain.model.CategoryChange(
                        previousName = change.previousCategory.name,
                        newName = change.newCategory.name,
                        previousPriorityScore = change.previousPriorityScore,
                        newPriorityScore = change.newPriorityScore,
                    )
                },
            )
        },
        nearestZone = nearestZone?.toDomain(),
        breakdown = priority.breakdown?.toDomain(),
    )

internal fun parseInstant(value: String): Long =
    runCatching { java.time.Instant.parse(value).toEpochMilli() }.getOrDefault(0L)

fun severityToDomain(value: Int): com.ecosoft.app.domain.model.Severity = when (value) {
    3 -> com.ecosoft.app.domain.model.Severity.HIGH
    1 -> com.ecosoft.app.domain.model.Severity.LOW
    else -> com.ecosoft.app.domain.model.Severity.MEDIUM
}
