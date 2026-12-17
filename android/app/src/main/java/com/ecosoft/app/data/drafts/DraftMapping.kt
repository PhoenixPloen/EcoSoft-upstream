package com.ecosoft.app.data.drafts

import com.ecosoft.app.domain.model.DetectedLabel
import com.ecosoft.app.domain.model.DraftStatus
import com.ecosoft.app.domain.model.ReportDraft
import com.ecosoft.app.domain.model.ReportArea
import com.ecosoft.app.domain.model.Severity

/** Pure entity <-> domain mapping, unit tested without Room. */
object DraftMapping {
    fun toEntity(draft: ReportDraft, now: Long = System.currentTimeMillis()): DraftReportEntity =
        DraftReportEntity(
            clientUuid = draft.clientUuid,
            imagePath = draft.imagePath,
            thumbPath = draft.thumbPath,
            imageWidth = draft.imageWidth,
            imageHeight = draft.imageHeight,
            imageBytes = draft.imageBytes,
            latitude = draft.latitude,
            longitude = draft.longitude,
            accuracyM = draft.accuracyM,
            capturedAtEpochMs = draft.capturedAtEpochMs,
            categoryId = draft.categoryId,
            categorySlug = draft.categorySlug,
            severity = draft.severity.name,
            notes = draft.notes,
            aiLabelsJson = encodeLabels(draft.aiLabels),
            aiSuggested = draft.aiSuggested,
            status = draft.status.name,
            serverReportId = draft.serverReportId,
            lastError = draft.lastError,
            lastErrorCode = draft.lastErrorCode,
            attempts = draft.attempts,
            nextAttemptAtEpochMs = draft.nextAttemptAtEpochMs,
            userId = draft.userId,
            updatedAtEpochMs = now,
            endLatitude = draft.extentEnd?.latitude,
            endLongitude = draft.extentEnd?.longitude,
            area = draft.area.name,
        )

    fun toDomain(entity: DraftReportEntity): ReportDraft = ReportDraft(
        clientUuid = entity.clientUuid,
        imagePath = entity.imagePath,
        thumbPath = entity.thumbPath,
        imageWidth = entity.imageWidth,
        imageHeight = entity.imageHeight,
        imageBytes = entity.imageBytes,
        latitude = entity.latitude,
        longitude = entity.longitude,
        accuracyM = entity.accuracyM,
        capturedAtEpochMs = entity.capturedAtEpochMs,
        categoryId = entity.categoryId,
        categorySlug = entity.categorySlug,
        severity = runCatching { Severity.valueOf(entity.severity) }.getOrDefault(Severity.MEDIUM),
        notes = entity.notes,
        aiLabels = decodeLabels(entity.aiLabelsJson),
        aiSuggested = entity.aiSuggested,
        status = runCatching { DraftStatus.valueOf(entity.status) }.getOrDefault(DraftStatus.DRAFT),
        serverReportId = entity.serverReportId,
        lastError = entity.lastError,
        lastErrorCode = entity.lastErrorCode,
        attempts = entity.attempts,
        nextAttemptAtEpochMs = entity.nextAttemptAtEpochMs,
        userId = entity.userId,
        extentEnd = if (entity.endLatitude != null && entity.endLongitude != null) {
            com.ecosoft.app.domain.model.GeoPoint(entity.endLatitude, entity.endLongitude, null, 0)
        } else null,
        area = if (entity.endLatitude != null && entity.endLongitude != null) {
            ReportArea.SEGMENT
        } else {
            runCatching { ReportArea.valueOf(entity.area) }.getOrDefault(ReportArea.POINT)
        },
    )

    fun encodeLabels(labels: List<DetectedLabel>): String =
        labels.joinToString(prefix = "[", postfix = "]") { label ->
            """{"text":${quote(label.text)},"confidence":${label.confidence}}"""
        }

    fun decodeLabels(json: String): List<DetectedLabel> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            Regex("""\{"text":"((?:[^"\\]|\\.)*)","confidence":([0-9.]+)\}""")
                .findAll(json)
                .map { match ->
                    DetectedLabel(
                        text = match.groupValues[1].replace("\\\"", "\""),
                        confidence = match.groupValues[2].toFloat(),
                    )
                }
                .toList()
        }.getOrDefault(emptyList())
    }

    private fun quote(value: String): String =
        "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}
