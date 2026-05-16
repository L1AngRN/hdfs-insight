export interface ApiEnvelope<T> {
  success: boolean
  code: string
  message: string
  data: T
  timestamp: string
}

export type HdfsFileType = 'FILE' | 'DIRECTORY'

export interface FileMetadata {
  name: string
  path: string
  type: HdfsFileType
  sizeBytes: number | null
  permission: string | null
  owner: string | null
  group: string | null
  replication: number | null
  blockSize: number | null
  modificationTime: string | null
  accessTime: string | null
}

export interface DirectorySummary {
  path: string
  totalSizeBytes: number
  fileCount: number
  directoryCount: number
  quota: number
  spaceConsumedBytes: number
  spaceQuota: number
}

export interface BlockLocationInfo {
  index: number
  offset: number
  length: number
  hosts: string[]
  names: string[]
  topologyPaths: string[]
}

export interface FileBlockAnalysis {
  path: string
  fileSizeBytes: number
  blockSizeBytes: number
  blockCount: number
  replication: number
  blocks: BlockLocationInfo[]
  nodes: string[]
}

export type AnalysisTaskStatus = 'PENDING' | 'RUNNING' | 'SUCCESS' | 'FAILED'

export interface CountStat {
  name: string
  count: number
}

export interface DataNodeBlockStat {
  node: string
  blockInstanceCount: number
}

export interface DirectoryAnalysisRequest {
  path: string
  maxFiles: number
  includeBlockStats: boolean
  includeFileTypeStats: boolean
  includeSizeBucketStats: boolean
}

export interface DirectoryAnalysisTask {
  taskId: string
  path: string
  status: AnalysisTaskStatus
  scannedFileCount: number
  scanLimit: number
  truncated: boolean
  fileTypeStats: CountStat[]
  fileSizeBucketStats: CountStat[]
  totalBlockCount: number
  totalBlockInstanceCount: number
  dataNodeBlockStats: DataNodeBlockStat[]
  startedAt: string | null
  finishedAt: string | null
  errorMessage: string | null
}

export interface LogLevelStat {
  level: string
  count: number
}

export interface LogLevelAnalysis {
  path: string
  fileSizeBytes: number
  sampleMode: string
  sampleStartOffset: number
  analyzedBytes: number
  maxBytes: number
  levels: LogLevelStat[]
  formatMatched: boolean
}
