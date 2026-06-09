export type SparkJobStatus = 'PENDING' | 'RUNNING' | 'SUCCESS' | 'FAILED' | 'TIMEOUT' | 'CANCELLED'

export interface SparkJobRequest {
  inputPath: string
  outputPath: string
  writeToHBase?: boolean
  bucketMinutes?: number
  internal?: boolean
}

export interface SparkJobResponse {
  jobId: string
  yarnAppId?: string | null
  status: SparkJobStatus
  inputPath: string
  outputPath: string
  submittedAt: string
  startedAt?: string | null
  finishedAt?: string | null
  durationMs: number
  elapsedMs?: number
  lastUpdatedAt?: string | null
  lastLogAt?: string | null
  errorMessage?: string | null
  diagnosticMessage?: string | null
  yarnState?: string | null
  yarnFinalStatus?: string | null
  trackingUrl?: string | null
  stdoutTail?: string | null
  stderrTail?: string | null
  internal?: boolean
}

export interface SparkLogLevelBucketPoint {
  bucketStart: string
  levelCounts: Record<string, number>
}

export interface SparkLogLevelParseStats {
  totalLines: number
  timestampMatchedLines: number
  timestampUnmatchedLines: number
}

export interface SparkLogLevelResult {
  path: string
  source: string
  levelCounts: Record<string, number>
  bucketMinutes: number
  timestampZone?: string
  timeSeries: SparkLogLevelBucketPoint[]
  parseStats?: SparkLogLevelParseStats
  durationMs: number
  capturedAt: string
}
