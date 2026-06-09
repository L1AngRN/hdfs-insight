<template>
  <section class="panel spark-submit-panel">
    <div class="panel-heading spark-submit-heading">
      <div>
        <h2>提交日志分析</h2>
        <span>Spark on YARN 读取完整日志文件；按日志事件时间分桶统计各级别数量。</span>
      </div>
      <div class="step-actions">
        <button type="button" :disabled="submitting || !currentInputPath" @click="submitJob">
          <span v-if="submitting" class="loading-spinner" aria-hidden="true"></span>
          {{ submitting ? '提交中…' : '提交 Spark 作业' }}
        </button>
        <button type="button" class="ghost-button" :disabled="loadingList || !selectedJobId" @click="refreshJobs">
          {{ loadingList ? '刷新中…' : '刷新当前作业' }}
        </button>
      </div>
    </div>

    <div class="selected-path">
      <span>当前日志文件</span>
      <strong>{{ currentInputPath || '请先在上方选择 HDFS 日志文件' }}</strong>
    </div>
  </section>

  <section v-if="currentInputPath" class="panel">
    <div class="panel-heading">
      <h2>分析历史</h2>
      <div class="step-actions">
        <span>{{ historyLoading || loadingList ? '读取中…' : `${unifiedHistoryRows.length} 条记录` }}</span>
        <button type="button" class="mini-button" :disabled="historyLoading || loadingList" @click="refreshHistory">
          {{ historyLoading || loadingList ? '刷新中…' : '刷新历史' }}
        </button>
      </div>
    </div>

    <p v-if="historyError" class="notice notice--error">{{ historyError }}</p>

    <section v-if="selectedJob" class="history-detail-card">
      <div class="history-detail-header">
        <div>
          <h3>作业详情</h3>
          <span>{{ selectedJob.jobId }}</span>
        </div>
        <div class="history-detail-actions">
          <span class="status-pill" :data-status="selectedJob.status">{{ selectedJob.status }}</span>
          <button type="button" class="mini-button" @click="clearHistoryDetail">返回历史列表</button>
        </div>
      </div>
      <dl class="key-value-list">
        <div>
          <dt>YARN 应用</dt>
          <dd>{{ selectedJob.yarnAppId ?? '—' }}</dd>
        </div>
        <div>
          <dt>输入路径</dt>
          <dd>{{ selectedJob.inputPath }}</dd>
        </div>
        <div>
          <dt>输出路径</dt>
          <dd>{{ selectedJob.outputPath }}</dd>
        </div>
        <div>
          <dt>提交时间</dt>
          <dd>{{ formatInstant(selectedJob.submittedAt) }}</dd>
        </div>
        <div>
          <dt>启动时间</dt>
          <dd>{{ selectedJob.startedAt ? formatInstant(selectedJob.startedAt) : '—' }}</dd>
        </div>
        <div>
          <dt>结束时间</dt>
          <dd>{{ selectedJob.finishedAt ? formatInstant(selectedJob.finishedAt) : '—' }}</dd>
        </div>
        <div>
          <dt>耗时</dt>
          <dd>{{ formatDuration(displayDuration(selectedJob)) }}</dd>
        </div>
        <div v-if="selectedJob.yarnState">
          <dt>YARN 状态</dt>
          <dd>{{ selectedJob.yarnState }}{{ selectedJob.yarnFinalStatus ? ` / ${selectedJob.yarnFinalStatus}` : '' }}</dd>
        </div>
        <div v-if="selectedJob.trackingUrl">
          <dt>Tracking URL</dt>
          <dd><a :href="selectedJob.trackingUrl" target="_blank" rel="noreferrer">{{ selectedJob.trackingUrl }}</a></dd>
        </div>
      </dl>
      <p v-if="selectedJob.diagnosticMessage" class="notice notice--warning">
        {{ selectedJob.diagnosticMessage }}
      </p>
      <p v-if="selectedJob.errorMessage" class="notice notice--error">
        {{ selectedJob.errorMessage }}
      </p>
      <details v-if="selectedJob.stdoutTail" class="log-block">
        <summary>stdout 最后 80 行</summary>
        <pre>{{ selectedJob.stdoutTail }}</pre>
      </details>
      <details v-if="selectedJob.stderrTail" class="log-block">
        <summary>stderr 最后 80 行</summary>
        <pre>{{ selectedJob.stderrTail }}</pre>
      </details>

      <div v-if="resultError" class="notice notice--error result-error">
        <span>{{ resultError }}</span>
        <button type="button" class="mini-button" @click="retryLoadResult">重新读取结果</button>
      </div>
      <div v-else-if="selectedJob.status === 'FAILED'" class="empty-state">
        作业执行失败，请查看上方错误信息。
      </div>
      <div v-else-if="selectedJob.status === 'TIMEOUT'" class="empty-state">
        作业执行超时，后端已尝试停止 spark-submit/YARN 应用，请查看上方诊断信息。
      </div>
      <div v-else-if="selectedJob.status === 'CANCELLED'" class="empty-state">
        作业已取消，不会读取 Spark 输出结果，也不会新增 HBase 分析记录。
      </div>
      <div v-else-if="selectedJob.status !== 'SUCCESS'" class="empty-state">
        作业还在分析中，完成后可在这里查看结果。
      </div>
      <div v-else-if="loadingResult" class="empty-state">
        正在读取 Spark 输出 JSON。
      </div>
      <div v-else-if="logLevelResult" class="result-content">
        <div class="detail-overview-grid">
          <article>
            <span>总日志行数</span>
            <strong>{{ totalLevelCount(logLevelResult.levelCounts) }}</strong>
          </article>
          <article>
            <span>主导级别</span>
            <strong>{{ dominantLevel(logLevelResult.levelCounts).level }}</strong>
            <small>{{ dominantLevel(logLevelResult.levelCounts).count }} 条</small>
          </article>
          <article>
            <span>分析耗时</span>
            <strong>{{ formatDuration(logLevelResult.durationMs) }}</strong>
          </article>
          <article>
            <span>时间分桶</span>
            <strong>{{ logLevelResult.timeSeries.length || '—' }}</strong>
            <small>{{ logLevelResult.timeSeries.length ? `${logLevelResult.bucketMinutes} 分钟/桶` : '无分桶明细' }}</small>
          </article>
        </div>
        <div class="summary-block">
          <h3>日志级别分布</h3>
          <div class="level-distribution-list">
            <div v-for="level in LEVELS" :key="level" class="level-distribution-row">
              <div class="level-distribution-label">
                <span class="level-dot" :style="{ backgroundColor: LEVEL_COLORS[level] }"></span>
                <strong>{{ level }}</strong>
                <span>{{ logLevelResult.levelCounts[level] ?? 0 }} 条</span>
              </div>
              <div class="level-bar-track">
                <div
                  class="level-bar-fill"
                  :style="{
                    width: `${levelPercent(logLevelResult.levelCounts, level)}%`,
                    backgroundColor: LEVEL_COLORS[level],
                  }"
                ></div>
              </div>
              <span class="level-percent">{{ levelPercent(logLevelResult.levelCounts, level).toFixed(1) }}%</span>
            </div>
          </div>
        </div>
        <div v-if="logLevelResult.parseStats" class="summary-block">
          <h3>时间戳解析质量</h3>
          <div class="parse-quality">
            <div class="parse-quality-ring">
              {{ parseSuccessPercent(logLevelResult).toFixed(1) }}%
            </div>
            <dl class="parse-stats-grid">
              <div>
                <dt>总行数</dt>
                <dd>{{ logLevelResult.parseStats.totalLines }}</dd>
              </div>
              <div>
                <dt>成功识别</dt>
                <dd>{{ logLevelResult.parseStats.timestampMatchedLines }}</dd>
              </div>
              <div>
                <dt>未识别</dt>
                <dd>{{ logLevelResult.parseStats.timestampUnmatchedLines }}</dd>
              </div>
            </dl>
          </div>
        </div>
      </div>
    </section>

    <section v-else-if="historyDetailResult" class="history-detail-card">
      <div class="history-detail-header">
        <div>
          <h3>历史分析详情</h3>
          <span>{{ historyDetailResult.path }}</span>
        </div>
        <div class="history-detail-actions">
          <span>HBase 快照 · {{ formatInstant(historyDetailResult.capturedAt) }}</span>
          <button type="button" class="mini-button" @click="clearHistoryDetail">返回历史列表</button>
        </div>
      </div>
      <div class="detail-overview-grid">
        <article>
          <span>总日志行数</span>
          <strong>{{ totalLevelCount(historyDetailResult.levelCounts) }}</strong>
        </article>
        <article>
          <span>主导级别</span>
          <strong>{{ dominantLevel(historyDetailResult.levelCounts).level }}</strong>
          <small>{{ dominantLevel(historyDetailResult.levelCounts).count }} 条</small>
        </article>
        <article>
          <span>分析耗时</span>
          <strong>{{ formatDuration(historyDetailResult.durationMs) }}</strong>
        </article>
        <article>
          <span>分析来源</span>
          <strong>{{ historyDetailResult.source === 'spark' ? 'Spark 作业' : historyDetailResult.source === 'online' ? '在线分析' : 'HBase' }}</strong>
          <small>{{ historyDetailResult.fileSizeBytes ? formatBytes(historyDetailResult.fileSizeBytes) : historyDetailResult.analyzedBytes ? formatBytes(historyDetailResult.analyzedBytes) : '—' }}</small>
        </article>
      </div>
      <div class="summary-block">
        <h3>日志级别分布</h3>
        <div class="level-distribution-list">
          <div v-for="level in LEVELS" :key="level" class="level-distribution-row">
            <div class="level-distribution-label">
              <span class="level-dot" :style="{ backgroundColor: LEVEL_COLORS[level] }"></span>
              <strong>{{ level }}</strong>
              <span>{{ historyDetailResult.levelCounts[level] ?? 0 }} 条</span>
            </div>
            <div class="level-bar-track">
              <div
                class="level-bar-fill"
                :style="{
                  width: `${levelPercent(historyDetailResult.levelCounts, level)}%`,
                  backgroundColor: LEVEL_COLORS[level],
                }"
              ></div>
            </div>
            <span class="level-percent">{{ levelPercent(historyDetailResult.levelCounts, level).toFixed(1) }}%</span>
          </div>
        </div>
      </div>
      <div v-if="historyDetailResult.parseStats" class="summary-block">
        <h3>时间戳解析质量</h3>
        <div class="parse-quality">
          <div class="parse-quality-ring">
            {{ parseSuccessPercent(historyDetailResult).toFixed(1) }}%
          </div>
          <dl class="parse-stats-grid">
            <div>
              <dt>总行数</dt>
              <dd>{{ historyDetailResult.parseStats.totalLines }}</dd>
            </div>
            <div>
              <dt>成功识别</dt>
              <dd>{{ historyDetailResult.parseStats.timestampMatchedLines }}</dd>
            </div>
            <div>
              <dt>未识别</dt>
              <dd>{{ historyDetailResult.parseStats.timestampUnmatchedLines }}</dd>
            </div>
          </dl>
        </div>
      </div>
    </section>

    <div v-if="(historyLoading || loadingList) && !unifiedHistoryRows.length" class="empty-state">
      正在读取 Spark 作业状态和 HBase 分析历史。
    </div>
    <div v-else-if="!unifiedHistoryRows.length" class="empty-state">
      暂无分析历史。提交 Spark 作业后会先显示作业状态；成功写入 HBase 后会保留为持久化分析记录。
    </div>
    <div v-else class="table-wrap">
      <table>
        <thead>
          <tr>
            <th>作业ID</th>
            <th>状态</th>
            <th>输入路径</th>
            <th>提交时间</th>
            <th>耗时</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in unifiedHistoryRows" :key="row.id">
            <td>{{ row.displayJobId }}</td>
            <td><span class="status-pill" :data-status="row.status">{{ row.status }}</span></td>
            <td class="path-cell">{{ row.inputPath }}</td>
            <td>{{ formatInstant(row.submittedAt) }}</td>
            <td>{{ formatDuration(row.durationMs) }}</td>
            <td>
              <button type="button" class="mini-button" @click="viewHistoryRow(row)">
                {{ isHistoryRowSelected(row) ? '已查看' : row.kind === 'job' && row.job && isJobActive(row.job) ? '查看作业' : '查看详情' }}
              </button>
              <button
                v-if="row.kind === 'job' && row.job && isJobActive(row.job)"
                type="button"
                class="mini-button mini-button--danger"
                :disabled="cancelingJobId === row.job.jobId"
                @click="cancelJob(row.job.jobId)"
              >
                {{ cancelingJobId === row.job.jobId ? '取消中…' : '取消' }}
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>

  <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>

  <section v-if="submitting || activeJobInProgress" class="panel running-panel">
    <span class="loading-spinner loading-spinner--large" aria-hidden="true"></span>
    <div>
      <h2>{{ submitting ? '正在提交 Spark 作业' : 'Spark 作业正在分析日志' }}</h2>
      <p>
        {{ submitting ? '正在向 YARN 提交任务，请稍候。' : 'YARN 正在调度或执行分析任务，页面会自动刷新作业状态。' }}
      </p>
      <p v-if="selectedJob?.outputPath" class="running-panel__path">
        结果输出目录：{{ selectedJob.outputPath }}
      </p>
      <button
        v-if="selectedJob && isJobActive(selectedJob)"
        type="button"
        class="mini-button mini-button--danger running-panel__cancel"
        :disabled="cancelingJobId === selectedJob.jobId"
        @click="cancelJob(selectedJob.jobId)"
      >
        {{ cancelingJobId === selectedJob.jobId ? '取消中…' : '取消作业' }}
      </button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  cancelSparkJob,
  getSparkJob,
  getSparkLogLevelResult,
  listSparkJobs,
  submitLogLevelJob,
} from '@/features/spark-jobs/api/sparkApi'
import type { SparkJobResponse, SparkLogLevelResult } from '@/features/spark-jobs/types/spark'
import { getHistory } from '@/features/metadata-history/api/metadataHistoryApi'
import type { MetadataHistoryEntry } from '@/features/metadata-history/types/metadataHistory'
import { getErrorMessage } from '@/shared/api/request'
import { formatBytes } from '@/shared/utils/storageFormat'

const props = defineProps<{
  path: string
}>()

const REFRESH_INTERVAL_MS = 5000
const LEVELS = ['ERROR', 'WARN', 'INFO', 'DEBUG', 'TRACE', 'OTHER'] as const
const LEVEL_COLORS: Record<(typeof LEVELS)[number], string> = {
  ERROR: '#dc2626',
  WARN: '#f59e0b',
  INFO: '#2563eb',
  DEBUG: '#16a34a',
  TRACE: '#7c3aed',
  OTHER: '#64748b',
}

const currentInputPath = ref(normalizePath(props.path))
const jobs = ref<SparkJobResponse[]>([])
const selectedJobId = ref<string | null>(null)
const submitting = ref(false)
const loadingList = ref(false)
const errorMessage = ref('')
const loadingResult = ref(false)
const resultError = ref('')
const logLevelResult = ref<SparkLogLevelResult | null>(null)
const loadedResultJobId = ref<string | null>(null)
const attemptedResultJobId = ref<string | null>(null)
const cancelingJobId = ref<string | null>(null)
const historyLoading = ref(false)
const historyError = ref('')
const historyRecords = ref<MetadataHistoryEntry[]>([])
const selectedHistoryRowKey = ref<string | null>(null)
const historyDetailResult = ref<SparkLogLevelResult | null>(null)

const selectedJob = computed(
  () => jobs.value.find((item) => item.jobId === selectedJobId.value) ?? null,
)
const activeJobInProgress = computed(
  () => selectedJob.value?.status === 'PENDING' || selectedJob.value?.status === 'RUNNING',
)
const isLegacyResult = computed(
  () => Boolean(logLevelResult.value) && !logLevelResult.value?.parseStats && !logLevelResult.value?.timeSeries.length,
)

interface UnifiedHistoryRow {
  id: string
  kind: 'job' | 'hbase'
  displayJobId: string
  status: string
  inputPath: string
  submittedAt: string
  durationMs: number
  job?: SparkJobResponse
  hbaseEntry?: MetadataHistoryEntry
}

const unifiedHistoryRows = computed(() => {
  const rows: UnifiedHistoryRow[] = []

  // 只显示非内部作业（排除性能对比的作业）
  const pathJobs = jobs.value.filter(j => j.inputPath === currentInputPath.value && !j.internal)
  for (const job of pathJobs) {
    rows.push({
      id: `job-${job.jobId}`,
      kind: 'job',
      displayJobId: shortJobId(job.jobId),
      status: job.status,
      inputPath: job.inputPath,
      submittedAt: job.submittedAt,
      durationMs: displayDuration(job),
      job,
    })
  }

  for (const entry of historyRecords.value) {
    rows.push({
      id: `hbase-${entry.rowKey}`,
      kind: 'hbase',
      displayJobId: shortJobId(entry.rowKey),
      status: 'SUCCESS',
      inputPath: entry.fields.path || entry.path,
      submittedAt: entry.capturedAt,
      durationMs: Number(entry.fields.durationMs ?? 0),
      hbaseEntry: entry,
    })
  }

  return rows.sort((a, b) => b.submittedAt.localeCompare(a.submittedAt))
})

let timer: number | null = null

async function submitJob() {
  if (!currentInputPath.value) {
    errorMessage.value = '请先选择 HDFS 日志文件'
    return
  }
  submitting.value = true
  errorMessage.value = ''
  resultError.value = ''
  try {
    const job = await submitLogLevelJob({
      inputPath: currentInputPath.value,
      outputPath: '',
      writeToHBase: true,
      bucketMinutes: 1,
    })
    selectedJobId.value = job.jobId
    resetResult()
    await refreshJobs()
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    submitting.value = false
  }
}

async function refreshJobs() {
  loadingList.value = true
  try {
    jobs.value = (await listSparkJobs()).sort((a, b) => b.submittedAt.localeCompare(a.submittedAt))
    if (selectedJobId.value) {
      try {
        const detail = await getSparkJob(selectedJobId.value)
        const idx = jobs.value.findIndex((item) => item.jobId === detail.jobId)
        if (idx >= 0) jobs.value[idx] = detail
        else jobs.value.unshift(detail)
      } catch (error) {
        errorMessage.value = getErrorMessage(error)
      }
    }
    void loadSelectedResult()
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    loadingList.value = false
  }
}

async function refreshHistory() {
  await Promise.all([refreshJobs(), loadHBaseHistory()])
}

function viewHistoryRow(row: UnifiedHistoryRow) {
  if (row.kind === 'job' && row.job) {
    selectedJobId.value = row.job.jobId
    selectedHistoryRowKey.value = null
    historyDetailResult.value = null
    resetResult()
    void refreshJobs()
  } else if (row.kind === 'hbase' && row.hbaseEntry) {
    selectedJobId.value = null
    selectedHistoryRowKey.value = row.hbaseEntry.rowKey
    historyDetailResult.value = historyEntryToResult(row.hbaseEntry)
    resetResult()
  }
}

function isHistoryRowSelected(row: UnifiedHistoryRow) {
  if (row.kind === 'job') {
    return selectedJobId.value === row.job?.jobId
  } else {
    return selectedHistoryRowKey.value === row.hbaseEntry?.rowKey
  }
}

function clearHistoryDetail() {
  selectedJobId.value = null
  selectedHistoryRowKey.value = null
  historyDetailResult.value = null
  resetResult()
}

async function loadHBaseHistory() {
  if (!currentInputPath.value) {
    historyRecords.value = []
    return
  }
  historyLoading.value = true
  historyError.value = ''
  try {
    historyRecords.value = await getHistory('log', currentInputPath.value, 20)
  } catch (error) {
    historyRecords.value = []
    historyError.value = getErrorMessage(error)
  } finally {
    historyLoading.value = false
  }
}

async function loadSelectedResult(force = false) {
  const job = selectedJob.value
  if (!job || job.status !== 'SUCCESS') {
    resetResult()
    return
  }
  if (loadingResult.value) {
    return
  }
  if (!force && loadedResultJobId.value === job.jobId && logLevelResult.value) {
    return
  }
  if (!force && attemptedResultJobId.value === job.jobId) {
    return
  }
  loadingResult.value = true
  resultError.value = ''
  attemptedResultJobId.value = job.jobId
  try {
    logLevelResult.value = normalizeLogLevelResult(await getSparkLogLevelResult(job.jobId))
    loadedResultJobId.value = job.jobId
  } catch (error) {
    logLevelResult.value = null
    loadedResultJobId.value = null
    resultError.value = `${getErrorMessage(error)}。请确认后端已重启、Spark 作业使用的是最新 jar，并且输出路径 ${job.outputPath} 上存在 Spark JSON 结果。`
  } finally {
    loadingResult.value = false
  }
}

function retryLoadResult() {
  void loadSelectedResult(true)
}

function selectJob(jobId: string) {
  selectedJobId.value = jobId
  resetResult()
  void refreshJobs()
}

async function cancelJob(jobId: string) {
  cancelingJobId.value = jobId
  errorMessage.value = ''
  try {
    const cancelled = await cancelSparkJob(jobId)
    const idx = jobs.value.findIndex((item) => item.jobId === cancelled.jobId)
    if (idx >= 0) jobs.value[idx] = cancelled
    else jobs.value.unshift(cancelled)
    selectedJobId.value = cancelled.jobId
    resetResult()
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    cancelingJobId.value = null
  }
}

function isJobActive(job: SparkJobResponse) {
  return job.status === 'PENDING' || job.status === 'RUNNING'
}

function displayDuration(job: SparkJobResponse) {
  return job.durationMs || job.elapsedMs || 0
}

function selectHistoryDetail(entry: MetadataHistoryEntry) {
  selectedJobId.value = null
  selectedHistoryRowKey.value = entry.rowKey
  historyDetailResult.value = historyEntryToResult(entry)
  resetResult()
}

function historyEntryToResult(entry: MetadataHistoryEntry): SparkLogLevelResult {
  const levelCounts = fillLevelCounts(parseLevelCounts(entry.fields.levelCounts))
  return normalizeLogLevelResult({
    path: entry.fields.path || entry.path,
    source: entry.fields.source || 'hbase',
    levelCounts,
    bucketMinutes: Number(entry.fields.bucketMinutes || 1),
    timestampZone: entry.fields.timestampZone || 'Asia/Shanghai',
    timeSeries: parseTimeSeries(entry.fields.timeSeries),
    parseStats: parseStats(entry.fields.parseStats, levelCounts),
    durationMs: Number(entry.fields.durationMs || 0),
    capturedAt: entry.fields.capturedAt || entry.capturedAt,
  })
}

function parseTimeSeries(value: string | undefined): SparkLogLevelResult['timeSeries'] {
  if (!value) return []
  try {
    const parsed = JSON.parse(value) as Array<{ bucketStart?: string; levelCounts?: Record<string, unknown> }>
    if (!Array.isArray(parsed)) return []
    return parsed
      .filter((point) => point.bucketStart)
      .map((point) => ({
        bucketStart: point.bucketStart as string,
        levelCounts: fillLevelCounts(point.levelCounts),
      }))
  } catch {
    return []
  }
}

function parseStats(value: string | undefined, levelCounts: Record<string, number>) {
  if (value) {
    try {
      const parsed = JSON.parse(value) as { totalLines?: number; timestampMatchedLines?: number; timestampUnmatchedLines?: number }
      if (parsed && typeof parsed === 'object') {
        return {
          totalLines: Number(parsed.totalLines || 0),
          timestampMatchedLines: Number(parsed.timestampMatchedLines || 0),
          timestampUnmatchedLines: Number(parsed.timestampUnmatchedLines || 0),
        }
      }
    } catch {
      // Fall back to totals below.
    }
  }
  const totalLines = Object.values(levelCounts).reduce((sum, count) => sum + count, 0)
  return {
    totalLines,
    timestampMatchedLines: totalLines,
    timestampUnmatchedLines: 0,
  }
}

function totalLevelCount(levelCounts: Record<string, number>) {
  return LEVELS.reduce((sum, level) => sum + (levelCounts[level] ?? 0), 0)
}

function dominantLevel(levelCounts: Record<string, number>) {
  return LEVELS.reduce(
    (dominant, level) => {
      const count = levelCounts[level] ?? 0
      return count > dominant.count ? { level, count } : dominant
    },
    { level: '—', count: 0 } as { level: string; count: number },
  )
}

function levelPercent(levelCounts: Record<string, number>, level: string) {
  const total = totalLevelCount(levelCounts)
  if (!total) return 0
  return ((levelCounts[level] ?? 0) / total) * 100
}

function parseSuccessPercent(result: SparkLogLevelResult) {
  const stats = result.parseStats
  if (!stats?.totalLines) return 0
  return (stats.timestampMatchedLines / stats.totalLines) * 100
}

function levelCount(entry: MetadataHistoryEntry, level: string) {
  return parseLevelCounts(entry.fields.levelCounts)[level] ?? 0
}

function parseLevelCounts(value: string | undefined) {
  if (!value) return {}
  try {
    const parsed = JSON.parse(value) as Record<string, number>
    return parsed && typeof parsed === 'object' ? parsed : {}
  } catch {
    return {}
  }
}

function formatHistoryBytes(value: string | undefined) {
  const parsed = Number(value)
  return Number.isFinite(parsed) && parsed > 0 ? formatBytes(parsed) : '—'
}

function resetResult() {
  logLevelResult.value = null
  loadedResultJobId.value = null
  attemptedResultJobId.value = null
  resultError.value = ''
  loadingResult.value = false
}

function normalizeLogLevelResult(result: SparkLogLevelResult): SparkLogLevelResult {
  return {
    ...result,
    levelCounts: fillLevelCounts(result.levelCounts),
    timeSeries: (result.timeSeries ?? []).map((point) => ({
      ...point,
      levelCounts: fillLevelCounts(point.levelCounts),
    })),
  }
}

function fillLevelCounts(counts: Record<string, unknown> | undefined) {
  return LEVELS.reduce<Record<string, number>>((normalized, level) => {
    const value = Number(counts?.[level] ?? 0)
    normalized[level] = Number.isFinite(value) ? value : 0
    return normalized
  }, {})
}

function shortJobId(value: string) {
  return value.length > 12 ? `${value.slice(0, 8)}…${value.slice(-4)}` : value
}

function formatDuration(ms: number) {
  if (!ms) return '—'
  if (ms < 1000) return `${ms} ms`
  const seconds = ms / 1000
  if (seconds < 60) return `${seconds.toFixed(2)} s`
  const minutes = Math.floor(seconds / 60)
  const rest = (seconds - minutes * 60).toFixed(0)
  return `${minutes} m ${rest} s`
}

function formatInstant(value: string) {
  try {
    return new Date(value).toLocaleString()
  } catch {
    return value
  }
}

function normalizePath(value: string) {
  const trimmed = value.trim()
  if (!trimmed) return ''
  const normalized = trimmed.startsWith('/') || trimmed.startsWith('hdfs://') ? trimmed : `/${trimmed}`
  return normalized.length > 1 ? normalized.replace(/\/+$/, '') : normalized
}

watch(
  () => props.path,
  (value) => {
    currentInputPath.value = normalizePath(value)
    errorMessage.value = ''
    historyError.value = ''
    selectedJobId.value = null
    selectedHistoryRowKey.value = null
    historyDetailResult.value = null
    resetResult()
    void refreshHistory()
  },
)

onMounted(() => {
  void refreshHistory()
  timer = window.setInterval(refreshJobs, REFRESH_INTERVAL_MS)
})

onBeforeUnmount(() => {
  if (timer !== null) {
    window.clearInterval(timer)
    timer = null
  }
})
</script>

<style scoped src="@/features/hdfs-file-query/views/file-query.css"></style>
<style scoped>
.spark-submit-panel {
  display: grid;
  gap: 18px;
}
.spark-submit-heading {
  align-items: flex-start;
  margin-bottom: 0;
}
.spark-submit-heading > div:first-child {
  display: grid;
  gap: 6px;
}
.selected-path {
  display: grid;
  gap: 6px;
  border-radius: 12px;
  padding: 12px;
  background: #f8fafc;
  border: 1px dashed #cbd5e1;
}
.selected-path span {
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
}
.selected-path strong {
  color: #0f172a;
  word-break: break-all;
}
.step-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.step-actions button {
  gap: 8px;
}
.running-panel {
  display: flex;
  align-items: center;
  gap: 16px;
  border-color: #bfdbfe;
  background: #eff6ff;
}
.running-panel h2 {
  margin: 0 0 6px;
  color: #172554;
  font-size: 18px;
}
.running-panel p {
  margin: 0;
  color: #475569;
  line-height: 1.6;
}
.running-panel__path {
  margin-top: 6px !important;
  color: #1d4ed8 !important;
  font-weight: 900;
  word-break: break-all;
}
.running-panel__cancel {
  margin-top: 10px;
}
.job-detail-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
}
.job-detail-actions span {
  color: #64748b;
  font-size: 13px;
  font-weight: 800;
}
.path-cell {
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.status-pill {
  display: inline-flex;
  border-radius: 999px;
  padding: 4px 9px;
  font-size: 12px;
  font-weight: 900;
  background: #e2e8f0;
  color: #0f172a;
}
.status-pill[data-status='SUCCESS'] {
  background: #dcfce7;
  color: #166534;
}
.status-pill[data-status='FAILED'],
.status-pill[data-status='TIMEOUT'] {
  background: #fee2e2;
  color: #991b1b;
}
.status-pill[data-status='CANCELLED'] {
  background: #e2e8f0;
  color: #475569;
}
.status-pill[data-status='RUNNING'] {
  background: #dbeafe;
  color: #1d4ed8;
}
.status-pill[data-status='PENDING'] {
  background: #fef3c7;
  color: #92400e;
}
.mini-button--danger {
  color: #991b1b;
  border-color: #fecaca;
  background: #fff1f2;
}
.log-block {
  margin-top: 12px;
  border: 1px solid #cbd5e1;
  border-radius: 10px;
  padding: 10px 14px;
  background: #f8fafc;
  color: #334155;
}
.log-block summary {
  cursor: pointer;
  color: #2563eb;
  font-weight: 900;
}
.log-block pre {
  margin: 8px 0 0;
  max-height: 280px;
  overflow: auto;
  white-space: pre-wrap;
  font-size: 12px;
  line-height: 1.5;
}
.result-content,
.summary-block {
  display: grid;
  gap: 14px;
}
.history-detail-card {
  display: grid;
  gap: 18px;
  margin-bottom: 18px;
  border: 1px solid #bfdbfe;
  border-radius: 16px;
  padding: 18px;
  background: linear-gradient(135deg, #eff6ff 0%, #ffffff 45%, #f8fafc 100%);
}
.history-detail-header {
  display: flex;
  justify-content: space-between;
  gap: 14px;
  align-items: flex-start;
}
.history-detail-header h3 {
  margin: 0 0 6px;
  color: #0f172a;
  font-size: 18px;
}
.history-detail-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 10px;
  align-items: center;
}
.history-detail-header > div:first-child span,
.history-detail-actions span {
  color: #64748b;
  font-size: 13px;
  font-weight: 800;
  word-break: break-all;
}
.detail-overview-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 12px;
}
.detail-overview-grid article {
  display: grid;
  gap: 4px;
  border: 1px solid #dbeafe;
  border-radius: 14px;
  padding: 14px;
  background: rgba(255, 255, 255, 0.85);
}
.detail-overview-grid span,
.detail-overview-grid small {
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
}
.detail-overview-grid strong {
  color: #0f172a;
  font-size: 24px;
  font-weight: 950;
}
.level-distribution-list {
  display: grid;
  gap: 10px;
}
.level-distribution-row {
  display: grid;
  grid-template-columns: 190px minmax(160px, 1fr) 64px;
  align-items: center;
  gap: 12px;
}
.level-distribution-label {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #475569;
}
.level-distribution-label strong {
  min-width: 52px;
  color: #0f172a;
}
.level-dot {
  width: 10px;
  height: 10px;
  border-radius: 999px;
}
.level-bar-track {
  height: 10px;
  overflow: hidden;
  border-radius: 999px;
  background: #e2e8f0;
}
.level-bar-fill {
  height: 100%;
  border-radius: inherit;
}
.level-percent {
  color: #475569;
  font-size: 12px;
  font-weight: 900;
  text-align: right;
}
.parse-quality {
  display: grid;
  grid-template-columns: 120px 1fr;
  gap: 18px;
  align-items: center;
}
.parse-quality-ring {
  display: grid;
  place-items: center;
  width: 104px;
  height: 104px;
  border-radius: 999px;
  border: 12px solid #2563eb;
  background: #ffffff;
  color: #0f172a;
  font-size: 20px;
  font-weight: 950;
}

.level-summary-grid,
.parse-stats-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(140px, 1fr));
  gap: 12px;
}
.level-summary-card,
.parse-stats-grid div {
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 12px;
  background: #f8fafc;
}
.level-summary-card span,
.parse-stats-grid dt {
  display: block;
  margin-bottom: 6px;
  color: #64748b;
  font-size: 12px;
  font-weight: 900;
}
.level-summary-card strong,
.parse-stats-grid dd {
  margin: 0;
  color: #0f172a;
  font-size: 22px;
  font-weight: 900;
}
.notice--warning {
  border-color: #fde68a;
  background: #fffbeb;
  color: #92400e;
}
@media (max-width: 980px) {
  .spark-submit-heading {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
