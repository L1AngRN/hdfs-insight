export interface FileOperationResult {
  success: boolean
  operation: string
  sourcePath: string | null
  targetPath: string | null
  message: string
  operatedAt: string
}

export interface RenameFileRequest {
  sourcePath: string
  newName: string
}

export interface MoveFileRequest {
  sourcePath: string
  targetPath: string
}

export interface AppendFileRequest {
  path: string
  content: string
}
