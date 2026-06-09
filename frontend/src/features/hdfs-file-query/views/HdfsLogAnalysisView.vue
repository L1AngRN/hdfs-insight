<template>
  <section class="query-page">
    <div class="query-hero">
      <div>
        <span class="eyebrow">Log Analysis</span>
        <h1>日志分析</h1>
        <p>
          从 HDFS 选择日志文件后提交 Spark on YARN 分布式分析，统计 INFO、WARN、ERROR、DEBUG
          等日志级别数量，并可保存分析历史记录。
        </p>
      </div>
      <div class="principle-card">
        <strong>Spark 分布式</strong>
        <span>读取完整日志文件，结果写入 HDFS 输出目录；勾选保存后可在当前页面查看历史分析记录。</span>
      </div>
    </div>

    <HdfsPathPicker
      :model-value="normalizedPath"
      eyebrow="Step 1"
      mode="file"
      title="选择 HDFS 日志文件"
      description="请选择已经上传到 HDFS 的 .log 或 .txt 文件。选择后在下方提交 Spark 分析任务。"
      start-path="/course/logs"
      :accepted-extensions="LOG_FILE_EXTENSIONS"
      placeholder="尚未选择日志文件"
      @update:model-value="handlePickerPathChange"
    />

    <SparkLogLevelJobPanel :path="normalizedPath" />
  </section>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SparkLogLevelJobPanel from '@/features/spark-jobs/components/SparkLogLevelJobPanel.vue'
import HdfsPathPicker from '@/shared/components/hdfs/HdfsPathPicker.vue'

const LOG_FILE_EXTENSIONS = ['.log', '.txt']

const route = useRoute()
const router = useRouter()

const selectedPath = ref(resolvePathQuery())
const normalizedPath = computed(() => normalizePath(selectedPath.value))

function handlePickerPathChange(value: string) {
  selectedPath.value = normalizePath(value)
  syncQuery()
}

function resolvePathQuery() {
  const path = route.query.path
  const inputPath = route.query.inputPath
  if (typeof path === 'string' && path.trim()) return normalizePath(path)
  if (typeof inputPath === 'string' && inputPath.trim()) return normalizePath(inputPath)
  return ''
}

function normalizePath(value: string) {
  const trimmed = value.trim()
  if (!trimmed) return ''
  const normalized = trimmed.startsWith('/') || trimmed.startsWith('hdfs://') ? trimmed : `/${trimmed}`
  return normalized.length > 1 ? normalized.replace(/\/+$/, '') : normalized
}

function syncQuery() {
  const nextQuery = {
    ...route.query,
    path: normalizedPath.value || undefined,
    inputPath: undefined,
    mode: undefined,
  }

  if (route.query.path === nextQuery.path && !route.query.inputPath && !route.query.mode) {
    return
  }

  void router.replace({ path: '/log-analysis', query: nextQuery })
}

watch(
  () => route.query,
  () => {
    const nextPath = resolvePathQuery()
    if (normalizedPath.value !== nextPath) selectedPath.value = nextPath
  },
)
</script>

<style scoped src="./file-query.css"></style>
