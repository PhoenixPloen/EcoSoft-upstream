package com.ecosoft.app.domain.model

/** Operational category from `GET /v1/categories` (RF-10a). */
data class ReportCategory(
    val id: Int,
    val slug: String,
    val name: String,
    val description: String,
    val examples: List<String>,
    val stream: StreamInfo,
    val iconKey: String,
    val defaultSeverity: Severity,
    val typeWeight: Int,
    val referencePriority: Priority,
    val handlingNote: String?,
) {
    /** `peligrosos`, `electronicos` and `escombros` require the handling card. */
    val requiresHandlingNote: Boolean
        get() = stream.code in setOf("peligroso", "especial") && !handlingNote.isNullOrBlank()
}

/** Normative stream as delivered by the API (color story lives in the theme). */
data class StreamInfo(
    val code: String,
    val name: String,
    val color: String,
    val colorToken: String,
    val description: String = "",
    val examples: List<String> = emptyList(),
)

/** On-device ML Kit label (top 5 by confidence). */
data class DetectedLabel(
    val text: String,
    val confidence: Float,
)

/** A category suggestion with the labels that produced it. */
data class CategorySuggestion(
    val categorySlug: String,
    val score: Float,
    val matchedLabels: List<String>,
)
