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
        <div class="advanced-grid">
          <label>
            Spark 输出目录
            <input v-model="form.outputPath" placeholder="/course/spark-output/benchmark" />
            <span>Spark 统计结果写入 HDFS 的位置，演示时保持默认即可。</span>
          </label>
          <label>
            单机采样大小（MB）
            <input v-model.number="singleMachineMaxMb" type="number" min="1" max="50" />
            <span>限制单机最多读取日志尾部大小，避免超大文件阻塞页面。</span>
          </label>
        </div>
      </details>
    </section>

    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>
    <p v-if="hint" class="notice notice--warn">{{ hint }}</p>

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
import { computed, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import type { EChartsOption } from 'echarts'
import EChartPanel from '@/shared/components/chart/EChartPanel.vue'
import HdfsPathPicker from '@/shared/components/hdfs/HdfsPathPicker.vue'
import { runLogLevelBenchmark } from '@/features/benchmark/api/benchmarkApi'
import type { BenchmarkResponse } from '@/features/benchmark/types/benchmark'
import { getErrorMessage } from '@/shared/api/request'

const route = useRoute()
const initialPath = (route.query.path as string | undefined) ?? ''

const form = reactive({
  outputPath: '/course/spark-output/benchmark',
})

const selectedLogPath = ref(isLogFile(initialPath) ? initialPath : '')
const singleMachineMaxMb = ref(50)
const result = ref<BenchmarkResponse | null>(null)
const running = ref(false)
const errorMessage = ref('')
const hint = ref('')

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
  result.value = null
  errorMessage.value = ''
}

async function runBenchmark() {
  if (!selectedLogPath.value) {
    errorMessage.value = '请先选择一个日志文件'
    return
  }
  if (!form.outputPath.trim()) {
    errorMessage.value = 'Spark 输出目录不能为空'
    return
  }
  running.value = true
  errorMessage.value = ''
  hint.value = '正在执行单机统计和 Spark 分布式统计，Spark 作业可能需要数分钟…'
  try {
    result.value = await runLogLevelBenchmark({
      inputPath: selectedLogPath.value,
      outputPath: normalizePath(form.outputPath),
      maxBytes: normalizeMaxBytes(singleMachineMaxMb.value),
      runSpark: true,
    })
    hint.value = ''
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
    hint.value = ''
  } finally {
    running.value = false
  }
}

function isLogFile(path: string) {
  return /\.(log|txt)$/i.test(path)
}

function normalizePath(value: string) {
  const trimmed = value.trim() || '/'
  const normalized = trimmed.startsWith('/') ? trimmed : `/${trimmed}`
  return normalized.length > 1 ? normalized.replace(/\/+$/, '') : normalized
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

function shortJobId(value: string) {
  return value.length > 12 ? `${value.slice(0, 8)}…${value.slice(-4)}` : value
}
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
