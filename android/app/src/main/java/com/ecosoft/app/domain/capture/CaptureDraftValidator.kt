package com.ecosoft.app.domain.capture

import com.ecosoft.app.domain.model.ReportDraft
import com.ecosoft.app.domain.model.ReportArea

/** Field-level validation for the confirm screen (D4-T10). */
object CaptureDraftValidator {
    const val MAX_NOTES = 280

    fun validateCategory(categoryId: Int?): String? =
        if (categoryId == null) "Elige el tipo de residuo" else null

    fun validateLocation(latitude: Double?, longitude: Double?): String? = when {
        latitude == null || longitude == null -> "Marca en el mapa el lugar del reporte"
        latitude !in -90.0..90.0 || longitude !in -180.0..180.0 -> "La ubicación no es válida"
        else -> null
    }

    fun validateNotes(notes: String): String? =
        if (notes.length > MAX_NOTES) "Máximo $MAX_NOTES caracteres" else null

    fun validateArea(draft: ReportDraft): String? = when (draft.area) {
        ReportArea.POINT -> validateLocation(draft.latitude, draft.longitude)
        ReportArea.SEGMENT_NEEDS_START -> "Marca el inicio del tramo"
        ReportArea.SEGMENT -> when {
            validateLocation(draft.latitude, draft.longitude) != null -> "Marca el inicio del tramo"
            validateLocation(draft.extentEnd?.latitude, draft.extentEnd?.longitude) != null -> "Marca el fin del tramo"
            else -> null
        }
    }

    fun firstError(draft: ReportDraft): String? =
        validateCategory(draft.categoryId)
            ?: validateArea(draft)
            ?: validateNotes(draft.notes)
}
