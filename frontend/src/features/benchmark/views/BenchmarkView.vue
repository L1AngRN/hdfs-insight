<template>
  <section class="query-page">
    <div class="query-hero benchmark-hero">
      <div>
        <span class="eyebrow">Benchmark</span>
        <h1>日志统计性能对比</h1>
        <p>
          选择一份 HDFS 日志文件，系统会分别用单机方式和 Spark
          分布式方式统计日志级别，并对比总耗时。
        </p>
      </div>
    </div>

    <HdfsPathPicker
      v-model="selectedLogPath"
      eyebrow="Step 1"
      title="选择日志文件"
      description="从 HDFS 目录中选择 .log 或 .txt 文件。"
      mode="file"
      start-path="/course/logs"
      placeholder="请选择日志文件"
      :accepted-extensions="['.log', '.txt']"
      @update:model-value="resetResult"
    />

    <section class="panel benchmark-run-panel">
      <div class="panel-heading benchmark-run-heading">
        <div>
          <span class="eyebrow">Step 2</span>
          <h2>开始对比</h2>
          <p>默认同时运行单机统计和 Spark 分布式统计，适合答辩演示。</p>
        </div>
        <button
          class="primary-action"
          :disabled="running || !selectedLogPath"
          @click="runBenchmark"
        >
          {{ running ? '比对中…' : '开始性能对比' }}
        </button>
      </div>

      <details class="advanced-settings">
        <summary>高级设置</summary>
        <div class="advanced-grid advanced-grid--single">
          <label>
            单机采样大小（MB）
            <input v-model.number="singleMachineMaxMb" type="number" min="1" max="50" />
            <span>限制单机最多读取日志尾部大小，避免超大文件阻塞页面。</span>
          </label>
        </div>
      </details>
    </section>

    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>

    <section v-if="running" class="panel benchmark-running-panel">
      <span class="loading-spinner loading-spinner--large" aria-hidden="true"></span>
      <div>
        <h2>正在执行性能对比</h2>
        <p>单机统计与 Spark 分布式统计正在运行，Spark 作业可能需要数分钟。</p>
      </div>
    </section>
    <p v-else-if="hint" class="notice notice--warn">{{ hint }}</p>

    <section v-if="selectedLogPath" class="panel">
      <div class="panel-heading">
        <h2>性能对比历史</h2>
        <span>{{ loadingHistory ? '读取中…' : `${history.length} 条记录${pollingHistory ? ' · 自动刷新中' : ''}` }}</span>
      </div>
      <p v-if="historyError" class="notice notice--error">{{ historyError }}</p>
      <div v-else-if="loadingHistory && !history.length" class="empty-state">正在从 HBase 读取历史对比记录。</div>
      <div v-else-if="!history.length" class="empty-state">
        当前日志暂无性能对比历史，运行一次对比后会保存到 HBase。
      </div>
      <div v-else class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>状态</th>
              <th>阶段</th>
              <th>单机耗时</th>
              <th>Spark 耗时</th>
              <th>加速比</th>
              <th>记录时间</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="entry in history"
              :key="entry.rowKey"
              :class="{ selected: selectedHistoryRowKey === entry.rowKey }"
              @click="selectHistory(entry)"
            >
              <td>{{ entry.fields.status ?? '—' }}</td>
              <td>{{ benchmarkStage(entry) }}</td>
              <td>{{ formatDuration(toNumber(entry.fields.singleDurationMs)) }}</td>
              <td>{{ formatDuration(toNumber(entry.fields.sparkDurationMs)) }}</td>
              <td>{{ formatSpeedup(entry.fields.speedup) }}</td>
              <td>{{ formatInstant(entry.capturedAt) }}</td>
              <td>
                <button class="mini-button" type="button" @click.stop="selectHistory(entry)">
                  {{ selectedHistoryRowKey === entry.rowKey ? '已选中' : '查看' }}
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <div v-if="result" class="summary-grid">
      <article class="metric-card">
        <span>单机耗时</span><strong>{{ formatDuration(result.singleMachine.durationMs) }}</strong>
      </article>
      <article class="metric-card">
        <span>Spark 耗时</span
        ><strong>{{
          result.distributed ? formatDuration(result.distributed.durationMs) : '—'
        }}</strong>
      </article>
      <article class="metric-card">
        <span>加速比</span
        ><strong>{{ result.speedup ? `${result.speedup.toFixed(2)}×` : '—' }}</strong>
      </article>
      <article class="metric-card">
        <span>Spark 状态</span><strong>{{ result.distributed?.status ?? '—' }}</strong>
      </article>
    </div>

    <section v-if="result" class="panel">
      <div class="panel-heading">
        <h2>单机 vs Spark 耗时</h2>
        <span>单位：毫秒</span>
      </div>
      <EChartPanel :option="durationChartOption" label="单机 vs Spark 耗时对比" />
    </section>

    <div v-if="result" class="analysis-grid">
      <section class="panel">
        <div class="panel-heading">
          <h2>日志级别统计</h2>
          <span>{{ result.singleMachine.lineCount }} 行</span>
        </div>
        <p v-if="result.singleMachine.errorMessage" class="notice notice--error">
          {{ result.singleMachine.errorMessage }}
        </p>
        <div v-else class="bar-list">
          <div v-for="[level, count] in singleLevels" :key="level" class="bar-row">
            <span>{{ level }}</span>
            <div class="bar-track">
              <div class="bar-fill" :style="{ width: `${barWidth(count)}%` }"></div>
            </div>
            <strong>{{ count }}</strong>
          </div>
        </div>
      </section>
      <aside class="panel">
        <div class="panel-heading">
          <h2>Spark 作业详情</h2>
          <span>{{ result.distributed?.jobId ? shortJobId(result.distributed.jobId) : '—' }}</span>
        </div>
        <p v-if="!result.distributed" class="empty-state">本次未运行 Spark 作业。</p>
        <dl v-else class="key-value-list">
          <div>
            <dt>YARN 应用</dt>
            <dd>{{ result.distributed.yarnAppId ?? '—' }}</dd>
          </div>
          <div>
            <dt>输出目录</dt>
            <dd>{{ result.distributed.outputPath ?? '—' }}</dd>
          </div>
          <div>
            <dt>状态</dt>
            <dd>{{ result.distributed.status }}</dd>
          </div>
          <div>
            <dt>耗时</dt>
            <dd>{{ formatDuration(result.distributed.durationMs) }}</dd>
          </div>
          <div v-if="result.distributed.errorMessage">
            <dt>错误</dt>
            <dd>{{ result.distributed.errorMessage }}</dd>
          </div>
        </dl>
      </aside>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import type { EChartsOption } from 'echarts'
import EChartPanel from '@/shared/components/chart/EChartPanel.vue'
import HdfsPathPicker from '@/shared/components/hdfs/HdfsPathPicker.vue'
import { getBenchmark, getBenchmarkHistory, runLogLevelBenchmark } from '@/features/benchmark/api/benchmarkApi'
import type { BenchmarkResponse } from '@/features/benchmark/types/benchmark'
import type { MetadataHistoryEntry } from '@/features/metadata-history/types/metadataHistory'
import { getErrorMessage } from '@/shared/api/request'

const route = useRoute()
const initialPath = (route.query.path as string | undefined) ?? ''

const selectedLogPath = ref(isLogFile(initialPath) ? initialPath : '')
const singleMachineMaxMb = ref(50)
const result = ref<BenchmarkResponse | null>(null)
const selectedHistoryRowKey = ref<string | null>(null)
const history = ref<MetadataHistoryEntry[]>([])
const loadingHistory = ref(false)
const historyError = ref('')
const running = ref(false)
const pollingHistory = ref(false)
const errorMessage = ref('')
const hint = ref('')

let historyTimer: number | null = null
let benchmarkTimer: number | null = null

const singleLevels = computed<Array<[string, number]>>(() => {
  if (!result.value) return []
  return Object.entries(result.value.singleMachine.levelCounts).sort((a, b) => b[1] - a[1])
})

const maxLevelCount = computed(() => {
  const counts = singleLevels.value.map(([, count]) => count)
  return Math.max(1, ...counts)
})

const durationChartOption = computed<EChartsOption>(() => {
  const single = result.value?.singleMachine.durationMs ?? 0
  const distributed = result.value?.distributed?.durationMs ?? 0
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { top: 20, left: 70, right: 24, bottom: 38 },
    xAxis: { type: 'category', data: ['单机', 'Spark'] },
    yAxis: { type: 'value', name: 'ms' },
    series: [
      {
        type: 'bar',
        data: [
          { value: single, itemStyle: { color: '#1d4ed8' } },
          { value: distributed, itemStyle: { color: '#06b6d4' } },
        ],
        label: { show: true, position: 'top' },
        barWidth: 56,
      },
    ],
  }
})

function resetResult() {
  stopBenchmarkPolling()
  running.value = false
  result.value = null
  selectedHistoryRowKey.value = null
  errorMessage.value = ''
}

async function runBenchmark() {
  if (!selectedLogPath.value) {
    errorMessage.value = '请先选择一个日志文件'
    return
  }
  stopBenchmarkPolling()
  running.value = true
  selectedHistoryRowKey.value = null
  errorMessage.value = ''
  hint.value = '正在执行单机统计和 Spark 分布式统计，Spark 作业可能需要数分钟…'
  try {
    result.value = await runLogLevelBenchmark({
      inputPath: selectedLogPath.value,
      maxBytes: normalizeMaxBytes(singleMachineMaxMb.value),
      runSpark: true,
    })
    void loadHistory()
    if (result.value.benchmarkId && isBenchmarkRunning(result.value)) {
      startBenchmarkPolling(result.value.benchmarkId)
      hint.value = `性能对比任务已提交：${shortJobId(result.value.benchmarkId)}，页面会自动刷新结果。`
    } else {
      running.value = false
      hint.value = ''
    }
  } catch (error) {
    running.value = false
    errorMessage.value = getErrorMessage(error)
    hint.value = ''
  }
}

function isLogFile(path: string) {
  return /\.(log|txt)$/i.test(path)
}

async function loadHistory() {
  if (!selectedLogPath.value) {
    history.value = []
    historyError.value = ''
    stopHistoryPolling()
    return
  }
  loadingHistory.value = true
  historyError.value = ''
  try {
    history.value = await getBenchmarkHistory(selectedLogPath.value, 20)
    syncSelectedHistoryAfterLoad()
    syncHistoryPolling()
  } catch (error) {
    history.value = []
    const message = getErrorMessage(error)
    historyError.value = message.includes('timeout')
      ? 'HBase 历史记录查询超时，已跳过历史加载；本次性能对比结果会继续在上方实时刷新。'
      : message
    stopHistoryPolling()
  } finally {
    loadingHistory.value = false
  }
}

function selectHistory(entry: MetadataHistoryEntry) {
  selectedHistoryRowKey.value = entry.rowKey
  result.value = historyEntryToBenchmark(entry)
  hint.value = ''
  errorMessage.value = ''
}

function syncSelectedHistoryAfterLoad() {
  if (!history.value.length) {
    selectedHistoryRowKey.value = null
    return
  }
  if (selectedHistoryRowKey.value) {
    const selected = history.value.find((entry) => entry.rowKey === selectedHistoryRowKey.value)
    if (selected) {
      result.value = historyEntryToBenchmark(selected)
      return
    }
  }
  const currentBenchmarkId = result.value?.benchmarkId
  const currentEntry = currentBenchmarkId
    ? history.value.find((entry) => entry.fields.benchmarkId === currentBenchmarkId)
    : null
  if (currentEntry) {
    selectHistory(currentEntry)
    return
  }
  const [latestEntry] = history.value
  if (!result.value && latestEntry) {
    selectHistory(latestEntry)
  }
}

function historyEntryToBenchmark(entry: MetadataHistoryEntry): BenchmarkResponse {
  const fields = entry.fields
  const sparkDurationMs = toNumber(fields.sparkDurationMs)
  const hasDistributed = Boolean(
    fields.sparkJobId || fields.sparkYarnAppId || fields.outputPath || fields.sparkStatus || sparkDurationMs,
  )

  return {
    benchmarkId: fields.benchmarkId || entry.rowKey,
    status: fields.status || fields.sparkStatus || null,
    inputPath: fields.inputPath || entry.path,
    fileSizeBytes: toNumber(fields.fileSizeBytes),
    analyzedBytes: toNumber(fields.analyzedBytes),
    singleMachine: {
      durationMs: toNumber(fields.singleDurationMs),
      lineCount: toNumber(fields.singleLineCount),
      levelCounts: parseLevelCounts(fields.singleLevelCounts),
      errorMessage: fields.singleErrorMessage || null,
    },
    distributed: hasDistributed
      ? {
          jobId: fields.sparkJobId || null,
          yarnAppId: fields.sparkYarnAppId || null,
          outputPath: fields.outputPath || null,
          durationMs: sparkDurationMs,
          status: fields.sparkStatus || fields.status || '—',
          errorMessage: fields.sparkErrorMessage || null,
        }
      : null,
    speedup: toNullableNumber(fields.speedup),
    capturedAt: fields.capturedAt || entry.capturedAt,
  }
}

function parseLevelCounts(value: string | undefined) {
  if (!value) return {}
  try {
    const parsed = JSON.parse(value) as Record<string, unknown>
    return Object.fromEntries(
      Object.entries(parsed)
        .map(([level, count]) => [level, Number(count)])
        .filter(([, count]) => Number.isFinite(count)),
    ) as Record<string, number>
  } catch {
    return {}
  }
}

function hasRunningHistory() {
  return history.value.some((entry) => entry.fields.status === 'RUNNING')
}

function syncHistoryPolling() {
  if (hasRunningHistory()) {
    startHistoryPolling()
  } else {
    stopHistoryPolling()
  }
}

function isBenchmarkRunning(value: BenchmarkResponse) {
  const status = value.status ?? value.distributed?.status
  return status === 'RUNNING' || status === 'PENDING'
}

function startBenchmarkPolling(benchmarkId: string) {
  stopBenchmarkPolling()
  benchmarkTimer = window.setInterval(() => {
    void refreshBenchmark(benchmarkId)
  }, 5000)
  void refreshBenchmark(benchmarkId)
}

async function refreshBenchmark(benchmarkId: string) {
  try {
    const latest = await getBenchmark(benchmarkId)
    result.value = latest
    if (!isBenchmarkRunning(latest)) {
      running.value = false
      hint.value = latest.status === 'SUCCESS' ? '' : `性能对比结束：${latest.status ?? latest.distributed?.status ?? 'UNKNOWN'}`
      stopBenchmarkPolling()
      void loadHistory()
    }
  } catch (error) {
    running.value = false
    errorMessage.value = getErrorMessage(error)
    stopBenchmarkPolling()
  }
}

function stopBenchmarkPolling() {
  if (benchmarkTimer === null) return
  window.clearInterval(benchmarkTimer)
  benchmarkTimer = null
}

function startHistoryPolling() {
  if (historyTimer !== null) return
  pollingHistory.value = true
  historyTimer = window.setInterval(() => {
    void loadHistory()
  }, 5000)
}

function stopHistoryPolling() {
  pollingHistory.value = false
  if (historyTimer === null) return
  window.clearInterval(historyTimer)
  historyTimer = null
}

function normalizeMaxBytes(value: number) {
  const safeMb = Number.isFinite(value) && value > 0 ? Math.min(value, 50) : 50
  return Math.round(safeMb * 1024 * 1024)
}

function barWidth(count: number) {
  return (count / maxLevelCount.value) * 100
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

function toNumber(value: string | undefined) {
  if (!value) return 0
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : 0
}

function toNullableNumber(value: string | undefined) {
  if (!value) return null
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : null
}

function formatSpeedup(value: string | undefined) {
  const parsed = toNumber(value)
  return parsed > 0 ? `${parsed.toFixed(2)}×` : '—'
}

function benchmarkStage(entry: MetadataHistoryEntry) {
  const status = entry.fields.status
  if (status === 'SUCCESS') return '已完成'
  if (status === 'FAILED') return '失败'
  if (status === 'TIMEOUT') return '超时'
  if (status === 'DISABLED') return 'Spark 未启用'
  if (status === 'RUNNING') {
    if (toNumber(entry.fields.sparkDurationMs) > 0) return 'Spark 收尾中'
    if (toNumber(entry.fields.singleDurationMs) > 0 || toNumber(entry.fields.singleLineCount) > 0) {
      return 'Spark 运行中'
    }
    return '已提交'
  }
  return '—'
}

function formatInstant(value: string) {
  try {
    return new Date(value).toLocaleString()
  } catch {
    return value
  }
}

function shortJobId(value: string) {
  return value.length > 12 ? `${value.slice(0, 8)}…${value.slice(-4)}` : value
}

watch(selectedLogPath, () => {
  void loadHistory()
})

onMounted(() => {
  void loadHistory()
})

onBeforeUnmount(() => {
  stopBenchmarkPolling()
  stopHistoryPolling()
})
</script>

<style scoped src="@/features/hdfs-file-query/views/file-query.css"></style>
<style scoped>
.benchmark-hero p {
  max-width: 760px;
}

.benchmark-run-panel {
  display: grid;
  gap: 16px;
}

.benchmark-run-heading {
  margin-bottom: 0;
}

.benchmark-run-heading > div {
  display: grid;
  gap: 8px;
}

.benchmark-run-heading p,
.advanced-grid label span {
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
}

.benchmark-run-heading p {
  margin: 0;
  font-size: 14px;
  line-height: 1.6;
}

.primary-action {
  min-width: 154px;
}

.table-wrap tbody tr {
  cursor: pointer;
}

.table-wrap tbody tr:hover td {
  background: #f8fafc;
}

.table-wrap tbody tr.selected td {
  background: #eff6ff;
}

.advanced-settings {
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 12px 14px;
  background: #f8fafc;
}

.advanced-settings summary {
  cursor: pointer;
  color: #1d4ed8;
  font-weight: 900;
}

.advanced-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(180px, 260px);
  gap: 14px;
  margin-top: 14px;
}

.advanced-grid label span {
  line-height: 1.5;
}

@media (max-width: 980px) {
  .benchmark-run-heading,
  .advanced-grid {
    grid-template-columns: 1fr;
  }
}
</style>
