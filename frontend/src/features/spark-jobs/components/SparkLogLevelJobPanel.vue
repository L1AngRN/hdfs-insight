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
        <button type="button" class="ghost-button" :disabled="loadingList" @click="refreshJobs">
          {{ loadingList ? '刷新中…' : '刷新作业' }}
        </button>
      </div>
    </div>

    <div class="selected-path">
      <span>当前日志文件</span>
      <strong>{{ currentInputPath || '请先在上方选择 HDFS 日志文件' }}</strong>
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
    </div>
  </section>

  <section class="panel">
    <div class="panel-heading">
      <h2>作业历史</h2>
      <span>{{ jobs.length }} 条记录 · 自动刷新 5 秒</span>
    </div>
    <div v-if="!jobs.length" class="empty-state">
      暂无作业记录，选择一个 HDFS 日志文件并提交 Spark 作业开始分析。
    </div>
    <div v-else class="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Job ID</th>
            <th>状态</th>
            <th>YARN 应用</th>
            <th>输入</th>
            <th>输出</th>
            <th>耗时</th>
            <th>提交时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="job in jobs"
            :key="job.jobId"
            :class="{ selected: selectedJob?.jobId === job.jobId }"
          >
            <td>{{ shortJobId(job.jobId) }}</td>
            <td>
              <span class="status-pill" :data-status="job.status">{{ job.status }}</span>
            </td>
            <td>{{ job.yarnAppId ?? '—' }}</td>
            <td class="path-cell">{{ job.inputPath }}</td>
            <td class="path-cell">{{ job.outputPath }}</td>
            <td>{{ formatDuration(displayDuration(job)) }}</td>
            <td>{{ formatInstant(job.submittedAt) }}</td>
            <td class="actions-cell">
              <button type="button" class="mini-button" @click="selectJob(job.jobId)">
                详情
              </button>
              <button
                v-if="isJobActive(job)"
                type="button"
                class="mini-button mini-button--danger"
                :disabled="cancelingJobId === job.jobId"
                @click="cancelJob(job.jobId)"
              >
                {{ cancelingJobId === job.jobId ? '取消中…' : '取消' }}
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>

  <section v-if="selectedJob" class="panel">
    <div class="panel-heading">
      <h2>作业详情</h2>
      <span>{{ selectedJob.jobId }}</span>
    </div>
    <dl class="key-value-list">
      <div>
        <dt>状态</dt>
        <dd>{{ selectedJob.status }}</dd>
      </div>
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
      <div v-if="selectedJob.lastUpdatedAt">
        <dt>最后更新</dt>
        <dd>{{ formatInstant(selectedJob.lastUpdatedAt) }}</dd>
      </div>
      <div v-if="selectedJob.lastLogAt">
        <dt>最后日志</dt>
        <dd>{{ formatInstant(selectedJob.lastLogAt) }}</dd>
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
  </section>

  <section v-if="selectedJob" class="panel">
    <div class="panel-heading">
      <h2>日志分析结果</h2>
      <span v-if="selectedJob.status === 'SUCCESS' && logLevelResult && isLegacyResult">
        旧版结果 · 仅总量统计
      </span>
      <span v-else-if="selectedJob.status === 'SUCCESS' && logLevelResult">
        总量统计 + {{ logLevelResult.bucketMinutes }} 分钟/桶趋势 · {{ logLevelResult.timestampZone ?? '默认时区' }}
      </span>
      <span v-else>当前选中作业结果</span>
    </div>


    <div v-if="resultError" class="notice notice--error result-error">
      <span>{{ resultError }}</span>
      <button type="button" class="mini-button" @click="retryLoadResult">重新读取结果</button>
    </div>
    <div v-else-if="selectedJob.status === 'FAILED'" class="empty-state">
      作业执行失败，请查看作业详情中的错误信息。
    </div>
    <div v-else-if="selectedJob.status === 'TIMEOUT'" class="empty-state">
      作业执行超时，后端已尝试停止 spark-submit/YARN 应用，请查看作业详情中的诊断信息。
    </div>
    <div v-else-if="selectedJob.status === 'CANCELLED'" class="empty-state">
      作业已取消，不会读取 Spark 输出结果。
    </div>
    <div v-else-if="selectedJob.status !== 'SUCCESS'" class="empty-state">
      作业未完成，暂不读取结果。Spark 作业成功后会展示日志事件时间折线图。
    </div>
    <div v-else-if="loadingResult" class="empty-state">
      正在读取 Spark 输出 JSON。
    </div>
    <div v-else-if="!logLevelResult" class="empty-state">
      请选择成功完成的 Spark 作业查看结果。
    </div>
    <div v-else class="result-content">
      <div v-if="logLevelResult.timeSeries.length" class="chart-card">
        <EChartPanel :option="timeSeriesChartOption" label="日志级别按事件时间分桶趋势图" />
      </div>
      <div v-else-if="isLegacyResult" class="empty-state">
        当前选中的作业是旧版 Spark 输出，只包含整份日志级别总量，没有 timeSeries 和 parseStats。请使用最新 spark-jobs jar 重新提交作业，才会生成时间分桶趋势。
      </div>
      <div v-else class="empty-state">
        作业已完成，但未能从日志内容中识别时间戳，请确认日志行包含 yyyy-MM-dd HH:mm:ss 或 ISO-8601 时间。
      </div>

      <div class="summary-block">
        <h3>整份日志级别总量</h3>
        <div class="level-summary-grid">
          <article v-for="level in LEVELS" :key="level" class="level-summary-card">
            <span>{{ level }}</span>
            <strong>{{ logLevelResult.levelCounts[level] ?? 0 }}</strong>
          </article>
        </div>
      </div>

      <div v-if="logLevelResult.parseStats" class="summary-block">
        <h3>时间戳解析统计</h3>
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
        <p v-if="logLevelResult.parseStats.timestampUnmatchedLines" class="notice notice--warning">
          部分日志未识别时间戳，已计入总量统计，但不会进入时间分桶趋势图。
        </p>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { EChartsOption } from 'echarts'
import {
  cancelSparkJob,
  getSparkJob,
  getSparkLogLevelResult,
  listSparkJobs,
  submitLogLevelJob,
} from '@/features/spark-jobs/api/sparkApi'
import type { SparkJobResponse, SparkLogLevelResult } from '@/features/spark-jobs/types/spark'
import { getErrorMessage } from '@/shared/api/request'
import EChartPanel from '@/shared/components/chart/EChartPanel.vue'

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

const selectedJob = computed(
  () => jobs.value.find((item) => item.jobId === selectedJobId.value) ?? null,
)
const activeJobInProgress = computed(
  () => selectedJob.value?.status === 'PENDING' || selectedJob.value?.status === 'RUNNING',
)
const isLegacyResult = computed(
  () => Boolean(logLevelResult.value) && !logLevelResult.value?.parseStats && !logLevelResult.value?.timeSeries.length,
)

const timeSeriesChartOption = computed<EChartsOption>(() => {
  const points = logLevelResult.value?.timeSeries ?? []
  return {
    color: LEVELS.map((level) => LEVEL_COLORS[level]),
    tooltip: { trigger: 'axis' },
    legend: { top: 0, data: [...LEVELS] },
    grid: { top: 52, left: 48, right: 24, bottom: 64 },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: points.map((point) => formatInstant(point.bucketStart)),
      axisLabel: { rotate: 25 },
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: '#e2e8f0' } },
    },
    series: LEVELS.map((level) => ({
      name: level,
      type: 'line' as const,
      smooth: true,
      symbol: 'circle',
      data: points.map((point) => point.levelCounts[level] ?? 0),
    })),
  }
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

function fillLevelCounts(counts: Record<string, number> | undefined) {
  return LEVELS.reduce<Record<string, number>>((normalized, level) => {
    normalized[level] = counts?.[level] ?? 0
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
    resetResult()
  },
)

onMounted(() => {
  void refreshJobs()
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
.chart-card {
  border: 1px solid #e2e8f0;
  border-radius: 14px;
  padding: 14px;
  background: #ffffff;
}
.summary-block h3 {
  margin: 0;
  color: #0f172a;
  font-size: 16px;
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
