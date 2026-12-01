package com.ecosoft.app.domain.capture

import com.ecosoft.app.domain.model.ReportDraft

/** Field-level validation for the confirm screen (D4-T10). */
object CaptureDraftValidator {
    const val MAX_NOTES = 280

    fun validateCategory(categoryId: Int?): String? =
        if (categoryId == null) "Elige el tipo de residuo" else null

    fun validateLocation(latitude: Double?, longitude: Double?): String? = when {
        latitude == null || longitude == null -> "Necesitamos tu ubicación para priorizar el reporte"
        !latitude.isFinite() || !longitude.isFinite() -> "La ubicación no es válida"
        else -> null
    }

    fun validateNotes(notes: String): String? =
        if (notes.length > MAX_NOTES) "Máximo $MAX_NOTES caracteres" else null

    fun firstError(draft: ReportDraft): String? =
        validateCategory(draft.categoryId)
            ?: validateLocation(draft.latitude, draft.longitude)
            ?: validateNotes(draft.notes)
}
