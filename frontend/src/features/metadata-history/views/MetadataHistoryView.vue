<template>
  <section class="query-page metadata-history-page">
    <div class="query-hero">
      <div>
        <span class="eyebrow">HBase History</span>
        <h1>分析历史趋势</h1>
        <p>
          从 HBase 中按路径回溯历史快照（文件元数据 / 日志级别），支持按时间倒序查看、趋势绘制和最近两次快照对比。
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

    <form class="panel history-query-panel" @submit.prevent="submitHistoryQuery">
      <div class="panel-heading">
        <div>
          <h2>从 HDFS 选择路径</h2>
          <p>{{ categoryConfig.description }}</p>
        </div>
        <span>{{ categoryConfig.label }}</span>
      </div>

      <div class="history-query-grid">
        <label
          >分析类别
          <select v-model="form.category" @change="handleCategoryChange">
            <option v-for="category in HISTORY_CATEGORIES" :key="category" :value="category">
              {{ HISTORY_CATEGORY_CONFIG[category].label }}
            </option>
          </select>
        </label>
        <label>查询条数<input v-model.number="form.limit" type="number" min="1" max="200" /></label>
        <button class="mini-button history-query-button" type="submit" :disabled="loading || !form.path">
          {{ loading ? '查询中…' : '查询历史' }}
        </button>
      </div>


      <HdfsPathPicker
        :key="form.category"
        :model-value="form.path"
        :mode="categoryConfig.pickerMode"
        :title="`${categoryConfig.label}路径选择`"
        :description="categoryConfig.description"
        eyebrow="HDFS Picker"
        :start-path="categoryConfig.startPath"
        :accepted-extensions="categoryConfig.acceptedExtensions ?? []"
        placeholder="尚未选择路径"
        @update:model-value="handlePathSelected"
      />
    </form>

    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>
    <p
      v-if="!errorMessage && entries.length === 0 && !loading && queried"
      class="notice notice--warn"
    >
      未在 HBase 中找到该路径的历史快照，请先执行至少一次分析。
    </p>

    <div v-if="comparisonResults.length" class="summary-grid history-comparison-grid">
      <article
        v-for="item in comparisonResults"
        :key="item.key"
        class="metric-card history-comparison-card"
        :data-direction="item.direction"
      >
        <span>{{ item.label }}</span>
        <strong>{{ item.latest }}</strong>
        <small>{{ item.delta }}</small>
        <em v-if="item.previousCapturedAt">上一快照：{{ formatHistoryDateTime(item.previousCapturedAt) }}</em>
      </article>
    </div>

    <section v-if="entries.length" class="panel">
      <div class="panel-heading">
        <div>
          <h2>趋势图</h2>
          <p>按采集时间从旧到新绘制，表格仍保留最新快照在前。</p>
        </div>
        <span>{{ chartTitle }}</span>
      </div>
      <EChartPanel :option="chartOption" :label="chartTitle" />
    </section>

    <section v-if="entries.length" class="panel">
      <div class="panel-heading">
        <div>
          <h2>历史快照</h2>
          <p>展示该路径已持久化到 HBase 的关键字段。</p>
        </div>
        <span>{{ entries.length }} 条 · 时间倒序</span>
      </div>
      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>时间</th>
              <th>路径</th>
              <th v-for="col in categoryConfig.columns" :key="col.key">{{ col.label }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="entry in entries" :key="entry.rowKey">
              <td>{{ formatHistoryDateTime(entry.capturedAt) }}</td>
              <td class="path-cell" :title="entry.path">{{ entry.path }}</td>
              <td v-for="col in categoryConfig.columns" :key="col.key">
                {{ formatHistoryValue(entry.fields[col.key], col.kind) }}
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </section>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { EChartsOption } from 'echarts'
import EChartPanel from '@/shared/components/chart/EChartPanel.vue'
import HdfsPathPicker from '@/shared/components/hdfs/HdfsPathPicker.vue'
import { getHistory } from '@/features/metadata-history/api/metadataHistoryApi'
import type { HistoryCategory, MetadataHistoryEntry } from '@/features/metadata-history/types/metadataHistory'
import {
  HISTORY_CATEGORIES,
  HISTORY_CATEGORY_CONFIG,
} from '@/features/metadata-history/utils/metadataHistoryConfig'
import {
  DEFAULT_HISTORY_LIMIT,
  buildComparisonResults,
  formatHistoryDateTime,
  formatHistoryValue,
  normalizeLimit,
  normalizePath,
  parseHistoryCategory,
  parseJsonMap,
} from '@/features/metadata-history/utils/metadataHistoryFormat'
import { buildMetadataHistoryRoute } from '@/features/metadata-history/utils/metadataHistoryRoute'
import { getErrorMessage } from '@/shared/api/request'

const route = useRoute()
const router = useRouter()
const form = reactive({
  category: 'log' as HistoryCategory,
  path: '',
  limit: DEFAULT_HISTORY_LIMIT,
})

const entries = ref<MetadataHistoryEntry[]>([])
const loading = ref(false)
const errorMessage = ref('')
const queried = ref(false)
const activeRequestKey = ref('')

const categoryConfig = computed(() => HISTORY_CATEGORY_CONFIG[form.category])
const routeStateKey = computed(() => {
  const category = parseHistoryCategory(route.query.category)
  const path = resolveQueryPath(route.query.path)
  const limit = normalizeLimit(route.query.limit)
  return buildQueryKey(category, path, limit)
})
const comparisonResults = computed(() => {
  if (!entries.value.length) return []
  return buildComparisonResults(
    entries.value[0],
    entries.value[1],
    categoryConfig.value.comparisonMetrics,
  )
})
const chartTitle = computed(() => `${categoryConfig.value.chartTitle}（${form.path}）`)
const chartEntries = computed(() =>
  [...entries.value].sort((a, b) => a.capturedAt.localeCompare(b.capturedAt)),
)

const chartOption = computed<EChartsOption>(() => {
  const sorted = chartEntries.value
  const xAxisData = sorted.map((entry) => formatHistoryDateTime(entry.capturedAt))

  if (form.category === 'log') {
    const levelKeys = collectLevelKeys(sorted)
    const series = [
      {
        name: '耗时(ms)',
        type: 'line' as const,
        smooth: true,
        yAxisIndex: 0,
        data: sorted.map((entry) => Number(entry.fields.durationMs ?? 0)),
      },
      {
        name: '文件大小(Bytes)',
        type: 'line' as const,
        smooth: true,
        yAxisIndex: 1,
        data: sorted.map((entry) => Number(entry.fields.fileSizeBytes ?? 0)),
      },
      {
        name: '采样大小(Bytes)',
        type: 'line' as const,
        smooth: true,
        yAxisIndex: 1,
        data: sorted.map((entry) => Number(entry.fields.analyzedBytes ?? 0)),
      },
      ...levelKeys.map((level) => ({
        name: level,
        type: 'line' as const,
        smooth: true,
        yAxisIndex: 0,
        data: sorted.map((entry) => parseLevelCount(entry, level)),
      })),
    ]
    return {
      tooltip: { trigger: 'axis' },
      legend: { top: 0 },
      grid: { top: 48, left: 56, right: 58, bottom: 38 },
      xAxis: { type: 'category', data: xAxisData },
      yAxis: [
        { type: 'value', name: 'Count / ms' },
        { type: 'value', name: 'Bytes' },
      ],
      series,
    }
  }

  return {
    tooltip: { trigger: 'axis' },
    legend: { top: 0 },
    grid: { top: 38, left: 56, right: 58, bottom: 38 },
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
        name: '逻辑 Block',
        type: 'line',
        smooth: true,
        yAxisIndex: 1,
        data: sorted.map((entry) => Number(entry.fields.blockCount ?? 0)),
      },
      {
        name: '物理副本 Block',
        type: 'line',
        smooth: true,
        yAxisIndex: 1,
        data: sorted.map((entry) => Number(entry.fields.blockInstanceCount ?? 0)),
      },
    ],
  }
})

watch(
  () => route.query,
  () => {
    const category = parseHistoryCategory(route.query.category)
    const path = resolveQueryPath(route.query.path)
    const limit = normalizeLimit(route.query.limit)
    form.category = category
    form.path = path
    form.limit = limit
    if (path) {
      void loadHistory()
      return
    }
    entries.value = []
    errorMessage.value = ''
    queried.value = false
  },
  { immediate: true },
)

function handleCategoryChange() {
  form.path = ''
  entries.value = []
  errorMessage.value = ''
  queried.value = false
}

function handlePathSelected(value: string) {
  form.path = normalizeOptionalPath(value)
}

function submitHistoryQuery() {
  if (!form.path.trim()) {
    errorMessage.value = '请先从 HDFS 选择路径'
    return
  }
  form.path = normalizePath(form.path)
  form.limit = normalizeLimit(form.limit)
  const nextKey = buildQueryKey(form.category, form.path, form.limit)
  if (nextKey === routeStateKey.value) {
    void loadHistory()
    return
  }
  void router.push(buildMetadataHistoryRoute(form.category, form.path, form.limit))
}

async function loadHistory() {
  if (!form.path.trim()) {
    errorMessage.value = '请先从 HDFS 选择路径'
    entries.value = []
    return
  }
  const category = form.category
  const path = normalizePath(form.path)
  const limit = normalizeLimit(form.limit)
  const requestKey = buildQueryKey(category, path, limit)
  activeRequestKey.value = requestKey
  loading.value = true
  errorMessage.value = ''
  queried.value = true
  try {
    const data = await getHistory(category, path, limit)
    if (activeRequestKey.value === requestKey) {
      entries.value = data
    }
  } catch (error) {
    if (activeRequestKey.value === requestKey) {
      errorMessage.value = getErrorMessage(error)
      entries.value = []
    }
  } finally {
    if (activeRequestKey.value === requestKey) {
      loading.value = false
    }
  }
}

function collectLevelKeys(list: MetadataHistoryEntry[]) {
  const keys = new Set<string>()
  list.forEach((entry) => {
    Object.keys(parseJsonMap(entry.fields.levelCounts)).forEach((key) => keys.add(key))
  })
  return Array.from(keys)
}

function parseLevelCount(entry: MetadataHistoryEntry, level: string) {
  return parseJsonMap(entry.fields.levelCounts)[level] ?? 0
}

function resolveQueryPath(value: unknown) {
  const raw = Array.isArray(value) ? value[0] : value
  return typeof raw === 'string' ? normalizeOptionalPath(raw) : ''
}

function normalizeOptionalPath(value: string) {
  return value.trim() ? normalizePath(value) : ''
}

function buildQueryKey(category: HistoryCategory, path: string, limit: number) {
  return `${category}|${path ? normalizePath(path) : ''}|${normalizeLimit(limit)}`
}
</script>

<style scoped src="@/features/hdfs-file-query/views/file-query.css"></style>
<style scoped>
.metadata-history-page {
  gap: 20px;
}

.history-query-panel {
  display: grid;
  gap: 16px;
}

.history-query-grid {
  display: grid;
  grid-template-columns: 220px 140px max-content;
  gap: 14px;
  align-items: end;
}

.history-query-button {
  justify-self: start;
  width: fit-content;
  min-height: 34px;
  padding: 0 12px;
}

.panel-heading p {
  margin: 6px 0 0;
  color: #64748b;
  font-size: 13px;
  font-weight: 700;
  line-height: 1.6;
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

.history-comparison-grid {
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
}

.history-comparison-card small,
.history-comparison-card em {
  display: block;
  margin-top: 8px;
  color: #64748b;
  font-size: 12px;
  font-style: normal;
  font-weight: 800;
  line-height: 1.5;
}

.history-comparison-card[data-direction='up'] small {
  color: #15803d;
}

.history-comparison-card[data-direction='down'] small {
  color: #b91c1c;
}

.path-cell {
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 980px) {
  .history-query-grid {
    grid-template-columns: 1fr;
  }
}
</style>
