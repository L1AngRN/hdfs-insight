<template>
  <section class="panel">
    <div class="panel-heading">
      <h2>在线采样分析</h2>
      <span>点击按钮后读取日志尾部样本并统计日志级别</span>
    </div>

    <p class="notice notice--warn">
      在线采样只读取日志尾部最近 {{ sampleMb }} MB 内容，适合快速预览；分析结果会在当前页面展示，并保存到当前日志的历史记录（HBase 可用时）。
    </p>

    <details class="advanced-settings">
      <summary>高级设置</summary>
      <div class="advanced-grid advanced-grid--single">
        <label>
          采样范围（最近 MB）
          <input v-model.number="sampleMb" type="number" min="1" max="50" />
          <span>默认读取最近 5 MB，超大日志可适当调大，最大建议 50 MB。</span>
        </label>
      </div>
    </details>

    <div class="step-actions">
      <button :disabled="loading || !path.trim()" @click="loadAnalysis">
        {{ loading ? '分析中...' : '开始在线分析' }}
      </button>
      <button type="button" class="ghost-button" :disabled="historyLoading || !path.trim()" @click="toggleHistory">
        {{ historyVisible ? '收起历史记录' : '查看历史记录' }}
      </button>
    </div>

    <div v-if="!path.trim()" class="empty-state">
      请先在页面上方选择一个 HDFS 日志文件。
    </div>
    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>
    <p v-if="analysis && !analysis.formatMatched" class="notice notice--warn">
      未匹配到标准日志级别格式，结果主要归入 OTHER。
    </p>

    <div v-if="analysis" class="summary-grid">
      <article class="metric-card">
        <span>文件大小</span><strong>{{ formatBytes(analysis.fileSizeBytes) }}</strong>
      </article>
      <article class="metric-card">
        <span>实际采样</span><strong>{{ formatBytes(analysis.analyzedBytes) }}</strong>
      </article>
      <article class="metric-card">
        <span>起始偏移</span><strong>{{ analysis.sampleStartOffset }}</strong>
      </article>
      <article class="metric-card">
        <span>采样模式</span><strong>{{ analysis.sampleMode }}</strong>
      </article>
    </div>

    <div v-if="analysis" class="analysis-grid">
      <section class="panel">
        <div class="panel-heading">
          <h2>本次日志级别统计</h2>
          <span>尾部样本</span>
        </div>
        <div class="bar-list">
          <div v-for="level in analysis.levels" :key="level.level" class="bar-row">
            <span>{{ level.level }}</span>
            <div class="bar-track">
              <div class="bar-fill" :style="{ width: `${barWidth(level.count)}%` }"></div>
            </div>
            <strong>{{ level.count }}</strong>
          </div>
        </div>
      </section>
      <aside class="panel">
        <div class="panel-heading">
          <h2>采样说明</h2>
          <span>tail</span>
        </div>
        <dl class="key-value-list">
          <div>
            <dt>路径</dt>
            <dd>{{ analysis.path }}</dd>
          </div>
          <div>
            <dt>设定采样范围</dt>
            <dd>{{ formatBytes(analysis.maxBytes) }}</dd>
          </div>
          <div>
            <dt>保存结果</dt>
            <dd>分析完成后写入当前日志的历史记录（HBase 可用时）</dd>
          </div>
          <div>
            <dt>格式匹配</dt>
            <dd>{{ analysis.formatMatched ? '已匹配日志级别' : '未匹配标准格式' }}</dd>
          </div>
        </dl>
      </aside>
    </div>

    <section v-if="historyVisible" class="panel history-panel">
      <div class="panel-heading">
        <h2>历史分析记录</h2>
        <span>{{ historyLoading ? '读取中…' : `${historyRecords.length} 条记录` }}</span>
      </div>
      <p v-if="historyError" class="notice notice--error">{{ historyError }}</p>
      <div v-else-if="historyLoading" class="empty-state">正在读取当前日志的历史分析记录。</div>
      <div v-else-if="!historyRecords.length" class="empty-state">
        暂无历史记录。请先执行一次在线采样分析，或在 Spark 分析中保存结果。
      </div>
      <div v-else class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>分析时间</th>
              <th>来源</th>
              <th>耗时</th>
              <th>采样大小</th>
              <th>ERROR</th>
              <th>WARN</th>
              <th>INFO</th>
              <th>DEBUG</th>
              <th>OTHER</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="entry in historyRecords" :key="entry.rowKey">
              <td>{{ formatInstant(entry.capturedAt) }}</td>
              <td>{{ entry.fields.source ?? '—' }}</td>
              <td>{{ formatDuration(Number(entry.fields.durationMs ?? 0)) }}</td>
              <td>{{ formatHistoryBytes(entry.fields.analyzedBytes) }}</td>
              <td>{{ levelCount(entry, 'ERROR') }}</td>
              <td>{{ levelCount(entry, 'WARN') }}</td>
              <td>{{ levelCount(entry, 'INFO') }}</td>
              <td>{{ levelCount(entry, 'DEBUG') }}</td>
              <td>{{ levelCount(entry, 'OTHER') }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </section>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { getLogLevelAnalysis } from '@/features/hdfs-file-query/api/fileQueryApi'
import type { LogLevelAnalysis } from '@/features/hdfs-file-query/types/fileQuery'
import { getHistory } from '@/features/metadata-history/api/metadataHistoryApi'
import type { MetadataHistoryEntry } from '@/features/metadata-history/types/metadataHistory'
import { getErrorMessage } from '@/shared/api/request'
import { formatBytes } from '@/shared/utils/storageFormat'

const props = defineProps<{
  path: string
}>()

const HISTORY_LIMIT = 10
const sampleMb = ref(5)
const maxBytes = computed(() => Math.max(1, Number(sampleMb.value) || 1) * 1024 * 1024)
const analysis = ref<LogLevelAnalysis | null>(null)
const loading = ref(false)
const errorMessage = ref('')
const historyVisible = ref(false)
const historyLoading = ref(false)
const historyError = ref('')
const historyRecords = ref<MetadataHistoryEntry[]>([])
const maxCount = computed(() =>
  Math.max(1, ...(analysis.value?.levels.map((item) => item.count) ?? [0])),
)

async function loadAnalysis() {
  if (!props.path.trim()) {
    errorMessage.value = '请先选择一个 HDFS 日志文件'
    return
  }
  loading.value = true
  errorMessage.value = ''
  analysis.value = null
  try {
    analysis.value = await getLogLevelAnalysis(normalizePath(props.path), maxBytes.value)
    if (historyVisible.value) {
      await loadHistory()
    }
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function toggleHistory() {
  historyVisible.value = !historyVisible.value
  if (historyVisible.value) {
    await loadHistory()
  }
}

async function loadHistory() {
  if (!props.path.trim()) return
  historyLoading.value = true
  historyError.value = ''
  try {
    historyRecords.value = await getHistory('log', normalizePath(props.path), HISTORY_LIMIT)
  } catch (error) {
    historyRecords.value = []
    historyError.value = getErrorMessage(error)
  } finally {
    historyLoading.value = false
  }
}

function barWidth(count: number) {
  return (count / maxCount.value) * 100
}

function normalizePath(value: string) {
  const trimmed = value.trim() || '/'
  return trimmed.startsWith('/') ? trimmed : `/${trimmed}`
}

function levelCount(entry: MetadataHistoryEntry, level: string) {
  return parseLevelCounts(entry.fields.levelCounts)[level] ?? 0
}

function parseLevelCounts(value: string | undefined) {
  if (!value) return {}
  try {
    const parsed = JSON.parse(value) as Record<string, number>
    return parsed && typeof parsed === 'object' ? parsed : {}
  } catch {
    return {}
  }
}

function formatHistoryBytes(value: string | undefined) {
  const parsed = Number(value)
  return Number.isFinite(parsed) && parsed > 0 ? formatBytes(parsed) : '—'
}

function formatDuration(ms: number) {
  if (!ms) return '—'
  if (ms < 1000) return `${ms} ms`
  const seconds = ms / 1000
  return `${seconds.toFixed(seconds >= 10 ? 1 : 2)} s`
}

function formatInstant(value: string) {
  try {
    return new Date(value).toLocaleString()
  } catch {
    return value
  }
}

watch(
  () => props.path,
  () => {
    errorMessage.value = ''
    historyError.value = ''
    analysis.value = null
    historyRecords.value = []
    historyVisible.value = false
  },
)
</script>

<style scoped src="@/features/hdfs-file-query/views/file-query.css"></style>
<style scoped>
.advanced-settings {
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 12px;
  background: #f8fafc;
}
.advanced-settings summary {
  cursor: pointer;
  color: #1d4ed8;
  font-weight: 900;
}
.advanced-grid {
  display: grid;
  grid-template-columns: minmax(180px, 260px);
  gap: 14px;
  margin-top: 12px;
}
.advanced-grid label span {
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
  line-height: 1.5;
}
.step-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.history-panel {
  margin-top: 18px;
}
</style>
