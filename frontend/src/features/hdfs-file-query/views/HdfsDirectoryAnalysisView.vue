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

    <div v-if="task" class="analysis-grid">
      <section class="panel">
        <div class="panel-heading"><h2>文件类型统计</h2><span>按扩展名</span></div>
        <BarList :items="task.fileTypeStats" value-key="count" label-key="name" />
      </section>
      <section class="panel">
        <div class="panel-heading"><h2>大小区间统计</h2><span>文件数量</span></div>
        <BarList :items="task.fileSizeBucketStats" value-key="count" label-key="name" />
      </section>
      <section class="panel">
        <div class="panel-heading"><h2>DataNode Block 承载负载分布</h2><span>包含副本实例</span></div>
        <BarList :items="task.dataNodeBlockStats" value-key="blockInstanceCount" label-key="node" />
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
import { defineComponent, h, onBeforeUnmount, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { createDirectoryAnalysisTask, getDirectoryAnalysisTask } from '@/features/hdfs-file-query/api/fileQueryApi'
import type { DirectoryAnalysisTask } from '@/features/hdfs-file-query/types/fileQuery'
import { getErrorMessage } from '@/shared/api/request'
import { formatDateTime } from '@/shared/utils/storageFormat'

type BarItem = Record<string, string | number>

const BarList = defineComponent({
  props: {
    items: { type: Array<BarItem>, required: true },
    labelKey: { type: String, required: true },
    valueKey: { type: String, required: true },
  },
  setup(props) {
    return () => {
      const max = Math.max(1, ...props.items.map((item) => Number(item[props.valueKey]) || 0))
      return h('div', { class: 'bar-list' }, props.items.map((item) => {
        const value = Number(item[props.valueKey]) || 0
        return h('div', { class: 'bar-row', key: String(item[props.labelKey]) }, [
          h('span', String(item[props.labelKey])),
          h('div', { class: 'bar-track' }, [h('div', { class: 'bar-fill', style: { width: `${(value / max) * 100}%` } })]),
          h('strong', String(value)),
        ])
      }))
    }
  },
})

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
</style>
