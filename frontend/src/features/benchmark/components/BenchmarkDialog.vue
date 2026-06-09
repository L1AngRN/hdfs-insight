<template>
  <Teleport to="body">
    <div v-if="open" class="benchmark-dialog-backdrop" role="presentation">
      <section
        class="benchmark-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="benchmark-dialog-title"
      >
        <header class="benchmark-dialog__header">
          <div>
            <span class="eyebrow">Benchmark</span>
            <h2 id="benchmark-dialog-title">日志统计性能对比</h2>
            <p>{{ inputPath }}</p>
          </div>
          <button class="ghost-button" :disabled="running" @click="emit('close')">关闭</button>
        </header>

        <div class="benchmark-dialog__body">
          <p class="benchmark-dialog__intro">
            系统将分别使用单机方式和 Spark 分布式方式统计日志级别，并对比总耗时。
          </p>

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

          <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>

          <section v-if="running" class="panel benchmark-running-panel">
            <span class="loading-spinner loading-spinner--large" aria-hidden="true"></span>
            <div>
              <h2>正在执行性能对比</h2>
              <p>单机统计与 Spark 分布式统计正在运行，Spark 作业可能需要数分钟。</p>
            </div>
          </section>
          <p v-else-if="hint" class="notice notice--warn">{{ hint }}</p>

          <div v-if="result" class="summary-grid benchmark-dialog__summary">
            <article class="metric-card">
              <span>单机耗时</span
              ><strong>{{ formatDuration(result.singleMachine.durationMs) }}</strong>
            </article>
            <article class="metric-card">
              <span>Spark 耗时</span>
              <strong>{{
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

          <div v-if="result" class="benchmark-dialog__result-grid">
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
                <h2>Spark 作业</h2>
                <span>{{
                  result.distributed?.jobId ? shortJobId(result.distributed.jobId) : '—'
                }}</span>
              </div>
              <dl v-if="result.distributed" class="key-value-list">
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
              <p v-else class="empty-state">本次未运行 Spark 作业。</p>
            </aside>
          </div>
        </div>

        <footer class="benchmark-dialog__footer">
          <button class="ghost-button" :disabled="running" @click="emit('close')">取消</button>
          <button :disabled="running || !inputPath" @click="runBenchmark">
            {{ running ? '比对中…' : result ? '重新对比' : '开始对比' }}
          </button>
        </footer>
      </section>
    </div>
  </Teleport>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { getBenchmark, runLogLevelBenchmark } from '@/features/benchmark/api/benchmarkApi'
import type { BenchmarkResponse } from '@/features/benchmark/types/benchmark'
import { getErrorMessage } from '@/shared/api/request'

const props = defineProps<{
  open: boolean
  inputPath: string
}>()

const emit = defineEmits<{
  close: []
}>()

const singleMachineMaxMb = ref(50)
const result = ref<BenchmarkResponse | null>(null)
const running = ref(false)
const errorMessage = ref('')
const hint = ref('')

let benchmarkTimer: number | null = null

const singleLevels = computed<Array<[string, number]>>(() => {
  if (!result.value) return []
  return Object.entries(result.value.singleMachine.levelCounts).sort((a, b) => b[1] - a[1])
})

const maxLevelCount = computed(() => {
  const counts = singleLevels.value.map(([, count]) => count)
  return Math.max(1, ...counts)
})

watch(
  () => props.inputPath,
  () => {
    stopBenchmarkPolling()
    running.value = false
    result.value = null
    errorMessage.value = ''
    hint.value = ''
  },
)

async function runBenchmark() {
  if (!props.inputPath) {
    errorMessage.value = '请选择一个日志文件'
    return
  }
  stopBenchmarkPolling()
  running.value = true
  errorMessage.value = ''
  hint.value = '正在执行单机统计和 Spark 分布式统计，Spark 作业可能需要数分钟…'
  try {
    result.value = await runLogLevelBenchmark({
      inputPath: props.inputPath,
      maxBytes: normalizeMaxBytes(singleMachineMaxMb.value),
      runSpark: true,
    })
    if (result.value.benchmarkId && isBenchmarkRunning(result.value)) {
      startBenchmarkPolling(result.value.benchmarkId)
      hint.value = `性能对比任务已提交：${shortJobId(result.value.benchmarkId)}，正在自动刷新结果。`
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

onBeforeUnmount(() => {
  stopBenchmarkPolling()
})
</script>

<style scoped src="@/features/hdfs-file-query/views/file-query.css"></style>
<style scoped>
.benchmark-dialog-backdrop {
  position: fixed;
  z-index: 50;
  inset: 0;
  display: grid;
  place-items: center;
  padding: 24px;
  background: rgb(15 23 42 / 46%);
}

.benchmark-dialog {
  display: grid;
  grid-template-rows: auto minmax(0, 1fr) auto;
  width: min(1080px, 100%);
  max-height: min(860px, calc(100vh - 48px));
  overflow: hidden;
  border-radius: 18px;
  background: #ffffff;
  box-shadow: 0 24px 80px rgb(15 23 42 / 30%);
}

.benchmark-dialog__header,
.benchmark-dialog__footer {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  border-bottom: 1px solid #e2e8f0;
  padding: 20px 22px;
  background: #f8fafc;
}

.benchmark-dialog__footer {
  align-items: center;
  justify-content: flex-end;
  border-top: 1px solid #e2e8f0;
  border-bottom: 0;
}

.benchmark-dialog__header h2 {
  margin: 8px 0 6px;
  color: #0f172a;
  font-size: 24px;
}

.benchmark-dialog__header p,
.benchmark-dialog__intro,
.advanced-grid label span {
  margin: 0;
  color: #64748b;
  line-height: 1.6;
  overflow-wrap: anywhere;
  font-weight: 800;
}

.benchmark-dialog__body {
  display: grid;
  gap: 16px;
  overflow: auto;
  padding: 18px 22px 22px;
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
  font-size: 12px;
}

.benchmark-dialog__summary {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.benchmark-dialog__result-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(280px, 0.38fr);
  gap: 16px;
}

@media (max-width: 980px) {
  .benchmark-dialog-backdrop {
    padding: 12px;
  }

  .benchmark-dialog__header,
  .benchmark-dialog__footer,
  .advanced-grid,
  .benchmark-dialog__summary,
  .benchmark-dialog__result-grid {
    display: grid;
    grid-template-columns: 1fr;
  }
}
</style>
