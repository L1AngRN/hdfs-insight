<template>
  <section class="query-page">
    <div class="query-hero">
      <div>
        <span class="eyebrow">Log Analysis</span>
        <h1>日志尾部采样分析</h1>
        <p>
          独立于文件浏览模块，只读取日志尾部 N MB 并通过正则统计 INFO、WARN、ERROR、DEBUG、TRACE
          等级。
        </p>
      </div>
      <div class="principle-card">
        <strong>内容边界</strong><span>不支持压缩、列式和二进制文件；大文件默认尾部采样。</span>
      </div>
    </div>

    <div class="toolbar-card log-toolbar">
      <label>日志路径<input v-model="pathInput" placeholder="/course/logs/Zookeeper.log" /></label>
      <label>最大采样字节<input v-model.number="maxBytes" type="number" min="1024" /></label>
      <button :disabled="loading" @click="loadAnalysis">
        {{ loading ? '分析中...' : '开始日志分析' }}
      </button>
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
        <span>采样大小</span><strong>{{ formatBytes(analysis.analyzedBytes) }}</strong>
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
          <h2>日志级别统计</h2>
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
            <dt>最大采样</dt>
            <dd>{{ formatBytes(analysis.maxBytes) }}</dd>
          </div>
          <div>
            <dt>格式匹配</dt>
            <dd>{{ analysis.formatMatched ? '已匹配日志级别' : '未匹配标准格式' }}</dd>
          </div>
        </dl>
      </aside>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { getLogLevelAnalysis } from '@/features/hdfs-file-query/api/fileQueryApi'
import type { LogLevelAnalysis } from '@/features/hdfs-file-query/types/fileQuery'
import { getErrorMessage } from '@/shared/api/request'
import { formatBytes } from '@/shared/utils/storageFormat'

const route = useRoute()
const pathInput = ref((route.query.path as string | undefined) ?? '/course/logs/Zookeeper.log')
const maxBytes = ref(5 * 1024 * 1024)
const analysis = ref<LogLevelAnalysis | null>(null)
const loading = ref(false)
const errorMessage = ref('')
const maxCount = computed(() =>
  Math.max(1, ...(analysis.value?.levels.map((item) => item.count) ?? [0])),
)

async function loadAnalysis() {
  loading.value = true
  errorMessage.value = ''
  analysis.value = null
  try {
    analysis.value = await getLogLevelAnalysis(normalizePath(pathInput.value), maxBytes.value)
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    loading.value = false
  }
}

function barWidth(count: number) {
  return (count / maxCount.value) * 100
}

function normalizePath(value: string) {
  const trimmed = value.trim() || '/'
  return trimmed.startsWith('/') ? trimmed : `/${trimmed}`
}

onMounted(loadAnalysis)
</script>

<style scoped src="./file-query.css"></style>
<style scoped>
.log-toolbar {
  grid-template-columns: minmax(0, 1fr) 180px auto;
}
</style>
