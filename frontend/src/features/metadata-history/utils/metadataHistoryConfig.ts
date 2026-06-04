import type { HistoryCategory, HistoryCategoryConfig } from '@/features/metadata-history/types/metadataHistory'

export const HISTORY_CATEGORY_CONFIG: Record<HistoryCategory, HistoryCategoryConfig> = {
  log: {
    category: 'log',
    label: '日志级别分析',
    description: '查看日志分析耗时、采样大小和各日志级别数量的历史变化。',
    chartTitle: '日志级别分析耗时 / 级别数量趋势',
    defaultPath: '/course/logs/Zookeeper.log',
    startPath: '/course/logs',
    pickerMode: 'file',
    acceptedExtensions: ['.log', '.txt'],
    columns: [
      { key: 'durationMs', label: '耗时', kind: 'duration' },
      { key: 'fileSizeBytes', label: '文件大小', kind: 'bytes' },
      { key: 'analyzedBytes', label: '采样大小', kind: 'bytes' },
      { key: 'levelCounts', label: '级别统计', kind: 'json' },
    ],
    comparisonMetrics: [
      { key: 'durationMs', label: '分析耗时', kind: 'duration', field: 'durationMs' },
      { key: 'fileSizeBytes', label: '文件大小', kind: 'bytes', field: 'fileSizeBytes' },
      { key: 'analyzedBytes', label: '采样大小', kind: 'bytes', field: 'analyzedBytes' },
      { key: 'errorCount', label: 'ERROR 数', kind: 'count', jsonField: 'levelCounts', jsonKey: 'ERROR' },
      { key: 'warnCount', label: 'WARN 数', kind: 'count', jsonField: 'levelCounts', jsonKey: 'WARN' },
    ],
  },
}

export const HISTORY_CATEGORIES = Object.keys(HISTORY_CATEGORY_CONFIG) as HistoryCategory[]
