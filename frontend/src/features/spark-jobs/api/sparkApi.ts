import { request } from '@/shared/api/request'
import type { ApiResponse } from '@/shared/types/api'
import type {
  SparkJobRequest,
  SparkJobResponse,
  SparkLogLevelResult,
} from '@/features/spark-jobs/types/spark'

export async function submitLogLevelJob(payload: SparkJobRequest): Promise<SparkJobResponse> {
  const response = await request.post<ApiResponse<SparkJobResponse>>(
    '/spark/jobs/log-level',
    payload,
  )
  const body = response.data
  if (!body.success || !body.data) {
    throw new Error(body.message)
  }
  return body.data
}

export async function getSparkJob(jobId: string): Promise<SparkJobResponse> {
  const response = await request.get<ApiResponse<SparkJobResponse>>(
    `/spark/jobs/${encodeURIComponent(jobId)}`,
  )
  const body = response.data
  if (!body.success || !body.data) {
    throw new Error(body.message)
  }
  return body.data
}

export async function cancelSparkJob(jobId: string): Promise<SparkJobResponse> {
  const response = await request.post<ApiResponse<SparkJobResponse>>(
    `/spark/jobs/${encodeURIComponent(jobId)}/cancel`,
  )
  const body = response.data
  if (!body.success || !body.data) {
    throw new Error(body.message)
  }
  return body.data
}

export async function getSparkLogLevelResult(jobId: string): Promise<SparkLogLevelResult> {
  const response = await request.get<ApiResponse<SparkLogLevelResult>>(
    `/spark/jobs/${encodeURIComponent(jobId)}/log-level-result`,
    { timeout: 15000 },
  )
  const body = response.data
  if (!body.success || !body.data) {
    throw new Error(body.message)
  }
  return body.data
}

export async function listSparkJobs(): Promise<SparkJobResponse[]> {
  const response = await request.get<ApiResponse<SparkJobResponse[]>>('/spark/jobs')
  const body = response.data
  if (!body.success || !body.data) {
    throw new Error(body.message)
  }
  return body.data
}
