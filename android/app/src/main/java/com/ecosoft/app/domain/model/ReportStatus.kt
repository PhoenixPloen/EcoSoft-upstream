package com.ecosoft.app.domain.model

enum class ReportStatus(val label: String) {
    PENDING(label = "Pendiente"),
    IN_ATTENTION(label = "En atención"),
    RESOLVED(label = "Resuelto"),
}
