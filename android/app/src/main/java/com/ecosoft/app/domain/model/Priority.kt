package com.ecosoft.app.domain.model

/** Server-calculated priority. The client only renders it (ADR-04). */
enum class Priority(val label: String, val contentDescription: String) {
    HIGH(label = "Alta", contentDescription = "Prioridad alta"),
    MEDIUM(label = "Media", contentDescription = "Prioridad media"),
    LOW(label = "Baja", contentDescription = "Prioridad baja"),
}
