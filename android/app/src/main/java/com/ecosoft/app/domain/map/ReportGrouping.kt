package com.ecosoft.app.domain.map

import com.ecosoft.app.domain.model.ReportCategory
import com.ecosoft.app.domain.model.ReportSummary
import com.ecosoft.app.domain.model.StreamInfo
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Month header + its reports, newest first (D5-T6). */
data class ReportMonthGroup(
    val yearMonth: YearMonth,
    val label: String,
    val reports: List<ReportSummary>,
)

/** Catalog section by normative stream, in NTP colour order (D5-T7). */
data class StreamSection(
    val stream: StreamInfo,
    val categories: List<ReportCategory>,
)

object ReportGrouping {
    private val MONTH_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es"))
    private val STREAM_ORDER = listOf(
        "aprovechable",
        "no_aprovechable",
        "organico",
        "peligroso",
        "especial",
    )

    fun byMonth(
        reports: List<ReportSummary>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<ReportMonthGroup> =
        reports
            .groupBy { report ->
                YearMonth.from(Instant.ofEpochMilli(report.capturedAtEpochMs).atZone(zone))
            }
            .toSortedMap(compareByDescending { it })
            .map { (yearMonth, items) ->
                ReportMonthGroup(
                    yearMonth = yearMonth,
                    label = yearMonth.atDay(1).format(MONTH_FORMAT),
                    reports = items.sortedByDescending { it.capturedAtEpochMs },
                )
            }

    fun streamSections(categories: List<ReportCategory>): List<StreamSection> {
        val byCode = categories.groupBy { it.stream.code }
        return STREAM_ORDER.mapNotNull { code ->
            val group = byCode[code].orEmpty()
            if (group.isEmpty()) return@mapNotNull null
            StreamSection(stream = group.first().stream, categories = group)
        }
    }

    /** Human priority phrase used by the detail screen (no formula). */
    fun priorityReason(priority: com.ecosoft.app.domain.model.Priority): String = when (priority) {
        com.ecosoft.app.domain.model.Priority.HIGH ->
            "Prioridad alta por tipo de residuo, severidad y cercanía a zonas sensibles."
        com.ecosoft.app.domain.model.Priority.MEDIUM ->
            "Prioridad media por tipo de residuo, severidad y cercanía a zonas sensibles."
        com.ecosoft.app.domain.model.Priority.LOW ->
            "Prioridad baja: el tipo de residuo y la severidad no son urgentes por ahora."
    }
}
