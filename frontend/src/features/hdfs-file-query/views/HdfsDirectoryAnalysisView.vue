<template>
  <section class="query-page directory-report-page">
    <div class="query-hero directory-report-hero">
      <div>
        <span class="eyebrow">Directory Analysis</span>
        <h1>HDFS 目录分析报告</h1>
        <p>
          选择一个 HDFS 目录，生成目录体检报告：统计文件数量、文件类型、大小分布和 DataNode
          存储分布。
        </p>
      </div>
    </div>

    <form class="panel directory-report-form" @submit.prevent="startTask">
      <div class="report-form-main">
        <label>
          分析目录
          <input v-model="form.path" placeholder="/course/logs" />
        </label>
        <button type="submit" class="primary-action" :disabled="loading">
          {{ loading ? '分析中...' : '开始分析' }}
        </button>
      </div>

      <details class="advanced-settings">
        <summary>高级设置</summary>
        <div class="advanced-grid">
          <label>
            最大扫描文件数
            <input v-model.number="form.maxFiles" type="number" min="1" max="10000" />
            <span>限制递归扫描文件数量，避免大目录长时间占用 NameNode RPC。</span>
          </label>
          <label class="check-label">
            <input v-model="form.includeFileTypeStats" type="checkbox" />
            文件类型分布
          </label>
          <label class="check-label">
            <input v-model="form.includeSizeBucketStats" type="checkbox" />
            文件大小分布
          </label>
          <label class="check-label">
            <input v-model="form.includeBlockStats" type="checkbox" />
            DataNode 存储分布
          </label>
        </div>
      </details>
    </form>

    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>
    <p v-if="task?.truncated" class="notice notice--warn">
      已达到扫描上限，仅统计前 {{ task.scanLimit }} 个文件；当前结果可能不是完整目录数据。
    </p>

    <section v-if="!task" class="panel directory-empty-report">
      <h2>等待生成目录体检报告</h2>
      <p>输入目录后点击“开始分析”，系统会递归统计该目录及子目录下的文件构成。</p>
      <ul>
        <li>文件类型分布：用于了解目录里主要是日志、CSV、视频还是其他文件。</li>
        <li>文件大小分布：用于发现小文件过多或大文件集中等情况。</li>
        <li>DataNode 存储分布：用于观察 HDFS Block 副本是否分布均衡。</li>
      </ul>
    </section>

    <template v-else>
      <div class="summary-grid directory-summary-grid">
        <article class="metric-card report-metric-card">
          <span>扫描文件数</span>
          <strong>{{ task.scannedFileCount }}</strong>
          <small>最多扫描 {{ task.scanLimit }} 个文件</small>
        </article>
        <article class="metric-card report-metric-card">
          <span>文件类型数</span>
          <strong>{{ fileTypeCount }}</strong>
          <small>{{ hasFileTypeStats ? '按扩展名统计' : '未启用类型统计' }}</small>
        </article>
        <article class="metric-card report-metric-card">
          <span>Block 总数</span>
          <strong>{{ task.totalBlockCount }}</strong>
          <small>{{ form.includeBlockStats ? '逻辑块数量' : '未启用 Block 统计' }}</small>
        </article>
        <article class="metric-card report-metric-card">
          <span>Block 副本数</span>
          <strong>{{ task.totalBlockInstanceCount }}</strong>
          <small>包含副本实例</small>
        </article>
      </div>

      <div class="directory-chart-grid">
        <section class="panel chart-panel report-chart-card">
          <div class="panel-heading report-panel-heading">
            <div>
              <h2>文件类型分布</h2>
              <p>按扩展名统计目录下不同类型文件的数量。</p>
            </div>
            <span>{{ fileTypeCount }} 类</span>
          </div>
          <EChartPanel
            v-if="hasFileTypeStats"
            :option="fileTypeChartOption"
            label="文件类型分布环形图"
          />
          <p v-else class="empty-chart">暂无文件类型统计数据</p>
        </section>

        <section class="panel chart-panel report-chart-card">
          <div class="panel-heading report-panel-heading">
            <div>
              <h2>文件大小分布</h2>
              <p>查看目录中小文件、中等文件和大文件的数量分布。</p>
            </div>
            <span>文件数量</span>
          </div>
          <EChartPanel
            v-if="hasSizeBucketStats"
            :option="sizeBucketChartOption"
            label="文件大小分布柱状图"
          />
          <p v-else class="empty-chart">暂无文件大小分布数据</p>
        </section>
      </div>

      <section class="panel chart-panel chart-panel--wide report-chart-card">
        <div class="panel-heading report-panel-heading">
          <div>
            <h2>DataNode 存储分布</h2>
            <p>统计该目录下文件的 HDFS Block 副本在各个 DataNode 上的分布。</p>
          </div>
          <span>{{ task.dataNodeBlockStats.length }} 个节点</span>
        </div>
        <EChartPanel
          v-if="hasDataNodeStats"
          :option="dataNodeBlockChartOption"
          label="DataNode 存储分布横向柱状图"
        />
        <p v-else class="empty-chart">暂无 DataNode 存储分布数据</p>
      </section>

      <section class="panel report-task-panel">
        <div class="panel-heading report-panel-heading">
          <div>
            <h2>分析任务信息</h2>
            <p>记录本次目录体检报告的执行范围和任务状态。</p>
          </div>
          <span>{{ task.status }}</span>
        </div>
        <dl class="key-value-list report-task-list">
          <div>
            <dt>分析路径</dt>
            <dd>{{ task.path }}</dd>
          </div>
          <div>
            <dt>扫描上限</dt>
            <dd>{{ task.scanLimit }} 个文件</dd>
          </div>
          <div>
            <dt>是否截断</dt>
            <dd>{{ task.truncated ? '是，结果不是完整目录数据' : '否，结果未触达扫描上限' }}</dd>
          </div>
          <div>
            <dt>开始时间</dt>
            <dd>{{ task.startedAt ? formatDateTime(task.startedAt) : '-' }}</dd>
          </div>
          <div>
            <dt>结束时间</dt>
            <dd>{{ task.finishedAt ? formatDateTime(task.finishedAt) : '-' }}</dd>
          </div>
          <div v-if="task.errorMessage">
            <dt>失败原因</dt>
            <dd>{{ task.errorMessage }}</dd>
          </div>
        </dl>
      </section>
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import type { EChartsOption } from 'echarts'
import {
  createDirectoryAnalysisTask,
  getDirectoryAnalysisTask,
} from '@/features/hdfs-file-query/api/fileQueryApi'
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

const hasFileTypeStats = computed(() =>
  (task.value?.fileTypeStats ?? []).some((item) => item.count > 0),
)
const hasSizeBucketStats = computed(() =>
  (task.value?.fileSizeBucketStats ?? []).some((item) => item.count > 0),
)
const hasDataNodeStats = computed(() =>
  (task.value?.dataNodeBlockStats ?? []).some((item) => item.blockInstanceCount > 0),
)
const fileTypeCount = computed(
  () => (task.value?.fileTypeStats ?? []).filter((item) => item.count > 0).length,
)

const chartColors = ['#1d4ed8', '#06b6d4', '#22c55e', '#f59e0b', '#ef4444', '#8b5cf6']

const fileTypeChartOption = computed<EChartsOption>(() => ({
  color: chartColors,
  tooltip: { trigger: 'item', formatter: '{b}: {c} 个 ({d}%)' },
  legend: {
    bottom: 0,
    textStyle: { color: '#475569', fontWeight: 700 },
  },
  series: [
    {
      name: '文件类型',
      type: 'pie',
      radius: ['52%', '74%'],
      center: ['50%', '42%'],
      avoidLabelOverlap: true,
      label: { formatter: '{b}\n{c} 个', color: '#0f172a', fontWeight: 800 },
      data: (task.value?.fileTypeStats ?? [])
        .filter((item) => item.count > 0)
        .map((item) => ({ name: item.name, value: item.count })),
    },
  ],
}))

const sizeBucketChartOption = computed<EChartsOption>(() => {
  const stats = (task.value?.fileSizeBucketStats ?? []).filter((item) => item.count > 0)
  return {
    color: ['#1d4ed8'],
    grid: { left: 44, right: 18, top: 28, bottom: 78 },
    tooltip: { trigger: 'axis', formatter: '{b}: {c} 个文件' },
    xAxis: {
      type: 'category',
      data: stats.map((item) => item.name),
      axisLabel: { color: '#475569', interval: 0, rotate: stats.length > 4 ? 24 : 0 },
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
        barMaxWidth: 42,
        data: stats.map((item) => item.count),
        itemStyle: { borderRadius: [8, 8, 0, 0] },
        label: { show: true, position: 'top', color: '#0f172a', fontWeight: 800 },
      },
    ],
  }
})

const dataNodeBlockChartOption = computed<EChartsOption>(() => {
  const stats = (task.value?.dataNodeBlockStats ?? []).filter((item) => item.blockInstanceCount > 0)
  return {
    color: ['#0ea5e9'],
    grid: { left: 88, right: 28, top: 24, bottom: 42 },
    tooltip: { trigger: 'axis', formatter: '{b}: {c} 个 Block 副本' },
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
        name: 'Block 副本数',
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
.directory-report-page {
  gap: 20px;
}

.directory-report-hero {
  grid-template-columns: minmax(0, 1fr);
}

.directory-report-form {
  display: grid;
  gap: 14px;
}

.report-form-main {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 14px;
  align-items: end;
}

.primary-action {
  min-height: 42px;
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
  grid-template-columns: minmax(180px, 1fr) repeat(3, auto);
  gap: 14px;
  align-items: end;
  margin-top: 14px;
}

.advanced-grid label span {
  color: #64748b;
  font-size: 12px;
  font-weight: 700;
  line-height: 1.5;
}

.check-label {
  align-items: center;
  flex-direction: row;
  min-height: 42px;
}

.check-label input {
  width: 16px;
  min-height: 16px;
}

.directory-empty-report {
  color: #475569;
}

.directory-empty-report h2 {
  margin: 0 0 8px;
  color: #0f172a;
}

.directory-empty-report p {
  margin: 0 0 12px;
  line-height: 1.7;
}

.directory-empty-report ul {
  display: grid;
  gap: 8px;
  margin: 0;
  padding-left: 20px;
}

.directory-summary-grid {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.report-metric-card small {
  display: block;
  margin-top: 8px;
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
}

.directory-chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.report-chart-card {
  min-height: 390px;
}

.chart-panel--wide.report-chart-card {
  min-height: 430px;
}

.report-panel-heading {
  align-items: flex-start;
}

.report-panel-heading p {
  margin: 6px 0 0;
  color: #64748b;
  font-size: 13px;
  font-weight: 700;
  line-height: 1.55;
}

.report-task-list {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.empty-chart {
  display: grid;
  min-height: 280px;
  place-items: center;
  margin: 0;
  color: #64748b;
  font-weight: 900;
}

@media (max-width: 980px) {
  .report-form-main,
  .advanced-grid,
  .directory-summary-grid,
  .directory-chart-grid,
  .report-task-list {
    grid-template-columns: 1fr;
  }
}
</style>
