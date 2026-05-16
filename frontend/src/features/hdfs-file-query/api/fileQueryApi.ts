import { request } from '@/shared/api/request'
import type {
  ApiEnvelope,
  DirectoryAnalysisRequest,
  DirectoryAnalysisTask,
  DirectorySummary,
  FileBlockAnalysis,
  FileMetadata,
  LogLevelAnalysis,
} from '@/features/hdfs-file-query/types/fileQuery'

async function unwrap<T>(promise: Promise<{ data: ApiEnvelope<T> }>): Promise<T> {
  const response = await promise
  return response.data.data
}

export function listFiles(path: string): Promise<FileMetadata[]> {
  return unwrap(request.get<ApiEnvelope<FileMetadata[]>>('/files/list', { params: { path } }))
}

export function getFileDetail(path: string): Promise<FileMetadata> {
  return unwrap(request.get<ApiEnvelope<FileMetadata>>('/files/detail', { params: { path } }))
}

export function getDirectorySummary(path: string): Promise<DirectorySummary> {
  return unwrap(request.get<ApiEnvelope<DirectorySummary>>('/files/summary', { params: { path } }))
}

export function getFileBlocks(path: string): Promise<FileBlockAnalysis> {
  return unwrap(request.get<ApiEnvelope<FileBlockAnalysis>>('/files/blocks', { params: { path } }))
}

export function createDirectoryAnalysisTask(
  payload: DirectoryAnalysisRequest,
): Promise<DirectoryAnalysisTask> {
  return unwrap(request.post<ApiEnvelope<DirectoryAnalysisTask>>('/analysis/tasks', payload))
}

export function getDirectoryAnalysisTask(taskId: string): Promise<DirectoryAnalysisTask> {
  return unwrap(request.get<ApiEnvelope<DirectoryAnalysisTask>>(`/analysis/tasks/${taskId}`))
}

export function getLogLevelAnalysis(
  path: string,
  maxBytes: number,
  sample = 'tail',
): Promise<LogLevelAnalysis> {
  return unwrap(
    request.get<ApiEnvelope<LogLevelAnalysis>>('/log-analysis/levels', {
      params: { path, maxBytes, sample },
    }),
  )
}
