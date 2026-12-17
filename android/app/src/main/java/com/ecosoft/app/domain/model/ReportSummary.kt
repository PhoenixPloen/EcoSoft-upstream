package com.ecosoft.app.domain.model

/** Category as embedded in report payloads (no operational weight data). */
data class CategoryRef(
    val id: Int,
    val slug: String,
    val name: String,
    val iconKey: String,
    val stream: StreamInfo,
)

/** Row shown on the map, home and "Mis reportes". */
data class ReportSummary(
    val id: String,
    val thumbUrl: String?,
    val category: CategoryRef,
    val priority: Priority,
    val priorityScore: Double,
    val status: ReportStatus,
    val location: GeoPoint,
    val capturedAtEpochMs: Long,
    val activeCount: Int,
    val distanceToNearestZoneM: Double?,
    val nearestZone: NearestZone? = null,
    val breakdown: PriorityBreakdown? = null,
    val extentEnd: GeoPoint? = null,
)

/** Full detail (RF-08/RF-09). No citizen identity is ever present. */
data class ReportDetail(
    val id: String,
    val category: CategoryRef,
    val imageUrl: String?,
    val thumbUrl: String?,
    val location: GeoPoint,
    val capturedAtEpochMs: Long,
    val createdAtEpochMs: Long?,
    val severity: Severity,
    val status: ReportStatus,
    val priority: Priority,
    val priorityScore: Double,
    val activeCount: Int,
    val clusterRadiusM: Int,
    val aiLabels: List<DetectedLabel>,
    val aiSuggested: Boolean,
    val notes: String?,
    val timeline: List<StatusEvent>,
    val nearestZone: NearestZone? = null,
    val breakdown: PriorityBreakdown? = null,
    val extentEnd: GeoPoint? = null,
    val canEditCategory: Boolean = false,
)

data class StatusEvent(
    val toStatus: ReportStatus,
    val fromStatus: ReportStatus?,
    val note: String?,
    val createdAtEpochMs: Long,
    val changedBy: String? = null,
    val categoryChange: CategoryChange? = null,
)

data class CategoryChange(
    val previousName: String,
    val newName: String,
    val previousPriorityScore: Double,
    val newPriorityScore: Double,
)

data class ReportPage(
    val items: List<ReportSummary>,
    val page: Int,
    val pageSize: Int,
    val total: Int,
)

/** Items returned by the map/list endpoints plus the "too many" state. */
data class ReportQueryResult(
    val reports: List<ReportSummary>,
    val total: Int,
    val tooMany: Boolean,
)
