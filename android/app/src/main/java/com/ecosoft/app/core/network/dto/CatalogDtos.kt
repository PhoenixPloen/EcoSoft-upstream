package com.ecosoft.app.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class StreamDto(
    val code: String,
    val name: String,
    val color: String = "",
    val colorToken: String,
    val description: String = "",
    val examples: List<String> = emptyList(),
)

@Serializable
data class CategoryDto(
    val id: Int,
    val slug: String,
    val name: String,
    val description: String,
    val examples: List<String> = emptyList(),
    val stream: StreamDto,
    val iconKey: String,
    val defaultSeverity: Int,
    val typeWeight: Int,
    val referencePriority: String,
    val handlingNote: String? = null,
)

fun StreamDto.toDomain(): com.ecosoft.app.domain.model.StreamInfo =
    com.ecosoft.app.domain.model.StreamInfo(
        code = code,
        name = name,
        color = color,
        colorToken = colorToken,
        description = description,
        examples = examples,
    )

fun CategoryDto.toDomain(): com.ecosoft.app.domain.model.ReportCategory =
    com.ecosoft.app.domain.model.ReportCategory(
        id = id,
        slug = slug,
        name = name,
        description = description,
        examples = examples,
        stream = stream.toDomain(),
        iconKey = iconKey,
        defaultSeverity = when (defaultSeverity) {
            3 -> com.ecosoft.app.domain.model.Severity.HIGH
            1 -> com.ecosoft.app.domain.model.Severity.LOW
            else -> com.ecosoft.app.domain.model.Severity.MEDIUM
        },
        typeWeight = typeWeight,
        referencePriority = when (referencePriority) {
            "alta" -> com.ecosoft.app.domain.model.Priority.HIGH
            "media" -> com.ecosoft.app.domain.model.Priority.MEDIUM
            else -> com.ecosoft.app.domain.model.Priority.LOW
        },
        handlingNote = handlingNote,
    )
