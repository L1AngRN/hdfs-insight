<template>
  <section class="file-explorer hdfs-path-picker">
    <header class="explorer-header">
      <div>
        <span v-if="eyebrow" class="eyebrow">{{ eyebrow }}</span>
        <h1>{{ title }}</h1>
        <p>{{ description }}</p>
      </div>
      <button class="ghost-button" :class="{ 'is-loading': loading }" :disabled="loading" @click="loadFiles">
        <span v-if="loading" class="loading-spinner" aria-hidden="true"></span>
        {{ loading ? '刷新中...' : '刷新目录' }}
      </button>
    </header>

    <div class="explorer-toolbar hdfs-path-picker__toolbar">
      <button class="icon-button" :disabled="loading || isRootPath" @click="goParent">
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
      <button v-if="canSelectCurrentDirectory" class="mini-button" @click="selectPath(currentPath)">
        选择当前目录
      </button>
    </div>

    <p v-if="errorMessage" class="notice notice--error hdfs-path-picker__notice">
      {{ errorMessage }}
    </p>

    <div class="explorer-content">
      <div class="explorer-statusbar">
        <span>{{ files.length }} 个项目</span>
        <span>已选择：{{ modelValue || placeholder }}</span>
      </div>

      <div
        class="table-wrap explorer-table-wrap hdfs-path-picker__table-wrap"
        :class="{ 'is-loading': loading }"
      >
        <div v-if="loading" class="directory-loading" role="status" aria-live="polite">
          <span class="loading-spinner loading-spinner--large" aria-hidden="true"></span>
          <span>正在加载目录内容，请稍候...</span>
        </div>
        <table class="explorer-table">
          <thead>
            <tr>
              <th>名称</th>
              <th>类型</th>
              <th>大小</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="files.length === 0 && !loading">
              <td class="empty-row" colspan="4">当前目录为空</td>
            </tr>
            <tr
              v-for="item in files"
              :key="item.path"
              :class="{ selected: item.path === modelValue }"
            >
              <td>
                <button class="file-name-button" @click="openItem(item)">
                  <span class="file-icon" aria-hidden="true">{{
                    item.type === 'DIRECTORY' ? '▸' : '·'
                  }}</span>
                  <span>{{ item.name }}</span>
                </button>
              </td>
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
                <button
                  v-if="canSelect(item)"
                  class="mini-button"
                  :class="{ 'hdfs-path-picker__select-button--active': item.path === modelValue }"
                  @click="selectPath(item.path)"
                >
                  {{ item.path === modelValue ? '取消' : '选择' }}
                </button>
                <span v-else-if="item.type === 'FILE'" class="hdfs-path-picker__muted-action"
                  >不可选择</span
                >
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { listFiles } from '@/features/hdfs-file-query/api/fileQueryApi'
import type { FileMetadata } from '@/features/hdfs-file-query/types/fileQuery'
import { getErrorMessage } from '@/shared/api/request'
import { formatBytes } from '@/shared/utils/storageFormat'

type HdfsPathPickerMode = 'file' | 'directory' | 'any'

const props = withDefaults(
  defineProps<{
    modelValue: string
    mode?: HdfsPathPickerMode
    title?: string
    description?: string
    eyebrow?: string
    startPath?: string
    acceptedExtensions?: string[]
    placeholder?: string
  }>(),
  {
    mode: 'file',
    title: '选择 HDFS 路径',
    description: '从 HDFS 目录中选择文件或目录。',
    eyebrow: '',
    startPath: '/course/logs',
    acceptedExtensions: () => [],
    placeholder: '请选择路径',
  },
)

const emit = defineEmits<{
  'update:modelValue': [value: string]
}>()

const currentPath = ref(resolveInitialDirectory())
const files = ref<FileMetadata[]>([])
const loading = ref(false)
const errorMessage = ref('')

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
const canSelectCurrentDirectory = computed(() => props.mode === 'directory' || props.mode === 'any')
const normalizedExtensions = computed(() =>
  props.acceptedExtensions.map((extension) => extension.toLowerCase()),
)

watch(
  () => props.modelValue,
  (value) => {
    if (!value || props.mode === 'directory') return
    const nextDirectory = directoryFromPath(value)
    if (nextDirectory !== currentPath.value) {
      currentPath.value = nextDirectory
      void loadFiles()
    }
  },
)

async function loadFiles() {
  loading.value = true
  errorMessage.value = ''
  try {
    files.value = await listFiles(currentPath.value)
  } catch (error) {
    files.value = []
    errorMessage.value = getErrorMessage(error)
  } finally {
    loading.value = false
  }
}

function openItem(item: FileMetadata) {
  if (item.type === 'DIRECTORY') {
    enterDirectory(item.path)
    return
  }
  if (canSelect(item)) {
    selectPath(item.path)
  }
}

function enterDirectory(path: string) {
  jumpToPath(path)
}

function jumpToPath(path: string) {
  currentPath.value = normalizePath(path)
  void loadFiles()
}

function goParent() {
  if (isRootPath.value) return
  currentPath.value = directoryFromPath(currentPath.value)
  void loadFiles()
}

function selectPath(path: string) {
  emit('update:modelValue', path === props.modelValue ? '' : path)
}

function canSelect(item: FileMetadata) {
  if (props.mode === 'directory') {
    return item.type === 'DIRECTORY'
  }
  if (props.mode === 'file') {
    return item.type === 'FILE' && isAcceptedFile(item.path)
  }
  return item.type === 'DIRECTORY' || (item.type === 'FILE' && isAcceptedFile(item.path))
}

function displayType(item: FileMetadata) {
  if (item.type === 'DIRECTORY') {
    return '文件夹'
  }
  return isAcceptedFile(item.path) ? '可选文件' : '文件'
}

function isAcceptedFile(path: string) {
  if (normalizedExtensions.value.length === 0) {
    return true
  }
  const lowerPath = path.toLowerCase()
  return normalizedExtensions.value.some((extension) => lowerPath.endsWith(extension))
}

function resolveInitialDirectory() {
  if (props.modelValue) {
    return props.mode === 'directory'
      ? normalizePath(props.modelValue)
      : directoryFromPath(props.modelValue)
  }
  return normalizePath(props.startPath)
}

function normalizePath(value: string) {
  const trimmed = value.trim() || '/'
  const normalized = trimmed.startsWith('/') ? trimmed : `/${trimmed}`
  return normalized.length > 1 ? normalized.replace(/\/+$/, '') : normalized
}

function directoryFromPath(path: string) {
  const normalized = normalizePath(path)
  if (normalized === '/') return '/'
  return normalized.slice(0, normalized.lastIndexOf('/')) || '/'
}

onMounted(loadFiles)
</script>

<style scoped src="@/features/hdfs-file-query/views/file-query.css"></style>
<style scoped>
.hdfs-path-picker {
  border-color: #bfdbfe;
}

.hdfs-path-picker__toolbar {
  grid-template-columns: auto minmax(0, 1fr) auto;
}

.hdfs-path-picker__muted-action {
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
}

.hdfs-path-picker__notice {
  margin: 14px 16px 0;
}

.hdfs-path-picker__table-wrap {
  min-height: 280px;
}

.hdfs-path-picker__select-button--active {
  color: #ffffff;
  background: #1d4ed8;
}

.hdfs-path-picker__muted-action {
  display: inline-flex;
  align-items: center;
  min-height: 30px;
}

@media (max-width: 980px) {
  .hdfs-path-picker__toolbar {
    grid-template-columns: 1fr;
  }
}
</style>
