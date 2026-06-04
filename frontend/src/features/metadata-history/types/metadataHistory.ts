export type HistoryCategory = 'file' | 'log'

export interface MetadataHistoryEntry {
  rowKey: string
  path: string
  capturedAt: string
  fields: Record<string, string>
}

export interface HistorySeriesPoint {
  capturedAt: string
  durationMs?: number
  totalCount?: number
  levelCounts?: Record<string, number>
  scannedFileCount?: number
  totalBlockCount?: number
}

export type HistoryMetricKind = 'bytes' | 'duration' | 'count' | 'number' | 'boolean' | 'json' | 'string'

export interface HistoryColumnConfig {
  key: string
  label: string
  kind: HistoryMetricKind
}

export interface HistoryComparisonMetric {
  key: string
  label: string
  kind: HistoryMetricKind
  field?: string
  jsonField?: string
  jsonKey?: string
}

export interface HistoryCategoryConfig {
  category: HistoryCategory
  label: string
  description: string
  chartTitle: string
  defaultPath: string
  startPath: string
  pickerMode: 'file' | 'directory' | 'any'
  acceptedExtensions?: string[]
  columns: HistoryColumnConfig[]
  comparisonMetrics: HistoryComparisonMetric[]
}

export interface HistoryComparisonResult {
  key: string
  label: string
  latest: string
  delta: string
  direction: 'up' | 'down' | 'same' | 'unknown'
  previousCapturedAt?: string
}
