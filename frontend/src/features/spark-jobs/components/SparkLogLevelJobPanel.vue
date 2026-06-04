<template>
  <section class="panel spark-submit-panel">
    <div class="panel-heading spark-submit-heading">
      <div>
        <h2>提交日志分析</h2>
        <span>Spark on YARN 读取完整日志文件；输出目录由系统自动生成，结果默认保存到历史记录。</span>
      </div>
      <div class="step-actions">
        <button type="button" :disabled="submitting || !currentInputPath" @click="submitJob">
          <span v-if="submitting" class="loading-spinner" aria-hidden="true"></span>
          {{ submitting ? '提交中…' : '提交 Spark 作业' }}
        </button>
        <button type="button" class="ghost-button" :disabled="loadingList" @click="refreshJobs">
          {{ loadingList ? '刷新中…' : '刷新作业' }}
        </button>
        <button
          type="button"
          class="ghost-button"
          :disabled="loadingHistory || !currentInputPath"
          @click="toggleHistory"
        >
          {{ historyVisible ? '收起历史记录' : '查看历史记录' }}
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
            <td>{{ formatDuration(job.durationMs) }}</td>
            <td>{{ formatInstant(job.submittedAt) }}</td>
            <td class="actions-cell">
              <button type="button" class="mini-button" @click="selectJob(job.jobId)">
                详情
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
        <dd>{{ formatDuration(selectedJob.durationMs) }}</dd>
      </div>
    </dl>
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

  <section v-if="historyVisible" class="panel">
    <div class="panel-heading">
      <h2>分析历史记录</h2>
      <span>{{ loadingHistory ? '读取中…' : `${logHistory.length} 条记录` }}</span>
    </div>
    <p v-if="historyError" class="notice notice--error">{{ historyError }}</p>
    <div v-else-if="loadingHistory" class="empty-state">
      正在读取当前日志的历史分析记录。
    </div>
    <div v-else-if="!logHistory.length" class="empty-state">
      暂无历史记录。提交 Spark 作业后，作业成功并写入 HBase 时这里会显示记录。
    </div>
    <div v-else class="table-wrap">
      <table>
        <thead>
          <tr>
            <th>分析时间</th>
            <th>来源</th>
            <th>耗时</th>
            <th>ERROR</th>
            <th>WARN</th>
            <th>INFO</th>
            <th>DEBUG</th>
            <th>OTHER</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="entry in logHistory" :key="entry.rowKey">
            <td>{{ formatInstant(entry.capturedAt) }}</td>
            <td>{{ entry.fields.source ?? '—' }}</td>
            <td>{{ formatDuration(Number(entry.fields.durationMs ?? 0)) }}</td>
            <td>{{ levelCount(entry, 'ERROR') }}</td>
            <td>{{ levelCount(entry, 'WARN') }}</td>
            <td>{{ levelCount(entry, 'INFO') }}</td>
            <td>{{ levelCount(entry, 'DEBUG') }}</td>
            <td>{{ levelCount(entry, 'OTHER') }}</td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { getHistory } from '@/features/metadata-history/api/metadataHistoryApi'
import type { MetadataHistoryEntry } from '@/features/metadata-history/types/metadataHistory'
import { getSparkJob, listSparkJobs, submitLogLevelJob } from '@/features/spark-jobs/api/sparkApi'
import type { SparkJobResponse } from '@/features/spark-jobs/types/spark'
import { getErrorMessage } from '@/shared/api/request'

const props = defineProps<{
  path: string
}>()

const REFRESH_INTERVAL_MS = 5000
const HISTORY_LIMIT = 10

const currentInputPath = ref(normalizePath(props.path))
const jobs = ref<SparkJobResponse[]>([])
const selectedJobId = ref<string | null>(null)
const submitting = ref(false)
const loadingList = ref(false)
const errorMessage = ref('')
const loadingHistory = ref(false)
const historyError = ref('')
const logHistory = ref<MetadataHistoryEntry[]>([])
const historyVisible = ref(false)

const selectedJob = computed(
  () => jobs.value.find((item) => item.jobId === selectedJobId.value) ?? null,
)
const activeJobInProgress = computed(
  () => selectedJob.value?.status === 'PENDING' || selectedJob.value?.status === 'RUNNING',
)

let timer: number | null = null

async function submitJob() {
  if (!currentInputPath.value) {
    errorMessage.value = '请先选择 HDFS 日志文件'
    return
  }
  submitting.value = true
  errorMessage.value = ''
  try {
    const job = await submitLogLevelJob({
      inputPath: currentInputPath.value,
      outputPath: '',
      writeToHBase: true,
    })
    selectedJobId.value = job.jobId
    await refreshJobs()
    if (historyVisible.value) {
      await refreshHistory()
    }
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
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    loadingList.value = false
  }
}

async function refreshHistory() {
  if (!currentInputPath.value) {
    logHistory.value = []
    historyError.value = ''
    return
  }
  loadingHistory.value = true
  historyError.value = ''
  try {
    logHistory.value = await getHistory('log', currentInputPath.value, HISTORY_LIMIT)
  } catch (error) {
    logHistory.value = []
    historyError.value = getErrorMessage(error)
  } finally {
    loadingHistory.value = false
  }
}

async function toggleHistory() {
  historyVisible.value = !historyVisible.value
  if (historyVisible.value) {
    await refreshHistory()
  }
}

function selectJob(jobId: string) {
  selectedJobId.value = jobId
  void refreshJobs()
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
    logHistory.value = []
    historyVisible.value = false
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
.status-pill[data-status='FAILED'] {
  background: #fee2e2;
  color: #991b1b;
}
.status-pill[data-status='RUNNING'] {
  background: #dbeafe;
  color: #1d4ed8;
}
.status-pill[data-status='PENDING'] {
  background: #fef3c7;
  color: #92400e;
}
.log-block {
  margin-top: 12px;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  padding: 10px 14px;
  background: #0f172a;
  color: #f8fafc;
}
.log-block summary {
  cursor: pointer;
  color: #93c5fd;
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
@media (max-width: 980px) {
  .spark-submit-heading {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
