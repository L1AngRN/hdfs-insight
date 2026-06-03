export type SparkJobStatus = 'PENDING' | 'RUNNING' | 'SUCCESS' | 'FAILED'

export interface SparkJobRequest {
  inputPath: string
  outputPath: string
  writeToHBase?: boolean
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
  errorMessage?: string | null
  stdoutTail?: string | null
  stderrTail?: string | null
}
