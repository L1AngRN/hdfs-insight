export type HistoryCategory = 'file' | 'directory' | 'log'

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
