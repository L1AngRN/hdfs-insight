<template>
  <section class="query-page">
    <div class="query-hero">
      <div>
        <span class="eyebrow">Spark on YARN</span>
        <h1>Spark 分布式日志级别分析</h1>
        <p>
          选择 HDFS 中已有的日志文件提交到 YARN 集群运行 Spark 作业，结果写入 HDFS
          输出目录，并可同步持久化到 HBase。
        </p>
      </div>
      <div class="principle-card">
        <strong>提交方式</strong>
        <span
          >后端使用 spark-submit + cluster 模式将 Fat JAR 提交到 YARN，前端通过 jobId
          持续轮询状态。</span
        >
      </div>
    </div>

    <form class="panel spark-submit-panel" @submit.prevent="submitJob">
      <div class="panel-heading">
        <h2>提交 Spark 作业</h2>
        <span>选择 HDFS 日志 → 确认输出目录 → 提交计算</span>
      </div>

      <div class="spark-submit-grid">
        <article class="spark-step-card">
          <span class="step-index">Step 1</span>
          <h3>选择 HDFS 日志文件</h3>
          <p>请选择已经上传到 HDFS 的 .log 或 .txt 文件。也可以在高级模式下手动录入路径。</p>
          <div class="selected-path">
            <span>当前输入</span>
            <strong>{{ form.inputPath || '尚未选择日志文件' }}</strong>
          </div>
          <div class="step-actions">
            <button type="button" @click="openPicker">选择 HDFS 日志文件</button>
            <button type="button" class="ghost-button" @click="showManualInput = !showManualInput">
              {{ showManualInput ? '收起手动录入' : '手动录入路径' }}
            </button>
          </div>
          <label v-if="showManualInput" class="manual-path-field">
            HDFS 输入路径
            <input
              v-model="form.inputPath"
              placeholder="/course/logs/Zookeeper.log"
              @input="handleInputPathChange"
            />
          </label>
        </article>

        <article class="spark-step-card">
          <span class="step-index">Step 2</span>
          <h3>确认输出目录</h3>
          <p>系统会根据日志文件名自动生成输出目录；如需演示固定路径，可手动修改。</p>
          <label class="manual-path-field">
            HDFS 输出目录
            <input
              v-model="form.outputPath"
              placeholder="后端可在为空时自动生成"
              @input="outputEdited = true"
            />
          </label>
          <div class="step-actions">
            <button type="button" class="mini-button" @click="regenerateOutputPath">重新生成</button>
            <button type="button" class="ghost-button" @click="clearOutputPath">
              清空并交给后端生成
            </button>
          </div>
        </article>

        <article class="spark-step-card spark-step-card--submit">
          <span class="step-index">Step 3</span>
          <h3>提交与持久化</h3>
          <p>写入 HBase 后，可在下方读取 Spark 写入的日志级别统计快照。</p>
          <label class="inline-checkbox">
            <input v-model="form.writeToHBase" type="checkbox" />
            <span>写入 HBase</span>
          </label>
          <div class="step-actions">
            <button type="submit" :disabled="submitting">
              {{ submitting ? '提交中…' : '提交 Spark 作业' }}
            </button>
            <button type="button" class="ghost-button" :disabled="loadingList" @click="refreshJobs">
              {{ loadingList ? '刷新中…' : '刷新列表' }}
            </button>
          </div>
        </article>
      </div>
    </form>

    <section v-if="pickerOpen" class="panel hdfs-picker">
      <div class="panel-heading">
        <h2>选择 HDFS 日志文件</h2>
        <button type="button" class="ghost-button" @click="closePicker">关闭</button>
      </div>

      <div class="picker-toolbar">
        <button
          type="button"
          class="icon-button"
          :disabled="pickerLoading || pickerCurrentPath === '/'"
          @click="goPickerParent"
        >
          返回上级
        </button>
        <nav class="breadcrumb-bar" aria-label="HDFS 选择器路径面包屑">
          <template v-for="(segment, index) in pickerBreadcrumbSegments" :key="segment.path">
            <button
              type="button"
              class="breadcrumb-item"
              :class="{ active: segment.path === pickerCurrentPath }"
              :disabled="pickerLoading || segment.path === pickerCurrentPath"
              @click="jumpPickerPath(segment.path)"
            >
              {{ segment.name }}
            </button>
            <span v-if="index < pickerBreadcrumbSegments.length - 1" class="breadcrumb-separator">/</span>
          </template>
        </nav>
        <button type="button" :disabled="pickerLoading" @click="loadPicker">
          {{ pickerLoading ? '刷新中…' : '刷新' }}
        </button>
      </div>

      <form class="path-entry" @submit.prevent="loadPicker">
        <label class="path-field">
          <span>跳转目录</span>
          <input v-model="pickerPathInput" aria-label="HDFS 选择器路径" placeholder="/course/logs" />
        </label>
        <button type="submit" :disabled="pickerLoading">打开目录</button>
      </form>

      <p v-if="pickerError" class="notice notice--error">{{ pickerError }}</p>
      <p v-else class="notice notice--warn">只能选择 .log 或 .txt 文件；目录可继续打开浏览。</p>

      <div class="explorer-content">
        <div class="explorer-statusbar">
          <span>当前位置：{{ pickerCurrentPath }}</span>
          <span>{{ pickerFiles.length }} 个项目</span>
        </div>
        <div class="table-wrap explorer-table-wrap">
          <table class="explorer-table picker-table">
            <thead>
              <tr>
                <th>名称</th>
                <th>类型</th>
                <th>大小</th>
                <th>修改日期</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="pickerFiles.length === 0 && !pickerLoading">
                <td class="empty-row" colspan="5">当前目录为空</td>
              </tr>
              <tr v-for="item in pickerFiles" :key="item.path">
                <td>
                  <button type="button" class="file-name-button" @click="openPickerItem(item)">
                    <span class="file-icon" aria-hidden="true">{{ item.type === 'DIRECTORY' ? '▸' : '·' }}</span>
                    <span>{{ item.name }}</span>
                  </button>
                </td>
                <td>{{ item.type === 'DIRECTORY' ? '文件夹' : '文件' }}</td>
                <td>{{ item.type === 'FILE' && item.sizeBytes !== null ? formatBytes(item.sizeBytes) : '-' }}</td>
                <td>{{ item.modificationTime ? formatInstant(item.modificationTime) : '-' }}</td>
                <td class="actions-cell">
                  <button
                    v-if="item.type === 'DIRECTORY'"
                    type="button"
                    class="mini-button"
                    @click="enterPickerDirectory(item.path)"
                  >
                    打开
                  </button>
                  <button
                    v-else-if="isLogFile(item.path)"
                    type="button"
                    class="mini-button"
                    @click="selectLogFile(item)"
                  >
                    选择
                  </button>
                  <span v-else class="muted-text">非日志文件</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </section>

    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>
    <p v-if="!errorMessage && hint" class="notice notice--warn">{{ hint }}</p>

    <section class="panel">
      <div class="panel-heading">
        <h2>作业历史</h2>
        <span>{{ jobs.length }} 条记录 · 自动刷新 5 秒</span>
      </div>
      <div v-if="!jobs.length" class="empty-state">
        暂无作业记录，选择一个 HDFS 日志文件并提交 Spark 作业开始测试。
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

    <section v-if="selectedJob" class="panel">
      <div class="panel-heading">
        <h2>HBase 持久化结果</h2>
        <div class="actions-cell">
          <RouterLink class="ghost-button" :to="buildMetadataHistoryRoute('log', selectedJob.inputPath)">
            日志趋势
          </RouterLink>
          <span>{{ loadingHistory ? '读取中…' : `${logHistory.length} 条快照` }}</span>
        </div>
      </div>
      <p v-if="historyError" class="notice notice--error">{{ historyError }}</p>
      <div v-else-if="loadingHistory" class="empty-state">
        正在从 HBase 读取 Spark 写入的日志级别统计。
      </div>
      <div v-else-if="latestLogSnapshot" class="history-result">
        <dl class="key-value-list">
          <div>
            <dt>来源</dt>
            <dd>{{ latestLogSnapshot.fields.source ?? '—' }}</dd>
          </div>
          <div>
            <dt>快照时间</dt>
            <dd>{{ formatInstant(latestLogSnapshot.capturedAt) }}</dd>
          </div>
          <div>
            <dt>计算耗时</dt>
            <dd>{{ formatDuration(Number(latestLogSnapshot.fields.durationMs ?? 0)) }}</dd>
          </div>
          <div>
            <dt>RowKey</dt>
            <dd>{{ latestLogSnapshot.rowKey }}</dd>
          </div>
        </dl>
        <div class="level-grid">
          <article v-for="item in latestLevelCounts" :key="item.level" class="level-card">
            <span>{{ item.level }}</span>
            <strong>{{ item.count }}</strong>
          </article>
        </div>
      </div>
      <div v-else class="empty-state">
        暂无 HBase 快照；确认提交时勾选“写入 HBase”，并等待 Spark 作业成功结束。
      </div>
    </section>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getHistory } from '@/features/metadata-history/api/metadataHistoryApi'
import type { MetadataHistoryEntry } from '@/features/metadata-history/types/metadataHistory'
import { buildMetadataHistoryRoute } from '@/features/metadata-history/utils/metadataHistoryRoute'
import { listFiles } from '@/features/hdfs-file-query/api/fileQueryApi'
import type { FileMetadata } from '@/features/hdfs-file-query/types/fileQuery'
import { getSparkJob, listSparkJobs, submitLogLevelJob } from '@/features/spark-jobs/api/sparkApi'
import type { SparkJobResponse } from '@/features/spark-jobs/types/spark'
import { getErrorMessage } from '@/shared/api/request'
import { formatBytes } from '@/shared/utils/storageFormat'

const REFRESH_INTERVAL_MS = 5000
const HISTORY_LIMIT = 10
const DEFAULT_INPUT_PATH = '/course/logs/Zookeeper.log'
const DEFAULT_PICKER_PATH = '/course/logs'
const DEFAULT_OUTPUT_BASE_DIR = '/course/spark-output/loglevel'
const LEVELS = ['INFO', 'WARN', 'ERROR', 'DEBUG', 'TRACE', 'OTHER']

const route = useRoute()
const initialInputPath = normalizePath((route.query.inputPath as string | undefined) ?? DEFAULT_INPUT_PATH)

const form = reactive({
  inputPath: initialInputPath,
  outputPath: buildSuggestedOutputPath(initialInputPath),
  writeToHBase: true,
})

const jobs = ref<SparkJobResponse[]>([])
const selectedJobId = ref<string | null>(null)
const submitting = ref(false)
const loadingList = ref(false)
const errorMessage = ref('')
const hint = ref('')
const loadingHistory = ref(false)
const historyError = ref('')
const logHistory = ref<MetadataHistoryEntry[]>([])
const outputEdited = ref(false)
const showManualInput = ref(false)

const pickerOpen = ref(false)
const pickerPathInput = ref(parentPath(initialInputPath) || DEFAULT_PICKER_PATH)
const pickerCurrentPath = ref(pickerPathInput.value)
const pickerFiles = ref<FileMetadata[]>([])
const pickerLoading = ref(false)
const pickerError = ref('')

const selectedJob = computed(
  () => jobs.value.find((item) => item.jobId === selectedJobId.value) ?? null,
)
const latestLogSnapshot = computed(() => logHistory.value[0] ?? null)
const latestLevelCounts = computed(() => {
  const fields = latestLogSnapshot.value?.fields
  if (!fields?.levelCounts) return LEVELS.map((level) => ({ level, count: 0 }))
  try {
    const parsed = JSON.parse(fields.levelCounts) as Record<string, number>
    return LEVELS.map((level) => ({ level, count: parsed[level] ?? 0 }))
  } catch {
    return LEVELS.map((level) => ({ level, count: 0 }))
  }
})
const pickerBreadcrumbSegments = computed(() => {
  const segments = pickerCurrentPath.value.split('/').filter(Boolean)
  const breadcrumbs = [{ name: '根目录', path: '/' }]
  let path = ''
  for (const segment of segments) {
    path += `/${segment}`
    breadcrumbs.push({ name: segment, path })
  }
  return breadcrumbs
})

let timer: number | null = null

async function submitJob() {
  if (!form.inputPath.trim()) {
    errorMessage.value = '请先选择或输入 HDFS 日志文件路径'
    return
  }
  submitting.value = true
  errorMessage.value = ''
  hint.value = ''
  try {
    const job = await submitLogLevelJob({
      inputPath: normalizePath(form.inputPath),
      outputPath: form.outputPath.trim(),
      writeToHBase: form.writeToHBase,
    })
    selectedJobId.value = job.jobId
    form.outputPath = job.outputPath
    hint.value = `作业 ${shortJobId(job.jobId)} 已提交，正在等待 YARN 调度。`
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
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    loadingList.value = false
  }
}

async function refreshHistory() {
  if (!selectedJob.value) {
    logHistory.value = []
    historyError.value = ''
    return
  }
  loadingHistory.value = true
  historyError.value = ''
  try {
    logHistory.value = await getHistory('log', selectedJob.value.inputPath, HISTORY_LIMIT)
  } catch (error) {
    logHistory.value = []
    historyError.value = getErrorMessage(error)
  } finally {
    loadingHistory.value = false
  }
}

async function loadPicker() {
  pickerLoading.value = true
  pickerError.value = ''
  pickerCurrentPath.value = normalizePath(pickerPathInput.value)
  try {
    pickerFiles.value = await listFiles(pickerCurrentPath.value)
  } catch (error) {
    pickerFiles.value = []
    pickerError.value = getErrorMessage(error)
  } finally {
    pickerLoading.value = false
  }
}

function openPicker() {
  pickerOpen.value = true
  if (!pickerFiles.value.length) {
    void loadPicker()
  }
}

function closePicker() {
  pickerOpen.value = false
}

function openPickerItem(item: FileMetadata) {
  if (item.type === 'DIRECTORY') {
    enterPickerDirectory(item.path)
  } else if (isLogFile(item.path)) {
    selectLogFile(item)
  }
}

function enterPickerDirectory(path: string) {
  jumpPickerPath(path)
}

function jumpPickerPath(path: string) {
  pickerPathInput.value = path
  void loadPicker()
}

function goPickerParent() {
  if (pickerCurrentPath.value === '/') return
  jumpPickerPath(parentPath(pickerCurrentPath.value) || '/')
}

function selectLogFile(item: FileMetadata) {
  form.inputPath = item.path
  form.outputPath = buildSuggestedOutputPath(item.path)
  outputEdited.value = false
  pickerOpen.value = false
  errorMessage.value = ''
}

function handleInputPathChange() {
  form.inputPath = normalizePath(form.inputPath)
  form.outputPath = buildSuggestedOutputPath(form.inputPath)
  outputEdited.value = false
}

function regenerateOutputPath() {
  form.outputPath = buildSuggestedOutputPath(form.inputPath)
  outputEdited.value = false
}

function clearOutputPath() {
  form.outputPath = ''
  outputEdited.value = true
}

function selectJob(jobId: string) {
  selectedJobId.value = jobId
  refreshJobs()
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

function buildSuggestedOutputPath(inputPath: string) {
  const normalized = normalizePath(inputPath)
  const name = normalized.split('/').filter(Boolean).pop() ?? 'log'
  const stem = name.includes('.') ? name.slice(0, name.lastIndexOf('.')) : name
  const safeStem = stem.replace(/[^A-Za-z0-9._-]/g, '-') || 'log'
  const now = new Date()
  const date = [
    now.getFullYear(),
    String(now.getMonth() + 1).padStart(2, '0'),
    String(now.getDate()).padStart(2, '0'),
  ].join('')
  const time = [
    String(now.getHours()).padStart(2, '0'),
    String(now.getMinutes()).padStart(2, '0'),
    String(now.getSeconds()).padStart(2, '0'),
  ].join('')
  return `${DEFAULT_OUTPUT_BASE_DIR}/${safeStem}-${date}-${time}`
}

function normalizePath(value: string) {
  const trimmed = value.trim() || '/'
  const normalized = trimmed.startsWith('/') || trimmed.startsWith('hdfs://') ? trimmed : `/${trimmed}`
  return normalized.length > 1 ? normalized.replace(/\/+$/, '') : normalized
}

function parentPath(path: string) {
  const normalized = normalizePath(path)
  if (normalized === '/' || normalized.startsWith('hdfs://')) return DEFAULT_PICKER_PATH
  return normalized.slice(0, normalized.lastIndexOf('/')) || '/'
}

function isLogFile(path: string) {
  return /\.(log|txt)$/i.test(path)
}

watch(
  selectedJob,
  () => {
    void refreshHistory()
  },
  { immediate: true },
)

watch(
  () => route.query.inputPath,
  (value) => {
    if (typeof value !== 'string') return
    const normalized = normalizePath(value)
    form.inputPath = normalized
    pickerPathInput.value = parentPath(normalized) || DEFAULT_PICKER_PATH
    pickerCurrentPath.value = pickerPathInput.value
    form.outputPath = buildSuggestedOutputPath(normalized)
    outputEdited.value = false
  },
)

onMounted(() => {
  refreshJobs()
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
.spark-submit-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}
.spark-step-card {
  border: 1px solid #e2e8f0;
  border-radius: 16px;
  padding: 16px;
  background: #f8fafc;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.spark-step-card h3 {
  margin: 0;
  color: #0f172a;
}
.spark-step-card p {
  margin: 0;
  color: #64748b;
  line-height: 1.6;
}
.spark-step-card--submit {
  background: #eff6ff;
}
.step-index {
  width: fit-content;
  border-radius: 999px;
  padding: 4px 10px;
  background: #dbeafe;
  color: #1d4ed8;
  font-size: 12px;
  font-weight: 900;
}
.selected-path {
  display: grid;
  gap: 6px;
  border-radius: 12px;
  padding: 12px;
  background: #ffffff;
  border: 1px dashed #cbd5e1;
}
.selected-path span,
.muted-text {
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
  margin-top: auto;
}
.manual-path-field {
  display: grid;
  gap: 8px;
  color: #334155;
  font-size: 13px;
  font-weight: 800;
}
.inline-checkbox {
  flex-direction: row;
  align-items: center;
  gap: 8px;
  min-height: 42px;
}
.inline-checkbox input {
  min-height: auto;
  width: 16px;
  height: 16px;
}
.hdfs-picker {
  display: grid;
  gap: 14px;
}
.picker-toolbar {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  gap: 12px;
  align-items: center;
}
.picker-table .file-name-button {
  width: 100%;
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
.history-result {
  display: grid;
  gap: 16px;
}
.level-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(110px, 1fr));
  gap: 12px;
}
.level-card {
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 14px;
  display: grid;
  gap: 8px;
  background: #f8fafc;
}
.level-card span {
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
}
.level-card strong {
  font-size: 26px;
  color: #0f172a;
}
@media (max-width: 980px) {
  .spark-submit-grid {
    grid-template-columns: 1fr;
  }
  .picker-toolbar {
    grid-template-columns: 1fr;
  }
}
</style>
