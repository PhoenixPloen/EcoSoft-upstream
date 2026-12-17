package com.ecosoft.app.domain.model

/** Persisted state of a report in progress (D4-T5, extended by D6). */
enum class DraftStatus {
    DRAFT,
    LOCAL,
    QUEUED,
    SYNCING,
    SYNCED,
    RETRYABLE,
    NEEDS_REVIEW,
    PERMANENT_FAILURE,
}

enum class ReportArea {
    POINT,
    SEGMENT_NEEDS_START,
    SEGMENT,
}

data class ReportDraft(
    val clientUuid: String,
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
    val severity: Severity,
    val notes: String,
    val aiLabels: List<DetectedLabel>,
    val aiSuggested: Boolean,
    val status: DraftStatus,
    val serverReportId: String? = null,
    val lastError: String? = null,
    val lastErrorCode: String? = null,
    val attempts: Int = 0,
    val nextAttemptAtEpochMs: Long? = null,
    /** Owning account, so queues never mix between users (D6). */
    val userId: String? = null,
    val extentEnd: GeoPoint? = null,
    val area: ReportArea = if (extentEnd == null) ReportArea.POINT else ReportArea.SEGMENT,
)

/** Minimal response of `POST /v1/reports` needed by the success screen. */
data class CreatedReport(
    val id: String,
    val status: ReportStatus,
    val priorityLevel: Priority,
    val priorityScore: Double,
    val categoryName: String,
    val categorySlug: String,
    val streamCode: String,
    val imageUrl: String?,
)
