import { request } from '@/shared/api/request'
import type { ApiResponse } from '@/shared/types/api'
import type { HdfsClusterStatus } from '@/features/cluster-status/types/cluster'

export async function getHdfsClusterStatus(): Promise<HdfsClusterStatus> {
  const response = await request.get<ApiResponse<HdfsClusterStatus>>('/cluster/hdfs/status')
  const body = response.data

  if (!body.success || !body.data) {
    throw new Error(body.message)
  }

  return body.data
}
