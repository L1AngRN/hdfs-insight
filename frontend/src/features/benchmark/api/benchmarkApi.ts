import { request } from '@/shared/api/request'
import type { ApiResponse } from '@/shared/types/api'
import type { BenchmarkRequest, BenchmarkResponse } from '@/features/benchmark/types/benchmark'
import type { MetadataHistoryEntry } from '@/features/metadata-history/types/metadataHistory'

export async function runLogLevelBenchmark(payload: BenchmarkRequest): Promise<BenchmarkResponse> {
  const response = await request.post<ApiResponse<BenchmarkResponse>>(
    '/benchmark/log-level',
    payload,
    {
      timeout: 15 * 60 * 1000,
    },
  )
  const body = response.data
  if (!body.success || !body.data) {
    throw new Error(body.message)
  }
  return body.data
}

export async function getBenchmark(benchmarkId: string): Promise<BenchmarkResponse> {
  const response = await request.get<ApiResponse<BenchmarkResponse>>(
    `/benchmark/${encodeURIComponent(benchmarkId)}`,
  )
  const body = response.data
  if (!body.success || !body.data) {
    throw new Error(body.message)
  }
  return body.data
}

export async function getBenchmarkHistory(
  path: string,
  limit = 20,
): Promise<MetadataHistoryEntry[]> {
  const response = await request.get<ApiResponse<MetadataHistoryEntry[]>>('/benchmark/history', {
    params: { path, limit },
    timeout: 3000,
  })
  const body = response.data
  if (!body.success || !body.data) {
    throw new Error(body.message)
  }
  return body.data
}
