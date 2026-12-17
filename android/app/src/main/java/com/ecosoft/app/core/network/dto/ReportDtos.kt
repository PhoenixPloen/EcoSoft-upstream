package com.ecosoft.app.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class UploadRequest(
    val contentType: String,
    val sizeBytes: Long,
)

@Serializable
data class UploadResponse(
    val key: String,
    val uploadUrl: String,
    val method: String = "PUT",
    val headers: Map<String, String> = emptyMap(),
    val expiresAt: String? = null,
)

@Serializable
data class AiLabelDto(
    val text: String,
    val confidence: Float,
)

@Serializable
data class CreateReportRequest(
    val clientUuid: String,
    val categoryId: Int,
    val imageKey: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyM: Float? = null,
    val capturedAt: String,
    val severity: Int,
    val notes: String? = null,
    val aiLabels: List<AiLabelDto> = emptyList(),
    val aiSuggested: Boolean = false,
    val extentEnd: LocationDto? = null,
)

@Serializable
data class ReportStreamDto(
    val code: String,
    val name: String,
    val color: String = "",
    val colorToken: String,
)

@Serializable
data class ReportCategoryDto(
    val id: Int,
    val slug: String,
    val name: String,
    val iconKey: String = "",
    val stream: ReportStreamDto,
)

@Serializable
data class ReportPriorityDto(
    val score: Double = 0.0,
    val level: String = "baja",
    val appliedFloor: Boolean = false,
    val breakdown: PriorityBreakdownDto? = null,
)

@Serializable
data class ReportDto(
    val id: String,
    val status: String = "pendiente",
    val category: ReportCategoryDto,
    val priority: ReportPriorityDto = ReportPriorityDto(),
    val imageUrl: String? = null,
    val thumbUrl: String? = null,
)

fun ReportDto.toCreated(): com.ecosoft.app.domain.model.CreatedReport =
    com.ecosoft.app.domain.model.CreatedReport(
        id = id,
        status = when (status) {
            "en_atencion" -> com.ecosoft.app.domain.model.ReportStatus.IN_ATTENTION
            "resuelto" -> com.ecosoft.app.domain.model.ReportStatus.RESOLVED
            else -> com.ecosoft.app.domain.model.ReportStatus.PENDING
        },
        priorityLevel = when (priority.level) {
            "alta" -> com.ecosoft.app.domain.model.Priority.HIGH
            "media" -> com.ecosoft.app.domain.model.Priority.MEDIUM
            else -> com.ecosoft.app.domain.model.Priority.LOW
        },
        priorityScore = priority.score,
        categoryName = category.name,
        categorySlug = category.slug,
        streamCode = category.stream.code,
        imageUrl = imageUrl,
    )
