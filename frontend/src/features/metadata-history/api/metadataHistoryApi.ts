import { request } from '@/shared/api/request'
import type { ApiResponse } from '@/shared/types/api'
import type {
  HistoryCategory,
  MetadataHistoryEntry,
} from '@/features/metadata-history/types/metadataHistory'

const ENDPOINTS: Record<HistoryCategory, string> = {
  file: '/metadata/history/file',
  directory: '/metadata/history/directory',
  log: '/metadata/history/log',
}

export async function getHistory(
  category: HistoryCategory,
  path: string,
  limit = 20,
): Promise<MetadataHistoryEntry[]> {
  const response = await request.get<ApiResponse<MetadataHistoryEntry[]>>(ENDPOINTS[category], {
    params: { path, limit },
  })
  const body = response.data
  if (!body.success || !body.data) {
    throw new Error(body.message)
  }
  return body.data
}
