<template>
  <section class="query-page">
    <div class="query-hero">
      <div>
        <span class="eyebrow">D 组 · Spark on YARN</span>
        <h1>Spark 分布式日志级别分析</h1>
        <p>把 HDFS 上的日志路径提交到 YARN 集群运行 Spark 作业，结果同时落地 HDFS 与 HBase，便于与单机分析进行对照。</p>
      </div>
      <div class="principle-card">
        <strong>提交方式</strong>
        <span>后端使用 spark-submit + cluster 模式将 Fat JAR 提交到 YARN，前端通过 jobId 持续轮询状态。</span>
      </div>
    </div>

    <form class="toolbar-card spark-toolbar" @submit.prevent="submitJob">
      <label>HDFS 输入路径<input v-model="form.inputPath" placeholder="/course/logs/Zookeeper.log" /></label>
      <label>HDFS 输出目录<input v-model="form.outputPath" placeholder="/course/spark-output/loglevel" /></label>
      <label class="inline-checkbox"><input v-model="form.writeToHBase" type="checkbox" /><span>写入 HBase</span></label>
      <button type="submit" :disabled="submitting">{{ submitting ? '提交中…' : '提交 Spark 作业' }}</button>
      <button type="button" class="ghost-button" :disabled="loadingList" @click="refreshJobs">{{ loadingList ? '刷新中…' : '刷新列表' }}</button>
    </form>

    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>
    <p v-if="!errorMessage && hint" class="notice notice--warn">{{ hint }}</p>

    <section class="panel">
      <div class="panel-heading">
        <h2>作业历史</h2>
        <span>{{ jobs.length }} 条记录 · 自动刷新 5 秒</span>
      </div>
      <div v-if="!jobs.length" class="empty-state">暂无作业记录，提交一个新的 Spark 作业开始测试。</div>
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
            <tr v-for="job in jobs" :key="job.jobId" :class="{ selected: selectedJob?.jobId === job.jobId }">
              <td>{{ shortJobId(job.jobId) }}</td>
              <td><span class="status-pill" :data-status="job.status">{{ job.status }}</span></td>
              <td>{{ job.yarnAppId ?? '—' }}</td>
              <td class="path-cell">{{ job.inputPath }}</td>
              <td class="path-cell">{{ job.outputPath }}</td>
              <td>{{ formatDuration(job.durationMs) }}</td>
              <td>{{ formatInstant(job.submittedAt) }}</td>
              <td class="actions-cell">
                <button type="button" class="mini-button" @click="selectJob(job.jobId)">详情</button>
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
        <div><dt>状态</dt><dd>{{ selectedJob.status }}</dd></div>
        <div><dt>YARN 应用</dt><dd>{{ selectedJob.yarnAppId ?? '—' }}</dd></div>
        <div><dt>输入路径</dt><dd>{{ selectedJob.inputPath }}</dd></div>
        <div><dt>输出路径</dt><dd>{{ selectedJob.outputPath }}</dd></div>
        <div><dt>提交时间</dt><dd>{{ formatInstant(selectedJob.submittedAt) }}</dd></div>
        <div><dt>启动时间</dt><dd>{{ selectedJob.startedAt ? formatInstant(selectedJob.startedAt) : '—' }}</dd></div>
        <div><dt>结束时间</dt><dd>{{ selectedJob.finishedAt ? formatInstant(selectedJob.finishedAt) : '—' }}</dd></div>
        <div><dt>耗时</dt><dd>{{ formatDuration(selectedJob.durationMs) }}</dd></div>
      </dl>
      <p v-if="selectedJob.errorMessage" class="notice notice--error">{{ selectedJob.errorMessage }}</p>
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
        <span>{{ loadingHistory ? '读取中…' : `${logHistory.length} 条快照` }}</span>
      </div>
      <p v-if="historyError" class="notice notice--error">{{ historyError }}</p>
      <div v-else-if="loadingHistory" class="empty-state">正在从 HBase 读取 Spark 写入的日志级别统计。</div>
      <div v-else-if="latestLogSnapshot" class="history-result">
        <dl class="key-value-list">
          <div><dt>来源</dt><dd>{{ latestLogSnapshot.fields.source ?? '—' }}</dd></div>
          <div><dt>快照时间</dt><dd>{{ formatInstant(latestLogSnapshot.capturedAt) }}</dd></div>
          <div><dt>计算耗时</dt><dd>{{ formatDuration(Number(latestLogSnapshot.fields.durationMs ?? 0)) }}</dd></div>
          <div><dt>RowKey</dt><dd>{{ latestLogSnapshot.rowKey }}</dd></div>
        </dl>
        <div class="level-grid">
          <article v-for="item in latestLevelCounts" :key="item.level" class="level-card">
            <span>{{ item.level }}</span>
            <strong>{{ item.count }}</strong>
          </article>
        </div>
      </div>
      <div v-else class="empty-state">暂无 HBase 快照；确认提交时勾选“写入 HBase”，并等待 Spark 作业成功结束。</div>
    </section>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { getHistory } from '@/features/metadata-history/api/metadataHistoryApi'
import type { MetadataHistoryEntry } from '@/features/metadata-history/types/metadataHistory'
import { getSparkJob, listSparkJobs, submitLogLevelJob } from '@/features/spark-jobs/api/sparkApi'
import type { SparkJobResponse } from '@/features/spark-jobs/types/spark'
import { getErrorMessage } from '@/shared/api/request'

const REFRESH_INTERVAL_MS = 5000
const HISTORY_LIMIT = 10
const LEVELS = ['INFO', 'WARN', 'ERROR', 'DEBUG', 'TRACE', 'OTHER']

const form = reactive({
  inputPath: '/course/logs/Zookeeper.log',
  outputPath: '/course/spark-output/loglevel',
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

const selectedJob = computed(() => jobs.value.find((item) => item.jobId === selectedJobId.value) ?? null)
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

let timer: number | null = null

async function submitJob() {
  if (!form.inputPath.trim() || !form.outputPath.trim()) {
    errorMessage.value = '输入路径与输出路径都不能为空'
    return
  }
  submitting.value = true
  errorMessage.value = ''
  hint.value = ''
  try {
    const job = await submitLogLevelJob({
      inputPath: form.inputPath.trim(),
      outputPath: form.outputPath.trim(),
      writeToHBase: form.writeToHBase,
    })
    selectedJobId.value = job.jobId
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

watch(selectedJob, () => {
  void refreshHistory()
}, { immediate: true })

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
.spark-toolbar { grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) auto auto auto; }
.inline-checkbox { flex-direction: row; align-items: center; gap: 8px; min-height: 42px; }
.inline-checkbox input { min-height: auto; width: 16px; height: 16px; }
.path-cell { max-width: 220px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.status-pill { display: inline-flex; border-radius: 999px; padding: 4px 9px; font-size: 12px; font-weight: 900; background: #e2e8f0; color: #0f172a; }
.status-pill[data-status="SUCCESS"] { background: #dcfce7; color: #166534; }
.status-pill[data-status="FAILED"] { background: #fee2e2; color: #991b1b; }
.status-pill[data-status="RUNNING"] { background: #dbeafe; color: #1d4ed8; }
.status-pill[data-status="PENDING"] { background: #fef3c7; color: #92400e; }
.log-block { margin-top: 12px; border: 1px solid #e2e8f0; border-radius: 10px; padding: 10px 14px; background: #0f172a; color: #f8fafc; }
.log-block summary { cursor: pointer; color: #93c5fd; font-weight: 900; }
.log-block pre { margin: 8px 0 0; max-height: 280px; overflow: auto; white-space: pre-wrap; font-size: 12px; line-height: 1.5; }
.history-result { display: grid; gap: 16px; }
.level-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(110px, 1fr)); gap: 12px; }
.level-card { border: 1px solid #e2e8f0; border-radius: 12px; padding: 14px; display: grid; gap: 8px; background: #f8fafc; }
.level-card span { color: #64748b; font-size: 12px; font-weight: 800; }
.level-card strong { font-size: 26px; color: #0f172a; }
</style>
