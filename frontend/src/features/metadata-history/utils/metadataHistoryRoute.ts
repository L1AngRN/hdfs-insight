import type { RouteLocationRaw } from 'vue-router'
import type { HistoryCategory } from '@/features/metadata-history/types/metadataHistory'
import { DEFAULT_HISTORY_LIMIT, normalizeLimit, normalizePath } from '@/features/metadata-history/utils/metadataHistoryFormat'

export function buildMetadataHistoryRoute(
  category: HistoryCategory,
  path: string,
  limit = DEFAULT_HISTORY_LIMIT,
): RouteLocationRaw {
  return {
    name: 'metadata-history',
    query: {
      category,
      path: normalizePath(path),
      limit: String(normalizeLimit(limit)),
    },
  }
}
