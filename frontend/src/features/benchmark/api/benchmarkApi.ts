import { request } from '@/shared/api/request'
import type { ApiResponse } from '@/shared/types/api'
import type { BenchmarkRequest, BenchmarkResponse } from '@/features/benchmark/types/benchmark'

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
