import { request } from '@/shared/api/request'
import type { ApiResponse } from '@/shared/types/api'
import type {
  AppendFileRequest,
  FileOperationResult,
  MoveFileRequest,
  RenameFileRequest,
} from '@/features/hdfs-file-operations/types/fileOperation'

const FILE_OPERATION_TIMEOUT_MS = 120000
const LARGE_FILE_OPERATION_TIMEOUT_MS = 30 * 60 * 1000

function unwrapOperationResult(body: ApiResponse<FileOperationResult>): FileOperationResult {
  if (!body.success || !body.data) {
    throw new Error(body.message)
  }

  return body.data
}

export async function mkdirHdfsDirectory(path: string): Promise<FileOperationResult> {
  const response = await request.post<ApiResponse<FileOperationResult>>('/files/mkdir', null, {
    params: { path },
    timeout: FILE_OPERATION_TIMEOUT_MS,
  })
  return unwrapOperationResult(response.data)
}

export async function uploadHdfsFile(
  file: File,
  targetDirectory: string,
  overwrite: boolean,
): Promise<FileOperationResult> {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('targetDirectory', targetDirectory)
  formData.append('overwrite', String(overwrite))

  const response = await request.post<ApiResponse<FileOperationResult>>('/files/upload', formData, {
    timeout: LARGE_FILE_OPERATION_TIMEOUT_MS,
  })
  return unwrapOperationResult(response.data)
}

export async function downloadHdfsFile(path: string): Promise<Blob> {
  const response = await request.get<Blob>('/files/download', {
    params: { path },
    responseType: 'blob',
    timeout: FILE_OPERATION_TIMEOUT_MS,
  })
  return response.data
}

export async function deleteHdfsPath(
  path: string,
  recursive: boolean,
): Promise<FileOperationResult> {
  const response = await request.delete<ApiResponse<FileOperationResult>>('/files/delete', {
    params: { path, recursive },
    timeout: FILE_OPERATION_TIMEOUT_MS,
  })
  return unwrapOperationResult(response.data)
}

export async function renameHdfsPath(payload: RenameFileRequest): Promise<FileOperationResult> {
  const response = await request.put<ApiResponse<FileOperationResult>>('/files/rename', payload, {
    timeout: FILE_OPERATION_TIMEOUT_MS,
  })
  return unwrapOperationResult(response.data)
}

export async function moveHdfsPath(payload: MoveFileRequest): Promise<FileOperationResult> {
  const response = await request.put<ApiResponse<FileOperationResult>>('/files/move', payload, {
    timeout: FILE_OPERATION_TIMEOUT_MS,
  })
  return unwrapOperationResult(response.data)
}

export async function overwriteHdfsFile(
  file: File,
  targetPath: string,
): Promise<FileOperationResult> {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('targetPath', targetPath)

  const response = await request.post<ApiResponse<FileOperationResult>>(
    '/files/overwrite',
    formData,
    {
      timeout: LARGE_FILE_OPERATION_TIMEOUT_MS,
    },
  )
  return unwrapOperationResult(response.data)
}

export async function appendHdfsFile(payload: AppendFileRequest): Promise<FileOperationResult> {
  const response = await request.post<ApiResponse<FileOperationResult>>('/files/append', payload, {
    timeout: FILE_OPERATION_TIMEOUT_MS,
  })
  return unwrapOperationResult(response.data)
}
