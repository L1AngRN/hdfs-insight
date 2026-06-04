import type {
  HistoryCategory,
  HistoryComparisonMetric,
  HistoryComparisonResult,
  HistoryMetricKind,
  MetadataHistoryEntry,
} from '@/features/metadata-history/types/metadataHistory'
import { HISTORY_CATEGORY_CONFIG } from '@/features/metadata-history/utils/metadataHistoryConfig'
import { formatBytes, formatDateTime } from '@/shared/utils/storageFormat'

export const DEFAULT_HISTORY_LIMIT = 30
export const MAX_HISTORY_LIMIT = 200

export function normalizePath(value: string) {
  const trimmed = value.trim() || '/'
  const normalized = trimmed.startsWith('/') || trimmed.startsWith('hdfs://') ? trimmed : `/${trimmed}`
  return normalized.length > 1 ? normalized.replace(/\/+$/, '') : normalized
}

export function normalizeLimit(value: unknown, fallback = DEFAULT_HISTORY_LIMIT) {
  const raw = Array.isArray(value) ? value[0] : value
  const parsed = Number(raw)
  const next = Number.isFinite(parsed) ? Math.trunc(parsed) : fallback
  return Math.min(MAX_HISTORY_LIMIT, Math.max(1, next))
}

export function parseHistoryCategory(value: unknown): HistoryCategory {
  const raw = Array.isArray(value) ? value[0] : value
  return raw === 'file' || raw === 'log' ? raw : 'log'
}

export function resolveHistoryPath(value: unknown, category: HistoryCategory) {
  const raw = Array.isArray(value) ? value[0] : value
  if (typeof raw === 'string' && raw.trim()) {
    return normalizePath(raw)
  }
  return HISTORY_CATEGORY_CONFIG[category].defaultPath
}

export function toFiniteNumber(value: string | undefined): number | null {
  if (value === undefined || value === null || value === '') return null
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : null
}

export function parseJsonMap(value: string | undefined): Record<string, number> {
  if (!value) return {}
  try {
    const parsed = JSON.parse(value) as unknown
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return {}
    return Object.fromEntries(
      Object.entries(parsed)
        .map(([key, item]) => [key, Number(item)] as const)
        .filter(([, item]) => Number.isFinite(item)),
    )
  } catch {
    return {}
  }
}

export function formatHistoryDateTime(value: string) {
  const formatted = formatDateTime(value)
  return formatted === '-' ? value : formatted
}

export function formatDuration(value: number) {
  if (!Number.isFinite(value) || value < 0) return '—'
  if (value < 1000) return `${Math.round(value)} ms`
  return `${(value / 1000).toFixed(value >= 10000 ? 1 : 2)} s`
}

export function formatHistoryValue(value: string | undefined, kind: HistoryMetricKind) {
  if (value === undefined || value === null || value === '') return '—'
  if (kind === 'bytes') {
    const number = toFiniteNumber(value)
    return number === null ? '—' : formatBytes(number)
  }
  if (kind === 'duration') {
    const number = toFiniteNumber(value)
    return number === null ? '—' : formatDuration(number)
  }
  if (kind === 'boolean') {
    if (value === 'true') return '是'
    if (value === 'false') return '否'
    return value
  }
  if (kind === 'json') {
    return formatJsonSummary(value)
  }
  if (kind === 'count' || kind === 'number') {
    const number = toFiniteNumber(value)
    return number === null ? value : number.toLocaleString()
  }
  return value.length > 80 ? `${value.slice(0, 80)}…` : value
}

export function metricValue(entry: MetadataHistoryEntry | undefined, metric: HistoryComparisonMetric) {
  if (!entry) return null
  if (metric.jsonField && metric.jsonKey) {
    const parsed = parseJsonMap(entry.fields[metric.jsonField])
    return parsed[metric.jsonKey] ?? 0
  }
  if (metric.field) {
    if (metric.kind === 'boolean') {
      const value = entry.fields[metric.field]
      if (value === 'true') return 1
      if (value === 'false') return 0
      return null
    }
    return toFiniteNumber(entry.fields[metric.field])
  }
  return null
}

export function buildComparisonResults(
  latest: MetadataHistoryEntry | undefined,
  previous: MetadataHistoryEntry | undefined,
  metrics: HistoryComparisonMetric[],
): HistoryComparisonResult[] {
  return metrics.map((metric) => {
    const latestValue = metricValue(latest, metric)
    const previousValue = metricValue(previous, metric)
    return {
      key: metric.key,
      label: metric.label,
      latest: formatMetricNumber(latestValue, metric.kind),
      delta: formatDelta(latestValue, previousValue, metric.kind),
      direction: deltaDirection(latestValue, previousValue),
      previousCapturedAt: previous?.capturedAt,
    }
  })
}

function formatMetricNumber(value: number | null, kind: HistoryMetricKind) {
  if (value === null) return '—'
  if (kind === 'bytes') return formatBytes(value)
  if (kind === 'duration') return formatDuration(value)
  if (kind === 'boolean') return value > 0 ? '是' : '否'
  return value.toLocaleString()
}

function formatDelta(latest: number | null, previous: number | null, kind: HistoryMetricKind) {
  if (latest === null) return '无法对比'
  if (previous === null) return '暂无上一快照'
  if (kind === 'boolean') {
    if (latest === previous) return '较上一快照无变化'
    return `较上一快照 ${previous > 0 ? '是' : '否'} → ${latest > 0 ? '是' : '否'}`
  }
  const diff = latest - previous
  const sign = diff > 0 ? '+' : diff < 0 ? '-' : ''
  const diffText = formatMetricNumber(Math.abs(diff), kind)
  const signedDiffText = diff === 0 ? diffText : `${sign}${diffText}`
  if (previous === 0) return `较上一快照 ${signedDiffText}`
  const percent = (diff / Math.abs(previous)) * 100
  const percentSign = percent > 0 ? '+' : ''
  return `较上一快照 ${signedDiffText}（${percentSign}${percent.toFixed(1)}%）`
}

function deltaDirection(latest: number | null, previous: number | null): HistoryComparisonResult['direction'] {
  if (latest === null || previous === null) return 'unknown'
  if (latest > previous) return 'up'
  if (latest < previous) return 'down'
  return 'same'
}

function formatJsonSummary(value: string) {
  try {
    const parsed = JSON.parse(value) as unknown
    if (Array.isArray(parsed)) {
      const parts = parsed.slice(0, 3).map((item) => {
        if (item && typeof item === 'object') {
          const record = item as Record<string, unknown>
          const name = record.name ?? record.level ?? record.node ?? record.key
          const count = record.count ?? record.blockInstanceCount ?? record.value
          return name !== undefined && count !== undefined ? `${name}:${count}` : JSON.stringify(item)
        }
        return String(item)
      })
      return parsed.length > 3 ? `${parts.join('，')}…` : parts.join('，') || '—'
    }
    if (parsed && typeof parsed === 'object') {
      const entries = Object.entries(parsed as Record<string, unknown>)
      const parts = entries.slice(0, 4).map(([key, item]) => `${key}:${String(item)}`)
      return entries.length > 4 ? `${parts.join('，')}…` : parts.join('，') || '—'
    }
    return String(parsed)
  } catch {
    return value.length > 80 ? `${value.slice(0, 80)}…` : value
  }
}
