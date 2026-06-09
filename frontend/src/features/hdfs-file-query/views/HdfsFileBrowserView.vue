<template>
  <section class="query-page">
    <div class="file-explorer">
      <header class="explorer-header">
        <div>
          <span class="eyebrow">HDFS File Browser</span>
          <h1>HDFS 文件浏览</h1>
          <p>像文件管理器一样查看 HDFS 目录、文件名称、修改日期、类型、大小和基础元数据。</p>
        </div>
        <RouterLink
          class="ghost-button"
          :to="`/files/analysis?path=${encodeURIComponent(currentPath)}`"
        >
          目录统计分析
        </RouterLink>
      </header>

      <div class="explorer-toolbar">
        <button
          class="icon-button"
          :disabled="loading || isRootPath"
          title="返回上级目录"
          @click="goParent"
        >
          返回上级
        </button>
        <nav class="breadcrumb-bar" aria-label="HDFS 路径面包屑">
          <template v-for="(segment, index) in breadcrumbSegments" :key="segment.path">
            <button
              class="breadcrumb-item"
              :class="{ active: segment.path === currentPath }"
              :disabled="loading || segment.path === currentPath"
              @click="jumpToPath(segment.path)"
            >
              {{ segment.name }}
            </button>
            <span v-if="index < breadcrumbSegments.length - 1" class="breadcrumb-separator">/</span>
          </template>
        </nav>
        <button :class="{ 'is-loading': loading }" :disabled="loading" @click="refreshBrowser">
          <span v-if="loading" class="loading-spinner" aria-hidden="true"></span>
          {{ loading ? '刷新中...' : '刷新' }}
        </button>
      </div>

      <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>

      <div class="explorer-content">
        <div class="explorer-statusbar">
          <span>{{ files.length }} 个项目</span>
        </div>

        <div class="table-wrap explorer-table-wrap" :class="{ 'is-loading': loading }">
          <div v-if="loading" class="directory-loading" role="status" aria-live="polite">
            <span class="loading-spinner loading-spinner--large" aria-hidden="true"></span>
            <span>正在加载目录内容，请稍候...</span>
          </div>
          <table class="explorer-table">
            <thead>
              <tr>
                <th>名称</th>
                <th>修改日期</th>
                <th>类型</th>
                <th>大小</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="files.length === 0 && !loading">
                <td class="empty-row" colspan="5">当前目录为空</td>
              </tr>
              <tr v-for="item in files" :key="item.path">
                <td>
                  <button class="file-name-button" @click="openItem(item)">
                    <span class="file-icon" aria-hidden="true">{{
                      item.type === 'DIRECTORY' ? '▸' : '·'
                    }}</span>
                    <span>{{ item.name }}</span>
                  </button>
                </td>
                <td>{{ item.modificationTime ? formatDateTime(item.modificationTime) : '-' }}</td>
                <td>{{ displayType(item) }}</td>
                <td>
                  {{
                    item.type === 'FILE' && item.sizeBytes !== null
                      ? formatBytes(item.sizeBytes)
                      : '-'
                  }}
                </td>
                <td class="actions-cell">
                  <button
                    v-if="item.type === 'DIRECTORY'"
                    class="mini-button"
                    @click="enterDirectory(item.path)"
                  >
                    打开
                  </button>
                  <RouterLink
                    v-if="item.type === 'DIRECTORY'"
                    class="mini-button"
                    :to="`/files/analysis?path=${encodeURIComponent(item.path)}`"
                  >
                    目录分析
                  </RouterLink>
                  <a v-if="item.type === 'FILE'" class="mini-button" :href="downloadUrl(item.path)"
                    >下载</a
                  >
                  <button
                    v-if="item.type === 'FILE'"
                    class="mini-button"
                    @click="openBlockDistribution(item.path)"
                  >
                    块分布
                  </button>
                  <RouterLink
                    v-if="item.type === 'FILE' && isLogFile(item.path)"
                    class="mini-button"
                    :to="`/log-analysis?path=${encodeURIComponent(item.path)}`"
                  >
                    日志分析
                  </RouterLink>
                  <button
                    v-if="item.type === 'FILE' && isLogFile(item.path)"
                    class="mini-button"
                    @click="openBenchmarkDialog(item.path)"
                  >
                    性能对比
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <div class="explorer-statusbar explorer-statusbar--bottom">
          <span>目录：{{ directoryCount }} 个</span>
          <span>文件：{{ fileCount }} 个</span>
          <span>文件总大小：{{ formatBytes(totalFileSize) }}</span>
        </div>
      </div>
    </div>

    <BenchmarkDialog
      :open="benchmarkDialogOpen"
      :input-path="benchmarkInputPath"
      @close="closeBenchmarkDialog"
    />
    <HdfsBlockDistributionDialog
      :open="blockDialogOpen"
      :path="blockDialogPath"
      @close="closeBlockDistribution"
    />
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import BenchmarkDialog from '@/features/benchmark/components/BenchmarkDialog.vue'
import HdfsBlockDistributionDialog from '@/features/hdfs-file-query/components/HdfsBlockDistributionDialog.vue'
import { listFiles } from '@/features/hdfs-file-query/api/fileQueryApi'
import type { FileMetadata } from '@/features/hdfs-file-query/types/fileQuery'
import { getErrorMessage } from '@/shared/api/request'
import { formatBytes, formatDateTime } from '@/shared/utils/storageFormat'

const currentPath = ref('/course/logs')
const files = ref<FileMetadata[]>([])
const loading = ref(false)
const errorMessage = ref('')
const benchmarkDialogOpen = ref(false)
const benchmarkInputPath = ref('')
const blockDialogOpen = ref(false)
const blockDialogPath = ref('')

const isRootPath = computed(() => currentPath.value === '/')
const breadcrumbSegments = computed(() => {
  const segments = currentPath.value.split('/').filter(Boolean)
  const breadcrumbs = [{ name: '根目录', path: '/' }]
  let path = ''
  for (const segment of segments) {
    path += `/${segment}`
    breadcrumbs.push({ name: segment, path })
  }
  return breadcrumbs
})
const directoryCount = computed(
  () => files.value.filter((item) => item.type === 'DIRECTORY').length,
)
const fileCount = computed(() => files.value.filter((item) => item.type === 'FILE').length)
const totalFileSize = computed(() =>
  files.value.reduce(
    (total, item) => total + (item.type === 'FILE' ? (item.sizeBytes ?? 0) : 0),
    0,
  ),
)

async function loadBrowser(path: string) {
  loading.value = true
  errorMessage.value = ''
  currentPath.value = normalizePath(path)
  try {
    files.value = await listFiles(currentPath.value)
  } catch (error) {
    files.value = []
    errorMessage.value = getErrorMessage(error)
  } finally {
    loading.value = false
  }
}

function refreshBrowser() {
  void loadBrowser(currentPath.value)
}

function openItem(item: FileMetadata) {
  if (item.type === 'DIRECTORY') {
    enterDirectory(item.path)
  }
}

function enterDirectory(path: string) {
  jumpToPath(path)
}

function jumpToPath(path: string) {
  void loadBrowser(path)
}

function goParent() {
  if (isRootPath.value) return
  const parent = currentPath.value.slice(0, currentPath.value.lastIndexOf('/')) || '/'
  void loadBrowser(parent)
}

function normalizePath(value: string) {
  const trimmed = value.trim() || '/'
  const normalized = trimmed.startsWith('/') ? trimmed : `/${trimmed}`
  return normalized.length > 1 ? normalized.replace(/\/+$/, '') : normalized
}

function displayType(item: FileMetadata) {
  if (item.type === 'DIRECTORY') {
    return '文件夹'
  }
  const extension = item.name.includes('.') ? item.name.split('.').pop()?.toUpperCase() : undefined
  return extension ? `${extension} 文件` : '文件'
}

function isLogFile(path: string) {
  return /\.(log|txt)$/i.test(path)
}

function openBenchmarkDialog(path: string) {
  benchmarkInputPath.value = path
  benchmarkDialogOpen.value = true
}

function closeBenchmarkDialog() {
  benchmarkDialogOpen.value = false
}

function openBlockDistribution(path: string) {
  blockDialogPath.value = path
  blockDialogOpen.value = true
}

function closeBlockDistribution() {
  blockDialogOpen.value = false
}

function downloadUrl(path: string) {
  return `/api/files/download?path=${encodeURIComponent(path)}`
}

onMounted(refreshBrowser)
</script>

<style scoped src="./file-query.css"></style>
