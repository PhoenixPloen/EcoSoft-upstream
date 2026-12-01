import { query } from '../../db/pool.js';
import type { CategoryRecord, StreamRecord } from '../reports/types.js';

/**
 * Read model for the normative streams and operational categories. The catalog
 * is the source of truth for `type_weight`; the reports service reads it inside
 * the creation transaction and never trusts a client-provided weight.
 */
export interface CatalogRepository {
  listCategories(includeInactive?: boolean): Promise<CategoryRecord[]>;
  getCategoryById(id: number): Promise<CategoryRecord | null>;
  listStreams(): Promise<StreamRecord[]>;
}

export interface CategoryForPriority {
  readonly id: number;
  readonly slug: string;
  readonly stream: string;
  readonly typeWeight: number;
  readonly isActive: boolean;
}

interface RawCategoryRow {
  readonly id: number;
  readonly slug: string;
  readonly name: string;
  readonly description: string;
  readonly examples: string[];
  readonly icon_key: string;
  readonly default_severity: number;
  readonly type_weight: number;
  readonly handling_note: string | null;
  readonly sort_order: number;
  readonly is_active: boolean;
  readonly stream_code: string;
  readonly stream_name: string;
  readonly color_label: string;
  readonly color_token: string;
  readonly stream_description: string;
  readonly stream_examples: string[];
}

interface RawStreamRow {
  readonly code: string;
  readonly name: string;
  readonly color_label: string;
  readonly color_token: string;
  readonly description: string;
  readonly examples: string[];
}

export const CATEGORY_SELECT = `c.id,
       c.slug,
       c.name,
       c.description,
       c.examples,
       c.icon_key,
       c.default_severity,
       c.type_weight,
       c.handling_note,
       c.sort_order,
       c.is_active,
       s.code AS stream_code,
       s.name AS stream_name,
       s.color_label,
       s.color_token,
       s.description AS stream_description,
       s.examples AS stream_examples`;

export function mapCategoryRow(row: RawCategoryRow): CategoryRecord {
  return {
    id: row.id,
    slug: row.slug,
    name: row.name,
    description: row.description,
    examples: row.examples ?? [],
    stream: {
      code: row.stream_code,
      name: row.stream_name,
      color: row.color_label,
      colorToken: row.color_token,
      description: row.stream_description,
      examples: row.stream_examples ?? [],
    },
    iconKey: row.icon_key,
    defaultSeverity: row.default_severity,
    typeWeight: row.type_weight,
    handlingNote: row.handling_note,
    sortOrder: row.sort_order,
    isActive: row.is_active,
  };
}

export class PgCatalogRepository implements CatalogRepository {
  async listCategories(includeInactive = false): Promise<CategoryRecord[]> {
    const result = await query<RawCategoryRow>(
      `SELECT ${CATEGORY_SELECT}
       FROM categories c
       JOIN waste_streams s ON s.code = c.stream
       ${includeInactive ? '' : 'WHERE c.is_active'}
       ORDER BY c.sort_order, c.id`,
    );
    return result.rows.map(mapCategoryRow);
  }

  async getCategoryById(id: number): Promise<CategoryRecord | null> {
    const result = await query<RawCategoryRow>(
      `SELECT ${CATEGORY_SELECT}
       FROM categories c
       JOIN waste_streams s ON s.code = c.stream
       WHERE c.id = $1`,
      [id],
    );
    const row = result.rows[0];
    return row === undefined ? null : mapCategoryRow(row);
  }

  async listStreams(): Promise<StreamRecord[]> {
    const result = await query<RawStreamRow>(
      `SELECT code, name, color_label, color_token, description, examples
       FROM waste_streams
       ORDER BY sort_order, code`,
    );
    return result.rows.map((row) => ({
      code: row.code,
      name: row.name,
      color: row.color_label,
      colorToken: row.color_token,
      description: row.description,
      examples: row.examples ?? [],
    }));
  }
}
