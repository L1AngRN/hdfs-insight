import { request } from '@/api/request'
import type { ApiResponse } from '@/types/api'
import type { HdfsClusterStatus } from '@/types/cluster'

export async function getHdfsClusterStatus(): Promise<HdfsClusterStatus> {
  const response = await request.get<ApiResponse<HdfsClusterStatus>>('/cluster/hdfs/status')
  const body = response.data

  if (!body.success || !body.data) {
    throw new Error(body.message)
  }

  return body.data
}
