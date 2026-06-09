export interface BenchmarkRequest {
  inputPath: string
  maxBytes?: number
  runSpark?: boolean
}

export interface BenchmarkSingleMachineResult {
  durationMs: number
  lineCount: number
  levelCounts: Record<string, number>
  errorMessage?: string | null
}

export interface BenchmarkDistributedResult {
  jobId?: string | null
  yarnAppId?: string | null
  outputPath?: string | null
  durationMs: number
  status: string
  errorMessage?: string | null
}

export interface BenchmarkResponse {
  benchmarkId?: string | null
  status?: string | null
  inputPath: string
  fileSizeBytes: number
  analyzedBytes: number
  singleMachine: BenchmarkSingleMachineResult
  distributed?: BenchmarkDistributedResult | null
  speedup?: number | null
  capturedAt: string
}
