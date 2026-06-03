<template>
  <section class="query-page">
    <div class="query-hero">
      <div>
        <span class="eyebrow">C 组 · Directory Analysis</span>
        <h1>目录统计分析任务</h1>
        <p>目录深度分析必须手动触发，并通过 maxFiles 限制扫描范围，避免阻塞文件浏览页和 NameNode RPC。</p>
      </div>
      <div class="principle-card"><strong>异步任务</strong><span>创建任务后轮询状态，结果保存在单实例 JVM 内存中，适合课程演示。</span></div>
    </div>

    <div class="toolbar-card analysis-toolbar">
      <label>分析目录<input v-model="form.path" placeholder="/course/logs" /></label>
      <label>最大扫描文件数<input v-model.number="form.maxFiles" type="number" min="1" max="10000" /></label>
      <label class="check-label"><input v-model="form.includeBlockStats" type="checkbox" />DataNode Block 统计</label>
      <label class="check-label"><input v-model="form.includeFileTypeStats" type="checkbox" />文件类型统计</label>
      <label class="check-label"><input v-model="form.includeSizeBucketStats" type="checkbox" />大小区间统计</label>
      <button :disabled="loading" @click="startTask">{{ loading ? '任务执行中...' : '生成分析报告' }}</button>
    </div>

    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>
    <p v-if="task?.truncated" class="notice notice--warn">结果已按扫描上限截断：{{ task.scannedFileCount }} / {{ task.scanLimit }} 个文件。</p>

    <div v-if="task" class="summary-grid">
      <article class="metric-card"><span>任务状态</span><strong>{{ task.status }}</strong></article>
      <article class="metric-card"><span>扫描文件</span><strong>{{ task.scannedFileCount }}</strong></article>
      <article class="metric-card"><span>Block 总数</span><strong>{{ task.totalBlockCount }}</strong></article>
      <article class="metric-card"><span>物理 Block 实例</span><strong>{{ task.totalBlockInstanceCount }}</strong></article>
    </div>

    <div v-if="task" class="analysis-grid analysis-grid--charts">
      <section class="panel chart-panel chart-panel--wide">
        <div class="panel-heading"><h2>文件类型统计</h2><span>按扩展名</span></div>
        <EChartPanel v-if="hasFileTypeStats" :option="fileTypeChartOption" label="文件类型统计饼图" />
        <p v-else class="empty-chart">暂无文件类型统计数据</p>
      </section>
      <section class="panel chart-panel">
        <div class="panel-heading"><h2>大小区间统计</h2><span>文件数量</span></div>
        <EChartPanel :option="sizeBucketChartOption" label="大小区间统计柱状图" />
      </section>
      <section class="panel chart-panel chart-panel--wide">
        <div class="panel-heading"><h2>DataNode Block 承载负载分布</h2><span>包含副本实例</span></div>
        <EChartPanel v-if="hasDataNodeStats" :option="dataNodeBlockChartOption" label="DataNode Block 承载负载柱状图" />
        <p v-else class="empty-chart">暂无 DataNode Block 统计数据</p>
      </section>
      <aside class="panel">
        <div class="panel-heading"><h2>任务信息</h2><span>{{ task.taskId }}</span></div>
        <dl class="key-value-list">
          <div><dt>路径</dt><dd>{{ task.path }}</dd></div>
          <div><dt>开始时间</dt><dd>{{ task.startedAt ? formatDateTime(task.startedAt) : '-' }}</dd></div>
          <div><dt>结束时间</dt><dd>{{ task.finishedAt ? formatDateTime(task.finishedAt) : '-' }}</dd></div>
          <div v-if="task.errorMessage"><dt>失败原因</dt><dd>{{ task.errorMessage }}</dd></div>
        </dl>
      </aside>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import type { EChartsOption } from 'echarts'
import { createDirectoryAnalysisTask, getDirectoryAnalysisTask } from '@/features/hdfs-file-query/api/fileQueryApi'
import type { DirectoryAnalysisTask } from '@/features/hdfs-file-query/types/fileQuery'
import EChartPanel from '@/shared/components/chart/EChartPanel.vue'
import { getErrorMessage } from '@/shared/api/request'
import { formatDateTime } from '@/shared/utils/storageFormat'

const route = useRoute()
const form = reactive({
  path: (route.query.path as string | undefined) ?? '/course/logs',
  maxFiles: 1000,
  includeBlockStats: true,
  includeFileTypeStats: true,
  includeSizeBucketStats: true,
})
const task = ref<DirectoryAnalysisTask | null>(null)
const loading = ref(false)
const errorMessage = ref('')
let timer: number | undefined

const hasFileTypeStats = computed(() => (task.value?.fileTypeStats ?? []).some((item) => item.count > 0))
const hasDataNodeStats = computed(() => (task.value?.dataNodeBlockStats ?? []).some((item) => item.blockInstanceCount > 0))

const fileTypeChartOption = computed<EChartsOption>(() => ({
  color: ['#1d4ed8', '#06b6d4', '#22c55e', '#f59e0b', '#ef4444', '#8b5cf6'],
  tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
  legend: { bottom: 0, textStyle: { color: '#475569', fontWeight: 700 } },
  series: [
    {
      name: '文件类型',
      type: 'pie',
      radius: ['46%', '72%'],
      center: ['50%', '44%'],
      label: { formatter: '{b}\n{c}', color: '#0f172a', fontWeight: 800 },
      data: (task.value?.fileTypeStats ?? []).map((item) => ({ name: item.name, value: item.count })),
    },
  ],
}))

const sizeBucketChartOption = computed<EChartsOption>(() => {
  const stats = task.value?.fileSizeBucketStats ?? []
  return {
    color: ['#1d4ed8'],
    grid: { left: 42, right: 18, top: 24, bottom: 76 },
    tooltip: { trigger: 'axis', formatter: '{b}: {c}' },
    xAxis: {
      type: 'category',
      data: stats.map((item) => item.name),
      axisLabel: { color: '#475569', interval: 0, rotate: 28 },
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { color: '#475569' },
      splitLine: { lineStyle: { color: '#e2e8f0' } },
    },
    series: [
      {
        name: '文件数量',
        type: 'bar',
        barMaxWidth: 38,
        data: stats.map((item) => item.count),
        itemStyle: { borderRadius: [8, 8, 0, 0] },
        label: { show: true, position: 'top', color: '#0f172a', fontWeight: 800 },
      },
    ],
  }
})

const dataNodeBlockChartOption = computed<EChartsOption>(() => {
  const stats = task.value?.dataNodeBlockStats ?? []
  return {
    color: ['#0ea5e9'],
    grid: { left: 70, right: 24, top: 24, bottom: 42 },
    tooltip: { trigger: 'axis', formatter: '{b}: {c}' },
    xAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { color: '#475569' },
      splitLine: { lineStyle: { color: '#e2e8f0' } },
    },
    yAxis: {
      type: 'category',
      data: stats.map((item) => item.node),
      axisLabel: { color: '#475569', fontWeight: 800 },
    },
    series: [
      {
        name: 'Block 实例',
        type: 'bar',
        data: stats.map((item) => item.blockInstanceCount),
        itemStyle: { borderRadius: [0, 8, 8, 0] },
        label: { show: true, position: 'right', color: '#0f172a', fontWeight: 800 },
      },
    ],
  }
})

async function startTask() {
  clearTimer()
  loading.value = true
  errorMessage.value = ''
  try {
    task.value = await createDirectoryAnalysisTask({ ...form, path: normalizePath(form.path) })
    timer = window.setInterval(pollTask, 1600)
  } catch (error) {
    loading.value = false
    errorMessage.value = getErrorMessage(error)
  }
}

async function pollTask() {
  if (!task.value) return
  try {
    task.value = await getDirectoryAnalysisTask(task.value.taskId)
    if (task.value.status === 'SUCCESS' || task.value.status === 'FAILED') {
      loading.value = false
      clearTimer()
    }
  } catch (error) {
    loading.value = false
    errorMessage.value = getErrorMessage(error)
    clearTimer()
  }
}

function normalizePath(value: string) {
  const trimmed = value.trim() || '/'
  return trimmed.startsWith('/') ? trimmed : `/${trimmed}`
}

function clearTimer() {
  if (timer !== undefined) {
    window.clearInterval(timer)
    timer = undefined
  }
}

onBeforeUnmount(clearTimer)
</script>

<style scoped src="./file-query.css"></style>
<style scoped>
.analysis-toolbar { grid-template-columns: minmax(220px, 1fr) 160px repeat(3, auto) auto; }
.check-label { align-items: center; flex-direction: row; min-height: 42px; }
.check-label input { width: 16px; min-height: 16px; }
.analysis-grid--charts { grid-template-columns: minmax(0, 1.25fr) minmax(320px, 0.75fr); }
.chart-panel { min-height: 360px; }
.chart-panel--wide { min-height: 380px; }
.empty-chart { display: grid; min-height: 280px; place-items: center; margin: 0; color: #64748b; font-weight: 900; }
</style>
