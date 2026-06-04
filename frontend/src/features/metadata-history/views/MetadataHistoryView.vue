<template>
  <section class="query-page">
    <div class="query-hero">
      <div>
        <span class="eyebrow">HBase History</span>
        <h1>分析历史趋势</h1>
        <p>
          从 HBase 中按路径回溯历史快照（文件元数据 / 目录分析 /
          日志级别），支持按时间倒序查看与趋势绘制。
        </p>
      </div>
      <div class="principle-card">
        <strong>RowKey 设计</strong>
        <span
          >pathHash(4B) + reverseTimestamp(19D)，相同路径按时间倒序排列，可快速取出最近 N
          次快照。</span
        >
      </div>
    </div>

    <form class="toolbar-card history-toolbar" @submit.prevent="loadHistory">
      <label
        >类别
        <select v-model="form.category">
          <option value="log">日志级别分析</option>
          <option value="directory">目录分析</option>
          <option value="file">文件元数据</option>
        </select>
      </label>
      <label>HDFS 路径<input v-model="form.path" placeholder="/course/logs/Zookeeper.log" /></label>
      <label>条数<input v-model.number="form.limit" type="number" min="1" max="200" /></label>
      <button type="submit" :disabled="loading">{{ loading ? '查询中…' : '查询历史' }}</button>
    </form>

    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>
    <p
      v-if="!errorMessage && entries.length === 0 && !loading && queried"
      class="notice notice--warn"
    >
      未在 HBase 中找到该路径的历史快照，请先执行至少一次分析。
    </p>

    <section v-if="entries.length" class="panel">
      <div class="panel-heading">
        <h2>趋势图</h2>
        <span>{{ chartTitle }}</span>
      </div>
      <EChartPanel :option="chartOption" :label="chartTitle" />
    </section>

    <section v-if="entries.length" class="panel">
      <div class="panel-heading">
        <h2>历史快照</h2>
        <span>{{ entries.length }} 条 · 时间倒序</span>
      </div>
      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>时间</th>
              <th>路径</th>
              <th v-for="col in keyColumns" :key="col">{{ col }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="entry in entries" :key="entry.rowKey">
              <td>{{ formatInstant(entry.capturedAt) }}</td>
              <td class="path-cell">{{ entry.path }}</td>
              <td v-for="col in keyColumns" :key="col">{{ formatField(entry.fields[col]) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </section>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import EChartPanel from '@/shared/components/chart/EChartPanel.vue'
import { getHistory } from '@/features/metadata-history/api/metadataHistoryApi'
import type {
  HistoryCategory,
  MetadataHistoryEntry,
} from '@/features/metadata-history/types/metadataHistory'
import { getErrorMessage } from '@/shared/api/request'

const form = ref({
  category: 'log' as HistoryCategory,
  path: '/course/logs/Zookeeper.log',
  limit: 30,
})

const entries = ref<MetadataHistoryEntry[]>([])
const loading = ref(false)
const errorMessage = ref('')
const queried = ref(false)

async function loadHistory() {
  if (!form.value.path.trim()) {
    errorMessage.value = '路径不能为空'
    return
  }
  loading.value = true
  errorMessage.value = ''
  queried.value = true
  try {
    const data = await getHistory(form.value.category, form.value.path.trim(), form.value.limit)
    entries.value = data
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
    entries.value = []
  } finally {
    loading.value = false
  }
}

const keyColumns = computed(() => {
  if (!entries.value.length) return []
  if (form.value.category === 'log') {
    return ['durationMs', 'fileSizeBytes', 'analyzedBytes', 'levelCounts']
  }
  if (form.value.category === 'directory') {
    return ['scannedFileCount', 'totalBlockCount', 'totalBlockInstanceCount', 'fileTypeStats']
  }
  return ['sizeBytes', 'replication', 'blockCount', 'blockInstanceCount']
})

const chartTitle = computed(() => {
  const labelMap: Record<HistoryCategory, string> = {
    log: '日志级别分析耗时趋势',
    directory: '目录文件数 / 块数趋势',
    file: '文件大小 / 副本块趋势',
  }
  return `${labelMap[form.value.category]}（${form.value.path}）`
})

const chartOption = computed<EChartsOption>(() => {
  const sorted = [...entries.value].sort((a, b) => a.capturedAt.localeCompare(b.capturedAt))
  const xAxisData = sorted.map((entry) => formatInstant(entry.capturedAt))

  if (form.value.category === 'log') {
    const levelKeys = collectLevelKeys(sorted)
    const series = levelKeys.map((level) => ({
      name: level,
      type: 'line' as const,
      smooth: true,
      data: sorted.map((entry) => parseLevelCount(entry, level)),
    }))
    series.unshift({
      name: '耗时(ms)',
      type: 'line' as const,
      smooth: true,
      data: sorted.map((entry) => Number(entry.fields.durationMs ?? 0)),
    })
    return {
      tooltip: { trigger: 'axis' },
      legend: { top: 0 },
      grid: { top: 38, left: 56, right: 24, bottom: 38 },
      xAxis: { type: 'category', data: xAxisData },
      yAxis: { type: 'value' },
      series,
    }
  }

  if (form.value.category === 'directory') {
    return {
      tooltip: { trigger: 'axis' },
      legend: { top: 0 },
      grid: { top: 38, left: 56, right: 24, bottom: 38 },
      xAxis: { type: 'category', data: xAxisData },
      yAxis: { type: 'value' },
      series: [
        {
          name: '文件数',
          type: 'line',
          smooth: true,
          data: sorted.map((entry) => Number(entry.fields.scannedFileCount ?? 0)),
        },
        {
          name: '逻辑块',
          type: 'line',
          smooth: true,
          data: sorted.map((entry) => Number(entry.fields.totalBlockCount ?? 0)),
        },
        {
          name: '物理副本块',
          type: 'line',
          smooth: true,
          data: sorted.map((entry) => Number(entry.fields.totalBlockInstanceCount ?? 0)),
        },
      ],
    }
  }

  return {
    tooltip: { trigger: 'axis' },
    legend: { top: 0 },
    grid: { top: 38, left: 56, right: 24, bottom: 38 },
    xAxis: { type: 'category', data: xAxisData },
    yAxis: [
      { type: 'value', name: 'Bytes' },
      { type: 'value', name: 'Block' },
    ],
    series: [
      {
        name: '大小(Bytes)',
        type: 'line',
        smooth: true,
        yAxisIndex: 0,
        data: sorted.map((entry) => Number(entry.fields.sizeBytes ?? 0)),
      },
      {
        name: '逻辑块',
        type: 'line',
        smooth: true,
        yAxisIndex: 1,
        data: sorted.map((entry) => Number(entry.fields.blockCount ?? 0)),
      },
      {
        name: '物理副本块',
        type: 'line',
        smooth: true,
        yAxisIndex: 1,
        data: sorted.map((entry) => Number(entry.fields.blockInstanceCount ?? 0)),
      },
    ],
  }
})

function collectLevelKeys(list: MetadataHistoryEntry[]) {
  const keys = new Set<string>()
  list.forEach((entry) => {
    const raw = entry.fields.levelCounts
    if (!raw) return
    try {
      const parsed = JSON.parse(raw) as Record<string, number>
      Object.keys(parsed).forEach((key) => keys.add(key))
    } catch {
      // ignore parse error
    }
  })
  return Array.from(keys)
}

function parseLevelCount(entry: MetadataHistoryEntry, level: string) {
  const raw = entry.fields.levelCounts
  if (!raw) return 0
  try {
    const parsed = JSON.parse(raw) as Record<string, number>
    return Number(parsed[level] ?? 0)
  } catch {
    return 0
  }
}

function formatInstant(value: string) {
  try {
    return new Date(value).toLocaleString()
  } catch {
    return value
  }
}

function formatField(value: string | undefined) {
  if (value === undefined || value === null) return '—'
  if (value.length > 80) return `${value.slice(0, 80)}…`
  return value
}
</script>

<style scoped src="@/features/hdfs-file-query/views/file-query.css"></style>
<style scoped>
.history-toolbar {
  grid-template-columns: 200px minmax(0, 1fr) 120px auto;
}
select {
  min-height: 42px;
  box-sizing: border-box;
  border: 1px solid #cbd5e1;
  border-radius: 9px;
  padding: 0 12px;
  color: #0f172a;
  background: #f8fafc;
  font: inherit;
  font-weight: 800;
}
.path-cell {
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
