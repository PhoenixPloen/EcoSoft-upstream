import type { PriorityBreakdown, PriorityResult } from '../priority/priority.service.js';
import type { PriorityLevel } from '../priority/priority.config.js';

/** Shared domain types for the D3 reports/catalog/zones API. */

export type ReportStatus = 'pendiente' | 'en_atencion' | 'resuelto';

export const ACTIVE_STATUSES: readonly ReportStatus[] = ['pendiente', 'en_atencion'];

export interface AiLabel {
  readonly text: string;
  readonly confidence: number;
}

export interface StreamSummary {
  readonly code: string;
  readonly name: string;
  readonly color: string;
  readonly colorToken: string;
}

export interface StreamRecord extends StreamSummary {
  readonly description: string;
  readonly examples: readonly string[];
}

export interface CategoryRecord {
  readonly id: number;
  readonly slug: string;
  readonly name: string;
  readonly description: string;
  readonly examples: readonly string[];
  readonly stream: StreamRecord;
  readonly iconKey: string;
  readonly defaultSeverity: number;
  readonly typeWeight: number;
  readonly handlingNote: string | null;
  readonly sortOrder: number;
  readonly isActive: boolean;
}

export interface ClusterSummary {
  readonly id: string;
  readonly centroid: { readonly latitude: number; readonly longitude: number };
  readonly radiusM: number;
  readonly reportCount: number;
  readonly activeCount: number;
  readonly firstSeenAt: Date;
  readonly lastSeenAt: Date;
}

export interface Coordinates {
  readonly latitude: number;
  readonly longitude: number;
}

export interface ReportRecord {
  readonly id: string;
  readonly userId: string;
  readonly clientUuid: string;
  readonly category: CategoryRecord;
  readonly imageKey: string;
  readonly thumbKey: string;
  readonly imageWidth: number;
  readonly imageHeight: number;
  readonly imageBytes: number;
  readonly latitude: number;
  readonly longitude: number;
  readonly accuracyM: number | null;
  readonly extentEnd?: Coordinates;
  readonly capturedAt: Date;
  readonly severity: number;
  readonly notes: string | null;
  readonly aiLabels: readonly AiLabel[];
  readonly aiSuggested: boolean;
  readonly status: ReportStatus;
  readonly priorityScore: number;
  readonly priorityLevel: PriorityLevel;
  readonly priorityBreakdown: PriorityBreakdown;
  readonly cluster: ClusterSummary | null;
  readonly distanceToNearestZoneM: number | null;
  readonly createdAt: Date;
  readonly updatedAt: Date;
  readonly resolvedAt: Date | null;
}

export interface CategoryChange {
  readonly previousCategory: { readonly id: number; readonly name: string };
  readonly newCategory: { readonly id: number; readonly name: string };
  readonly previousPriorityScore: number;
  readonly newPriorityScore: number;
}

export interface HistoryRecord {
  readonly id: string;
  readonly reportId: string;
  readonly fromStatus: string | null;
  readonly toStatus: ReportStatus;
  readonly changedBy: string;
  readonly note: string | null;
  readonly categoryChange?: CategoryChange;
  readonly createdAt: Date;
}

export interface BBox {
  readonly minLng: number;
  readonly minLat: number;
  readonly maxLng: number;
  readonly maxLat: number;
}

export interface PriorityEvaluation {
  readonly result: PriorityResult;
  readonly zones: readonly {
    readonly id: string;
    readonly name: string;
    readonly type: string;
    readonly weight: number;
    readonly distanceM: number;
  }[];
  readonly activeReports: number;
}

export interface ZoneFootprint {
  readonly type: 'MultiPolygon';
  readonly coordinates: number[][][][];
}

export interface ZoneRecord {
  readonly footprint?: ZoneFootprint;
  readonly sourceRef?: string;
  readonly id: string;
  readonly name: string;
  readonly type: ZoneType;
  readonly latitude: number;
  readonly longitude: number;
  readonly radiusM: number;
  readonly weight: number;
  readonly isActive: boolean;
  readonly createdBy: string | null;
  readonly createdAt: Date;
  readonly updatedAt: Date;
}

export type ZoneType = 'colegio' | 'cuerpo_agua' | 'centro_salud' | 'otro';

export const ZONE_WEIGHTS: Readonly<Record<ZoneType, number>> = {
  cuerpo_agua: 1.0,
  colegio: 0.9,
  centro_salud: 0.8,
  otro: 0.6,
};

export function zoneWeightFor(type: ZoneType): number {
  return ZONE_WEIGHTS[type];
}

export type { PriorityBreakdown, PriorityLevel };
