<template>
  <section class="query-page">
    <div class="query-hero">
      <div>
        <span class="eyebrow">F 组 · Benchmark</span>
        <h1>单机 vs Spark 分布式对比</h1>
        <p>同一份 HDFS 日志路径同时跑单机分析与 Spark on YARN 分布式分析，自动比对耗时与加速比，作为论文的实验依据。</p>
      </div>
      <div class="principle-card">
        <strong>计算口径</strong>
        <span>单机：日志尾部采样 + 正则统计；分布式：Spark RDD reduceByKey；speedup = 单机耗时 / 分布式耗时。</span>
      </div>
    </div>

    <form class="toolbar-card benchmark-toolbar" @submit.prevent="runBenchmark">
      <label>HDFS 输入路径<input v-model="form.inputPath" placeholder="/course/logs/Zookeeper.log" /></label>
      <label>Spark 输出目录<input v-model="form.outputPath" placeholder="/course/spark-output/benchmark" /></label>
      <label>单机最大字节<input v-model.number="form.maxBytes" type="number" min="1024" /></label>
      <label class="inline-checkbox"><input v-model="form.runSpark" type="checkbox" /><span>同时跑 Spark</span></label>
      <button type="submit" :disabled="running">{{ running ? '比对中…' : '开始性能对比' }}</button>
    </form>

    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>
    <p v-if="hint" class="notice notice--warn">{{ hint }}</p>

    <div v-if="result" class="summary-grid">
      <article class="metric-card"><span>单机耗时</span><strong>{{ formatDuration(result.singleMachine.durationMs) }}</strong></article>
      <article class="metric-card"><span>分布式耗时</span><strong>{{ result.distributed ? formatDuration(result.distributed.durationMs) : '—' }}</strong></article>
      <article class="metric-card"><span>加速比</span><strong>{{ result.speedup ? `${result.speedup.toFixed(2)}×` : '—' }}</strong></article>
      <article class="metric-card"><span>分布式状态</span><strong>{{ result.distributed?.status ?? '—' }}</strong></article>
    </div>

    <section v-if="result" class="panel">
      <div class="panel-heading">
        <h2>耗时对比</h2>
        <span>单位：毫秒</span>
      </div>
      <EChartPanel :option="durationChartOption" label="单机 vs 分布式耗时对比" />
    </section>

    <div v-if="result" class="analysis-grid">
      <section class="panel">
        <div class="panel-heading">
          <h2>单机日志级别</h2>
          <span>{{ result.singleMachine.lineCount }} 行</span>
        </div>
        <p v-if="result.singleMachine.errorMessage" class="notice notice--error">{{ result.singleMachine.errorMessage }}</p>
        <div v-else class="bar-list">
          <div v-for="[level, count] in singleLevels" :key="level" class="bar-row">
            <span>{{ level }}</span>
            <div class="bar-track"><div class="bar-fill" :style="{ width: `${barWidth(count)}%` }"></div></div>
            <strong>{{ count }}</strong>
          </div>
        </div>
      </section>
      <aside class="panel">
        <div class="panel-heading">
          <h2>分布式作业</h2>
          <span>{{ result.distributed?.jobId ? shortJobId(result.distributed.jobId) : '—' }}</span>
        </div>
        <p v-if="!result.distributed" class="empty-state">本次未运行 Spark 作业。</p>
        <dl v-else class="key-value-list">
          <div><dt>YARN 应用</dt><dd>{{ result.distributed.yarnAppId ?? '—' }}</dd></div>
          <div><dt>状态</dt><dd>{{ result.distributed.status }}</dd></div>
          <div><dt>耗时</dt><dd>{{ formatDuration(result.distributed.durationMs) }}</dd></div>
          <div v-if="result.distributed.errorMessage"><dt>错误</dt><dd>{{ result.distributed.errorMessage }}</dd></div>
        </dl>
      </aside>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import EChartPanel from '@/shared/components/chart/EChartPanel.vue'
import { runLogLevelBenchmark } from '@/features/benchmark/api/benchmarkApi'
import type { BenchmarkResponse } from '@/features/benchmark/types/benchmark'
import { getErrorMessage } from '@/shared/api/request'

const form = reactive({
  inputPath: '/course/logs/Zookeeper.log',
  outputPath: '/course/spark-output/benchmark',
  maxBytes: 50 * 1024 * 1024,
  runSpark: true,
})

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
    xAxis: { type: 'category', data: ['单机', '分布式'] },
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

async function runBenchmark() {
  if (!form.inputPath.trim()) {
    errorMessage.value = '输入路径不能为空'
    return
  }
  if (form.runSpark && !form.outputPath.trim()) {
    errorMessage.value = '勾选 Spark 时必须填写输出目录'
    return
  }
  running.value = true
  errorMessage.value = ''
  hint.value = '正在执行单机分析与 Spark 作业，分布式作业可能耗时数分钟，请耐心等待…'
  try {
    result.value = await runLogLevelBenchmark({
      inputPath: form.inputPath.trim(),
      outputPath: form.outputPath.trim(),
      maxBytes: form.maxBytes,
      runSpark: form.runSpark,
    })
    hint.value = ''
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
    hint.value = ''
  } finally {
    running.value = false
  }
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
.benchmark-toolbar { grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) 180px auto auto; }
.inline-checkbox { flex-direction: row; align-items: center; gap: 8px; min-height: 42px; }
.inline-checkbox input { min-height: auto; width: 16px; height: 16px; }
</style>
