package com.ecosoft.app.domain.model

/** Most influential sensitive zone for a report (D7). */
data class NearestZone(
    val id: String,
    val name: String,
    val type: String,
    val distanceToEdgeM: Double?,
)

/** Versioned priority breakdown returned by the server (D3/D7). */
data class PriorityBreakdown(
    val configVersion: Int,
    val typeValue: Double,
    val typeWeight: Double,
    val categorySlug: String,
    val stream: String,
    val severityValue: Int,
    val severityScore: Double,
    val severityWeight: Double,
    val proximityScore: Double,
    val proximityWeight: Double,
    val proximityZoneName: String?,
    val proximityDistanceM: Double?,
    val frequencyActiveReports: Int,
    val frequencyScore: Double,
    val frequencyWeight: Double,
    val total: Double,
    val scoreBeforeFloor: Double,
    val appliedFloor: Boolean,
)

data class InboxCounts(
    val high: Int = 0,
    val medium: Int = 0,
    val low: Int = 0,
    val pending: Int = 0,
    val inAttention: Int = 0,
    val resolved: Int = 0,
) {
    val totalHighMedLow: Int get() = high + medium + low
}

data class PrioritizedPage(
    val items: List<ReportSummary>,
    val counts: InboxCounts,
    val page: Int,
    val pageSize: Int,
    val total: Int,
)

/** Municipal inbox filters; empty sets mean "all". */
data class MunicipalFilters(
    val priorities: Set<Priority> = emptySet(),
    val statuses: Set<ReportStatus> = setOf(ReportStatus.PENDING, ReportStatus.IN_ATTENTION),
    val streams: Set<String> = emptySet(),
    val categoryId: Int? = null,
    val fromEpochMs: Long? = null,
    val toEpochMs: Long? = null,
    val zoneId: String? = null,
) {
    /** Number of groups with an explicit filter (status default does not count). */
    val activeCount: Int
        get() = listOfNotNull(
            priorities.takeIf { it.isNotEmpty() },
            statuses.takeIf { it != setOf(ReportStatus.PENDING, ReportStatus.IN_ATTENTION) },
            streams.takeIf { it.isNotEmpty() },
            categoryId,
            fromEpochMs,
            toEpochMs,
            zoneId,
        ).size
}

data class SensitiveZone(
    val id: String,
    val name: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val radiusM: Int,
    val weight: Double,
    val isActive: Boolean,
    val footprint: List<List<List<List<Double>>>> = emptyList(),
    val sourceRef: String? = null,
) {
    val isSanMarcosPilot: Boolean get() = sourceRef == "osm:relation/6252388"

    companion object {
        const val TYPE_SCHOOL = "colegio"
        const val TYPE_WATER = "cuerpo_agua"
        const val TYPE_HEALTH = "centro_salud"
        const val TYPE_OTHER = "otro"

        fun typeLabel(type: String): String = when (type) {
            TYPE_SCHOOL -> "Institución educativa"
            TYPE_WATER -> "Cuerpo de agua"
            TYPE_HEALTH -> "Centro de salud"
            else -> "Otro receptor"
        }

        fun weightFor(type: String): Double = when (type) {
            TYPE_SCHOOL -> 0.9
            TYPE_WATER -> 1.0
            TYPE_HEALTH -> 0.8
            else -> 0.6
        }
    }
}

data class ZoneMutation(
    val zone: SensitiveZone,
    val estimatedReports: Int?,
)
