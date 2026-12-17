package com.ecosoft.app.core.network.dto

import com.ecosoft.app.domain.model.InboxCounts
import com.ecosoft.app.domain.model.NearestZone
import com.ecosoft.app.domain.model.PriorityBreakdown
import com.ecosoft.app.domain.model.SensitiveZone
import com.ecosoft.app.domain.model.ZoneMutation
import kotlinx.serialization.Serializable

@Serializable
data class NearestZoneDto(
    val id: String,
    val name: String = "",
    val type: String = "",
    val distanceToEdgeM: Double? = null,
)

@Serializable
data class PriorityBreakdownDto(
    val configVersion: Int = 1,
    val type: PriorityTypeDto = PriorityTypeDto(),
    val severity: PrioritySeverityDto = PrioritySeverityDto(),
    val proximity: PriorityProximityDto = PriorityProximityDto(),
    val frequency: PriorityFrequencyDto = PriorityFrequencyDto(),
    val total: Double = 0.0,
    val scoreBeforeFloor: Double = 0.0,
    val level: String = "baja",
    val appliedFloor: Boolean = false,
)

@Serializable
data class PriorityTypeDto(
    val categorySlug: String = "",
    val stream: String = "",
    val value: Double = 0.0,
    val weight: Double = 0.0,
)

@Serializable
data class PrioritySeverityDto(
    val value: Int = 1,
    val score: Double = 0.0,
    val weight: Double = 0.0,
)

@Serializable
data class PriorityProximityDto(
    val score: Double = 0.0,
    val weight: Double = 0.0,
    val zoneId: String? = null,
    val zoneName: String? = null,
    val zoneType: String? = null,
    val distanceM: Double? = null,
)

@Serializable
data class PriorityFrequencyDto(
    val activeReports: Int = 1,
    val score: Double = 0.0,
    val weight: Double = 0.0,
)

@Serializable
data class InboxCountsDto(
    val byPriority: ByPriorityDto = ByPriorityDto(),
    val byStatus: ByStatusDto = ByStatusDto(),
)

@Serializable
data class ByPriorityDto(
    val alta: Int = 0,
    val media: Int = 0,
    val baja: Int = 0,
)

@Serializable
data class ByStatusDto(
    val pendiente: Int = 0,
    val en_atencion: Int = 0,
    val resuelto: Int = 0,
)

@Serializable
data class PrioritizedInboxDto(
    val items: List<ReportSummaryDto> = emptyList(),
    val counts: InboxCountsDto = InboxCountsDto(),
    val page: Int = 1,
    val pageSize: Int = 20,
    val total: Int = 0,
)

@Serializable
data class ChangeStatusRequest(
    val status: String,
    val expectedStatus: String? = null,
    val note: String? = null,
)

@Serializable
data class ZoneDto(
    val id: String,
    val name: String,
    val type: String,
    val center: LocationDto,
    val radiusM: Int,
    val weight: Double = 0.5,
    val isActive: Boolean = true,
    val recompute: RecomputeDto? = null,
    val footprint: ZoneFootprintDto? = null,
    val sourceRef: String? = null,
)

@Serializable
data class ZoneFootprintDto(val coordinates: List<List<List<List<Double>>>>)

@Serializable
data class RecomputeDto(
    val queued: Boolean = false,
    val estimatedReports: Int = 0,
)

@Serializable
data class CreateZoneRequest(
    val name: String,
    val type: String,
    val center: CreateZoneCenter,
    val radiusM: Int,
)

@Serializable
data class CreateZoneCenter(val latitude: Double, val longitude: Double)

@Serializable
data class UpdateZoneRequest(
    val name: String? = null,
    val type: String? = null,
    val center: CreateZoneCenter? = null,
    val radiusM: Int? = null,
)

fun NearestZoneDto.toDomain(): NearestZone = NearestZone(
    id = id,
    name = name,
    type = type,
    distanceToEdgeM = distanceToEdgeM,
)

fun PriorityBreakdownDto.toDomain(): PriorityBreakdown = PriorityBreakdown(
    configVersion = configVersion,
    typeValue = type.value,
    typeWeight = type.weight,
    categorySlug = type.categorySlug,
    stream = type.stream,
    severityValue = severity.value,
    severityScore = severity.score,
    severityWeight = severity.weight,
    proximityScore = proximity.score,
    proximityWeight = proximity.weight,
    proximityZoneName = proximity.zoneName,
    proximityDistanceM = proximity.distanceM,
    frequencyActiveReports = frequency.activeReports,
    frequencyScore = frequency.score,
    frequencyWeight = frequency.weight,
    total = total,
    scoreBeforeFloor = scoreBeforeFloor,
    appliedFloor = appliedFloor,
)

fun InboxCountsDto.toDomain(): InboxCounts = InboxCounts(
    high = byPriority.alta,
    medium = byPriority.media,
    low = byPriority.baja,
    pending = byStatus.pendiente,
    inAttention = byStatus.en_atencion,
    resolved = byStatus.resuelto,
)

fun ZoneDto.toDomain(): SensitiveZone = SensitiveZone(
    id = id,
    name = name,
    type = type,
    latitude = center.latitude,
    longitude = center.longitude,
    radiusM = radiusM,
    weight = weight,
    isActive = isActive,
    footprint = footprint?.coordinates.orEmpty(),
    sourceRef = sourceRef,
)

fun ZoneDto.toMutation(): ZoneMutation = ZoneMutation(
    zone = toDomain(),
    estimatedReports = recompute?.estimatedReports,
)
