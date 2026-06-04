<template>
  <section class="file-ops-page" @click="closeContextMenu">
    <div class="hero-panel">
      <div>
        <span class="eyebrow">HDFS File Manager</span>
        <h1>HDFS 文件管理</h1>
        <p>统一浏览、分析和管理 HDFS 文件：支持目录跳转、上传、新建、下载、重命名和删除。</p>
      </div>
    </div>

    <div v-if="notice" class="notice" :class="`notice--${notice.type}`">
      <strong>{{ notice.title }}</strong>
      <span>{{ notice.message }}</span>
    </div>

    <div class="file-manager">
      <header class="manager-toolbar">
        <button class="ghost-button" :disabled="isBusy || isRootPath" @click="goParent">返回上级</button>

        <nav class="breadcrumb-bar" aria-label="HDFS 路径面包屑">
          <template v-for="(segment, index) in breadcrumbSegments" :key="segment.path">
            <button
              class="breadcrumb-item"
              :class="{ active: segment.path === currentPath }"
              :disabled="isBusy || segment.path === currentPath"
              @click="jumpToPath(segment.path)"
            >
              {{ segment.name }}
            </button>
            <span v-if="index < breadcrumbSegments.length - 1" class="breadcrumb-separator">/</span>
          </template>
        </nav>

        <div class="toolbar-actions">
          <button :disabled="isBusy" @click="triggerUploadPicker">上传文件</button>
          <button class="ghost-button" :disabled="isBusy" @click="createDirectory">新建文件夹</button>
          <button class="ghost-button" :class="{ 'is-loading': loading }" :disabled="isBusy" @click="refreshBrowser">
            {{ loading ? '刷新中...' : '刷新' }}
          </button>
        </div>

        <input
          ref="fileInputRef"
          class="hidden-file-input"
          multiple
          type="file"
          @change="handleFileInputChange"
        />
        <input
          ref="overwriteInputRef"
          class="hidden-file-input"
          type="file"
          @change="handleOverwriteInputChange"
        />
      </header>

      <div class="manager-statusbar">
        <span>{{ files.length }} 个项目</span>
        <span>目录 {{ directoryCount }} 个</span>
        <span>文件 {{ fileCount }} 个</span>
        <span>文件总大小 {{ formatBytes(totalFileSize) }}</span>
      </div>

      <div
        class="drop-table-wrap"
        :class="{ 'is-loading': loading }"
        @contextmenu.prevent="openBlankContextMenu"
      >
        <div v-if="loading" class="directory-loading" role="status" aria-live="polite">
          <span class="loading-spinner loading-spinner--large" aria-hidden="true"></span>
          <span>正在加载目录内容，请稍候...</span>
        </div>

        <table class="file-table">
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
              <td class="empty-row" colspan="5">当前目录为空，可以上传文件或新建文件夹</td>
            </tr>
            <tr
              v-for="item in files"
              :key="item.path"
              @contextmenu.prevent.stop="openItemContextMenu($event, item)"
              @dblclick="openItem(item)"
            >
              <td>
                <button class="file-name-button" @click="openItem(item)">
                  <span class="file-icon" aria-hidden="true">{{ item.type === 'DIRECTORY' ? '▸' : '·' }}</span>
                  <span>{{ item.name }}</span>
                </button>
              </td>
              <td>{{ item.modificationTime ? formatDateTime(item.modificationTime) : '-' }}</td>
              <td>{{ displayType(item) }}</td>
              <td>{{ item.type === 'FILE' && item.sizeBytes !== null ? formatBytes(item.sizeBytes) : '-' }}</td>
              <td class="actions-cell">
                <RouterLink
                  v-if="item.type === 'DIRECTORY'"
                  class="mini-button"
                  :to="`/files/analysis?path=${encodeURIComponent(item.path)}`"
                >
                  目录分析
                </RouterLink>
                <button
                  v-if="item.type === 'FILE'"
                  class="mini-button"
                  @click="openBlockDistribution(item.path)"
                >
                  块分布
                </button>
                <button
                  v-if="item.type === 'FILE'"
                  class="mini-button"
                  @click="triggerLogicalOverwrite(item)"
                >
                  逻辑修改
                </button>
                <RouterLink
                  v-if="item.type === 'FILE' && isLogFile(item.path)"
                  class="mini-button"
                  :to="`/log-analysis?path=${encodeURIComponent(item.path)}`"
                >
                  日志分析
                </RouterLink>
                <RouterLink
                  v-if="item.type === 'FILE' && isLogFile(item.path)"
                  class="mini-button"
                  :to="`/benchmark?path=${encodeURIComponent(item.path)}`"
                >
                  性能对比
                </RouterLink>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div
      v-if="contextMenu.visible"
      class="context-menu"
      :style="contextMenuStyle"
      @click.stop
      @contextmenu.prevent
    >
      <template v-if="contextMenu.item">
        <button v-if="contextMenu.item.type === 'DIRECTORY'" @click="openContextDirectory">打开</button>
        <button v-if="contextMenu.item.type === 'FILE'" @click="downloadContextFile">下载</button>
        <button v-if="contextMenu.item.type === 'FILE'" @click="openContextBlockDistribution">块分布</button>
        <button v-if="contextMenu.item.type === 'FILE'" @click="overwriteContextFile">逻辑修改</button>
        <button @click="renameContextItem">重命名</button>
        <button class="danger" @click="deleteContextItem">删除</button>
      </template>
      <template v-else>
        <button @click="triggerUploadPicker">上传文件</button>
        <button @click="createDirectory">新建文件夹</button>
        <button @click="refreshBrowser">刷新</button>
      </template>
    </div>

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
import HdfsBlockDistributionDialog from '@/features/hdfs-file-query/components/HdfsBlockDistributionDialog.vue'
import { listFiles } from '@/features/hdfs-file-query/api/fileQueryApi'
import type { FileMetadata } from '@/features/hdfs-file-query/types/fileQuery'
import {
  deleteHdfsPath,
  downloadHdfsFile,
  mkdirHdfsDirectory,
  overwriteHdfsFile,
  renameHdfsPath,
  uploadHdfsFile,
} from '@/features/hdfs-file-operations/api/fileOperationApi'
import { getErrorMessage } from '@/shared/api/request'
import { formatBytes, formatDateTime } from '@/shared/utils/storageFormat'

type OperationKey = 'list' | 'upload' | 'mkdir' | 'download' | 'delete' | 'rename' | 'overwrite'

interface NoticeState {
  type: 'success' | 'error'
  title: string
  message: string
}

interface ContextMenuState {
  visible: boolean
  x: number
  y: number
  item: FileMetadata | null
}

const currentPath = ref('/course/logs')
const files = ref<FileMetadata[]>([])
const loading = ref(false)
const busyOperation = ref<OperationKey | null>(null)
const notice = ref<NoticeState | null>(null)
const fileInputRef = ref<HTMLInputElement | null>(null)
const overwriteInputRef = ref<HTMLInputElement | null>(null)
const pendingOverwriteItem = ref<FileMetadata | null>(null)
const blockDialogOpen = ref(false)
const blockDialogPath = ref('')
const contextMenu = ref<ContextMenuState>({
  visible: false,
  x: 0,
  y: 0,
  item: null,
})

const isBusy = computed(() => loading.value || busyOperation.value !== null)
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
  files.value.reduce((total, item) => total + (item.type === 'FILE' ? (item.sizeBytes ?? 0) : 0), 0),
)
const contextMenuStyle = computed(() => ({
  left: `${contextMenu.value.x}px`,
  top: `${contextMenu.value.y}px`,
}))

async function loadBrowser(path: string): Promise<void> {
  loading.value = true
  notice.value = null
  currentPath.value = normalizePath(path)
  try {
    files.value = await listFiles(currentPath.value)
  } catch (error) {
    files.value = []
    showError('加载目录失败', getErrorMessage(error))
  } finally {
    loading.value = false
  }
}

function refreshBrowser(): void {
  closeContextMenu()
  void loadBrowser(currentPath.value)
}

function openItem(item: FileMetadata): void {
  if (item.type === 'DIRECTORY') {
    jumpToPath(item.path)
  }
}

function jumpToPath(path: string): void {
  closeContextMenu()
  void loadBrowser(path)
}

function goParent(): void {
  if (isRootPath.value) return
  const parent = currentPath.value.slice(0, currentPath.value.lastIndexOf('/')) || '/'
  void loadBrowser(parent)
}

function triggerUploadPicker(): void {
  closeContextMenu()
  fileInputRef.value?.click()
}

function handleFileInputChange(event: Event): void {
  const input = event.target as HTMLInputElement
  const selectedFiles = Array.from(input.files ?? [])
  input.value = ''
  void uploadFiles(selectedFiles)
}

async function uploadFiles(selectedFiles: File[]): Promise<void> {
  const [firstFile] = selectedFiles
  if (!firstFile) return
  let uploadedPath = ''
  const succeeded = await runOperation('upload', async () => {
    for (const file of selectedFiles) {
      const result = await uploadHdfsFile(file, currentPath.value)
      uploadedPath = result.targetPath ?? joinPath(currentPath.value, file.name)
    }
    return selectedFiles.length === 1
      ? `已上传 ${firstFile.name} 到 ${currentPath.value}`
      : `已上传 ${selectedFiles.length} 个文件到 ${currentPath.value}`
  })
  if (succeeded && uploadedPath) {
    openBlockDistribution(uploadedPath)
  }
}

function triggerLogicalOverwrite(item: FileMetadata): void {
  closeContextMenu()
  if (item.type !== 'FILE') return
  const confirmed = window.confirm(
    `HDFS 不支持原地随机修改。将通过“删除原文件 + 重新上传”模拟修改：${item.path}。是否继续？`,
  )
  if (!confirmed) return
  pendingOverwriteItem.value = item
  overwriteInputRef.value?.click()
}

function handleOverwriteInputChange(event: Event): void {
  const input = event.target as HTMLInputElement
  const [file] = Array.from(input.files ?? [])
  input.value = ''
  void overwriteFile(file)
}

async function overwriteFile(file: File | undefined): Promise<void> {
  const item = pendingOverwriteItem.value
  pendingOverwriteItem.value = null
  if (!file || !item) return

  let overwrittenPath = ''
  const succeeded = await runOperation('overwrite', async () => {
    const result = await overwriteHdfsFile(file, item.path)
    overwrittenPath = result.targetPath ?? item.path
    return `已逻辑修改 ${item.name}：删除原文件并重新上传，Block 副本将重新分布。`
  })
  if (succeeded && overwrittenPath) {
    openBlockDistribution(overwrittenPath)
  }
}

async function createDirectory(): Promise<void> {
  closeContextMenu()
  const rawName = window.prompt('请输入新文件夹名称')
  if (rawName === null) return
  const directoryName = normalizeEntryName(rawName)
  if (!directoryName) {
    showError('新建文件夹失败', '文件夹名称不能为空，且不能包含 / 或 \\。')
    return
  }

  await runOperation('mkdir', async () => {
    const targetPath = joinPath(currentPath.value, directoryName)
    await mkdirHdfsDirectory(targetPath)
    return `已创建文件夹 ${targetPath}`
  })
}

function openItemContextMenu(event: MouseEvent, item: FileMetadata): void {
  openContextMenu(event, item)
}

function openBlankContextMenu(event: MouseEvent): void {
  openContextMenu(event, null)
}

function openContextMenu(event: MouseEvent, item: FileMetadata | null): void {
  const menuWidth = 168
  const menuHeight = item?.type === 'FILE' ? 214 : item ? 144 : 132
  contextMenu.value = {
    visible: true,
    x: Math.min(event.clientX, window.innerWidth - menuWidth - 8),
    y: Math.min(event.clientY, window.innerHeight - menuHeight - 8),
    item,
  }
}

function closeContextMenu(): void {
  contextMenu.value.visible = false
}

function openContextDirectory(): void {
  const item = contextMenu.value.item
  if (item?.type === 'DIRECTORY') {
    jumpToPath(item.path)
  }
}

async function downloadContextFile(): Promise<void> {
  const item = contextMenu.value.item
  closeContextMenu()
  if (!item) return

  await downloadFile(item)
}

async function downloadFile(item: FileMetadata): Promise<void> {
  if (item.type !== 'FILE') return

  await runOperation(
    'download',
    async () => {
      const blob = await downloadHdfsFile(item.path)
      triggerBrowserDownload(blob, item.name)
      return `已开始下载 ${item.name}`
    },
    false,
  )
}

function openContextBlockDistribution(): void {
  const item = contextMenu.value.item
  closeContextMenu()
  if (item?.type === 'FILE') {
    openBlockDistribution(item.path)
  }
}

function overwriteContextFile(): void {
  const item = contextMenu.value.item
  if (item?.type === 'FILE') {
    triggerLogicalOverwrite(item)
  }
}

function openBlockDistribution(path: string): void {
  closeContextMenu()
  blockDialogPath.value = path
  blockDialogOpen.value = true
}

function closeBlockDistribution(): void {
  blockDialogOpen.value = false
}

async function renameContextItem(): Promise<void> {
  const item = contextMenu.value.item
  closeContextMenu()
  if (!item) return

  const rawName = window.prompt(`请输入新的${item.type === 'DIRECTORY' ? '文件夹' : '文件'}名称`, item.name)
  if (rawName === null) return
  const newName = normalizeEntryName(rawName)
  if (!newName) {
    showError('重命名失败', '名称不能为空，且不能包含 / 或 \\。')
    return
  }
  if (newName === item.name) return

  await runOperation('rename', async () => {
    await renameHdfsPath({ sourcePath: item.path, newName })
    return `已将 ${item.name} 重命名为 ${newName}`
  })
}

async function deleteContextItem(): Promise<void> {
  const item = contextMenu.value.item
  closeContextMenu()
  if (!item) return

  const targetType = item.type === 'DIRECTORY' ? '文件夹' : '文件'
  const message =
    item.type === 'DIRECTORY'
      ? `确认删除文件夹 ${item.path}？文件夹内的内容会一并删除。`
      : `确认删除文件 ${item.path}？`
  if (!window.confirm(message)) return

  await runOperation('delete', async () => {
    await deleteHdfsPath(item.path, item.type === 'DIRECTORY')
    return `已删除${targetType} ${item.name}`
  })
}

async function runOperation(
  operation: OperationKey,
  action: () => Promise<string>,
  refreshAfter = true,
): Promise<boolean> {
  busyOperation.value = operation
  notice.value = null
  try {
    const message = await action()
    notice.value = { type: 'success', title: '操作成功', message }
    if (refreshAfter) {
      await loadBrowser(currentPath.value)
    }
    return true
  } catch (error) {
    showError('操作失败', getErrorMessage(error))
    return false
  } finally {
    busyOperation.value = null
  }
}

function displayType(item: FileMetadata): string {
  if (item.type === 'DIRECTORY') {
    return '文件夹'
  }
  const extension = item.name.includes('.') ? item.name.split('.').pop()?.toUpperCase() : undefined
  return extension ? `${extension} 文件` : '文件'
}

function triggerBrowserDownload(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  link.click()
  URL.revokeObjectURL(url)
}

function normalizePath(value: string): string {
  const trimmed = value.trim() || '/'
  const normalized = trimmed.startsWith('/') ? trimmed : `/${trimmed}`
  return normalized.length > 1 ? normalized.replace(/\/+$/, '') : normalized
}

function normalizeEntryName(value: string): string {
  const name = value.trim()
  if (!name || name === '.' || name === '..' || name.includes('/') || name.includes('\\')) {
    return ''
  }
  return name
}

function joinPath(directory: string, name: string): string {
  return directory === '/' ? `/${name}` : `${directory}/${name}`
}

function isLogFile(path: string): boolean {
  return /\.(log|txt)$/i.test(path)
}

function showError(title: string, message: string): void {
  notice.value = { type: 'error', title, message }
}

onMounted(refreshBrowser)
</script>

<style scoped>
.file-ops-page {
  display: flex;
  flex-direction: column;
  gap: 22px;
}

.hero-panel {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 24px;
  overflow: hidden;
  position: relative;
  border: 1px solid #d5deeb;
  border-radius: 16px;
  padding: 28px;
  background:
    linear-gradient(135deg, rgb(30 64 175 / 10%), transparent 38%),
    radial-gradient(circle at top right, rgb(14 165 233 / 20%), transparent 36%), #ffffff;
  box-shadow: 0 18px 50px rgb(15 23 42 / 8%);
}

.eyebrow {
  display: inline-flex;
  margin-bottom: 10px;
  color: #1e40af;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 0.14em;
  text-transform: uppercase;
}

.hero-panel h1 {
  margin: 0;
  color: #0f172a;
  font-size: clamp(30px, 5vw, 46px);
  line-height: 1.08;
}

.hero-panel p {
  max-width: 720px;
  margin: 14px 0 0;
  color: #475569;
  font-size: 16px;
  line-height: 1.8;
}

.notice {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  border-radius: 10px;
  padding: 14px 16px;
  font-size: 14px;
  font-weight: 800;
}

.notice--success {
  border: 1px solid #bbf7d0;
  color: #166534;
  background: #f0fdf4;
}

.notice--error {
  border: 1px solid #fecaca;
  color: #991b1b;
  background: #fff7f7;
}

.file-manager {
  overflow: hidden;
  border: 1px solid #d5deeb;
  border-radius: 16px;
  background: #ffffff;
  box-shadow: 0 14px 42px rgb(15 23 42 / 7%);
}

.manager-toolbar {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  gap: 12px;
  align-items: center;
  border-bottom: 1px solid #e2e8f0;
  padding: 14px 16px;
  background: #f8fafc;
}

button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 42px;
  cursor: pointer;
  border: 1px solid #1d4ed8;
  border-radius: 9px;
  padding: 0 16px;
  color: #ffffff;
  background: #1d4ed8;
  font: inherit;
  font-weight: 900;
  text-decoration: none;
}

button:disabled {
  cursor: not-allowed;
  opacity: 0.62;
}

.ghost-button {
  color: #1d4ed8;
  background: #eff6ff;
}

.toolbar-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: flex-end;
}

.hidden-file-input {
  display: none;
}

.breadcrumb-bar {
  display: flex;
  min-height: 42px;
  align-items: center;
  gap: 6px;
  overflow-x: auto;
  border: 1px solid #cbd5e1;
  border-radius: 9px;
  padding: 0 10px;
  background: #ffffff;
}

.breadcrumb-item {
  min-height: 30px;
  border: 0;
  border-radius: 7px;
  padding: 0 8px;
  color: #1d4ed8;
  background: transparent;
  white-space: nowrap;
}

.breadcrumb-item:hover:not(:disabled),
.breadcrumb-item:focus-visible:not(:disabled) {
  background: #eff6ff;
}

.breadcrumb-item.active {
  color: #0f172a;
  background: #e2e8f0;
  cursor: default;
}

.breadcrumb-separator {
  color: #94a3b8;
  font-weight: 900;
}

.manager-statusbar {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  border-bottom: 1px solid #e2e8f0;
  padding: 10px 16px;
  color: #475569;
  background: #ffffff;
  font-size: 13px;
  font-weight: 800;
}

.drop-table-wrap {
  overflow-x: auto;
  position: relative;
  min-height: 430px;
  background: #ffffff;
}

.drop-table-wrap.is-loading .file-table {
  opacity: 0.42;
}

.file-table {
  width: 100%;
  border-collapse: collapse;
}

.file-table th,
.file-table td {
  border-bottom: 1px solid #e2e8f0;
  padding: 12px 16px;
  text-align: left;
  vertical-align: middle;
  white-space: nowrap;
}

.file-table th {
  color: #334155;
  background: #ffffff;
  font-size: 12px;
  font-weight: 900;
}

.file-table td {
  color: #0f172a;
  font-size: 14px;
}

.file-table tbody tr:hover td {
  background: #f8fafc;
}

.file-name-button {
  justify-content: flex-start;
  min-height: 34px;
  border: 0;
  padding: 0;
  color: #0f172a;
  background: transparent;
  font-weight: 800;
}

.file-name-button:hover,
.file-name-button:focus-visible {
  color: #1d4ed8;
}

.actions-cell {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}

.mini-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 30px;
  border: 1px solid #1d4ed8;
  border-radius: 9px;
  padding: 0 9px;
  color: #1d4ed8;
  background: #eff6ff;
  font-size: 12px;
  font-weight: 900;
  text-decoration: none;
}

.mini-button:hover,
.mini-button:focus-visible {
  color: #ffffff;
  background: #1d4ed8;
}

.file-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  color: #1d4ed8;
  font-weight: 900;
}

.file-table .empty-row {
  height: 220px;
  color: #64748b;
  text-align: center;
  vertical-align: middle;
  font-weight: 900;
}

.context-menu {
  position: fixed;
  z-index: 20;
  display: grid;
  min-width: 168px;
  overflow: hidden;
  border: 1px solid #cbd5e1;
  border-radius: 10px;
  padding: 6px;
  background: #ffffff;
  box-shadow: 0 18px 42px rgb(15 23 42 / 18%);
}

.context-menu button {
  justify-content: flex-start;
  min-height: 34px;
  border: 0;
  border-radius: 7px;
  padding: 0 10px;
  color: #0f172a;
  background: transparent;
  font-size: 13px;
}

.context-menu button:hover,
.context-menu button:focus-visible {
  color: #1d4ed8;
  background: #eff6ff;
}

.context-menu button.danger {
  color: #b91c1c;
}

.context-menu button.danger:hover,
.context-menu button.danger:focus-visible {
  color: #991b1b;
  background: #fff1f2;
}

.directory-loading {
  position: absolute;
  inset: 0;
  z-index: 2;
  display: grid;
  place-items: center;
  align-content: center;
  gap: 12px;
  color: #1d4ed8;
  background: rgb(255 255 255 / 76%);
  font-size: 14px;
  font-weight: 900;
  backdrop-filter: blur(2px);
}

.loading-spinner {
  width: 16px;
  height: 16px;
  border: 2px solid rgb(29 78 216 / 24%);
  border-top-color: currentcolor;
  border-radius: 999px;
  animation: loading-spin 0.8s linear infinite;
}

.loading-spinner--large {
  width: 34px;
  height: 34px;
  border-width: 3px;
}

@keyframes loading-spin {
  to {
    transform: rotate(360deg);
  }
}

@media (max-width: 980px) {
  .hero-panel,
  .manager-toolbar {
    grid-template-columns: 1fr;
  }

  .toolbar-actions {
    justify-content: flex-start;
  }
}

@media (max-width: 640px) {
  .hero-panel {
    padding: 18px;
  }
}
</style>
