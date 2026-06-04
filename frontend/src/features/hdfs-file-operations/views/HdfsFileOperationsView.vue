<template>
  <section class="file-ops-page">
    <div class="hero-panel">
      <div>
        <span class="eyebrow">HDFS File Operations</span>
        <h1>HDFS 文件操作演示台</h1>
        <p>
          通过 Hadoop 官方 Java FileSystem API
          完成目录创建、上传、下载、删除、重命名、移动、覆盖和追加写入。
        </p>
      </div>
      <div class="demo-card">
        <strong>推荐演示文件</strong>
        <code>C:\demo-data\server-audit.log</code>
        <span
          >Upload it to /course/logs/zookeeper/ and continue with rename, move, and delete
          examples.</span
        >
      </div>
    </div>

    <div v-if="notice" class="notice" :class="`notice--${notice.type}`">
      <strong>{{ notice.title }}</strong>
      <span>{{ notice.message }}</span>
    </div>

    <div class="operations-grid">
      <form class="operation-card operation-card--wide" @submit.prevent="handleUpload">
        <div class="card-heading">
          <span class="step">01</span>
          <div>
            <h2>上传文件</h2>
            <p>选择本地文件并写入指定 HDFS 目录。</p>
          </div>
        </div>
        <label>
          本地文件
          <input type="file" @change="onUploadFileChange" />
        </label>
        <label>
          HDFS 目标目录
          <input v-model="uploadForm.targetDirectory" placeholder="/course/logs/zookeeper" />
        </label>
        <label class="checkbox-row">
          <input v-model="uploadForm.overwrite" type="checkbox" />
          目标文件已存在时覆盖
        </label>
        <button :disabled="isBusy('upload')" type="submit">
          {{ isBusy('upload') ? '上传中...' : '上传到 HDFS' }}
        </button>
      </form>

      <form class="operation-card" @submit.prevent="handleMkdir">
        <div class="card-heading">
          <span class="step">02</span>
          <div>
            <h2>创建目录</h2>
            <p>调用 FileSystem#mkdirs。</p>
          </div>
        </div>
        <label>
          HDFS 目录
          <input v-model="mkdirPath" placeholder="/course/archive" />
        </label>
        <button :disabled="isBusy('mkdir')" type="submit">创建目录</button>
      </form>

      <form class="operation-card" @submit.prevent="handleDownload">
        <div class="card-heading">
          <span class="step">03</span>
          <div>
            <h2>下载文件</h2>
            <p>以流式响应下载 HDFS 文件。</p>
          </div>
        </div>
        <label>
          HDFS 文件路径
          <input v-model="downloadPath" placeholder="/course/logs/zookeeper/Zookeeper.log" />
        </label>
        <button :disabled="isBusy('download')" type="submit">下载文件</button>
      </form>

      <form class="operation-card" @submit.prevent="handleRename">
        <div class="card-heading">
          <span class="step">04</span>
          <div>
            <h2>重命名</h2>
            <p>同目录下修改文件或目录名称。</p>
          </div>
        </div>
        <label>
          原路径
          <input
            v-model="renameForm.sourcePath"
            placeholder="/course/logs/zookeeper/Zookeeper.log"
          />
        </label>
        <label>
          新名称
          <input v-model="renameForm.newName" placeholder="zookeeper-2015.log" />
        </label>
        <button :disabled="isBusy('rename')" type="submit">执行重命名</button>
      </form>

      <form class="operation-card" @submit.prevent="handleMove">
        <div class="card-heading">
          <span class="step">05</span>
          <div>
            <h2>移动路径</h2>
            <p>通过 FileSystem#rename 实现移动。</p>
          </div>
        </div>
        <label>
          原路径
          <input
            v-model="moveForm.sourcePath"
            placeholder="/course/logs/zookeeper/zookeeper-2015.log"
          />
        </label>
        <label>
          目标路径
          <input v-model="moveForm.targetPath" placeholder="/course/archive/zookeeper-2015.log" />
        </label>
        <button :disabled="isBusy('move')" type="submit">移动文件</button>
      </form>

      <form class="operation-card" @submit.prevent="handleOverwrite">
        <div class="card-heading">
          <span class="step">06</span>
          <div>
            <h2>覆盖写入</h2>
            <p>用新文件替换 HDFS 文件内容。</p>
          </div>
        </div>
        <label>
          新本地文件
          <input type="file" @change="onOverwriteFileChange" />
        </label>
        <label>
          HDFS 文件路径
          <input v-model="overwritePath" placeholder="/course/archive/zookeeper-2015.log" />
        </label>
        <button :disabled="isBusy('overwrite')" type="submit">覆盖文件</button>
      </form>

      <form class="operation-card" @submit.prevent="handleAppend">
        <div class="card-heading">
          <span class="step">07</span>
          <div>
            <h2>追加写入</h2>
            <p>演示 HDFS 逻辑修改方式。</p>
          </div>
        </div>
        <label>
          HDFS 文件路径
          <input v-model="appendForm.path" placeholder="/course/archive/zookeeper-2015.log" />
        </label>
        <label>
          追加内容
          <textarea v-model="appendForm.content" rows="4" placeholder="追加一行演示内容" />
        </label>
        <button :disabled="isBusy('append')" type="submit">追加内容</button>
      </form>

      <form class="operation-card operation-card--danger" @submit.prevent="handleDelete">
        <div class="card-heading">
          <span class="step">08</span>
          <div>
            <h2>删除路径</h2>
            <p>禁止删除根目录，目录递归删除需明确勾选。</p>
          </div>
        </div>
        <label>
          HDFS 路径
          <input v-model="deleteForm.path" placeholder="/course/archive/zookeeper-2015.log" />
        </label>
        <label class="checkbox-row">
          <input v-model="deleteForm.recursive" type="checkbox" />
          允许递归删除目录
        </label>
        <button :disabled="isBusy('delete')" type="submit">删除路径</button>
      </form>
    </div>

    <aside class="result-panel">
      <div>
        <span class="eyebrow">Latest Result</span>
        <h2>最近一次操作结果</h2>
      </div>
      <dl v-if="lastResult" class="result-list">
        <div>
          <dt>操作</dt>
          <dd>{{ lastResult.operation }}</dd>
        </div>
        <div>
          <dt>源路径</dt>
          <dd>{{ lastResult.sourcePath ?? '—' }}</dd>
        </div>
        <div>
          <dt>目标路径</dt>
          <dd>{{ lastResult.targetPath ?? '—' }}</dd>
        </div>
        <div>
          <dt>说明</dt>
          <dd>{{ lastResult.message }}</dd>
        </div>
        <div>
          <dt>时间</dt>
          <dd>{{ formatTime(lastResult.operatedAt) }}</dd>
        </div>
      </dl>
      <p v-else class="empty-result">执行任一操作后，这里会展示成功结果或错误提示。</p>
    </aside>
  </section>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { getErrorMessage } from '@/shared/api/request'
import {
  appendHdfsFile,
  deleteHdfsPath,
  downloadHdfsFile,
  mkdirHdfsDirectory,
  moveHdfsPath,
  overwriteHdfsFile,
  renameHdfsPath,
  uploadHdfsFile,
} from '@/features/hdfs-file-operations/api/fileOperationApi'
import type { FileOperationResult } from '@/features/hdfs-file-operations/types/fileOperation'

type OperationKey =
  | 'upload'
  | 'mkdir'
  | 'download'
  | 'delete'
  | 'rename'
  | 'move'
  | 'overwrite'
  | 'append'

interface NoticeState {
  type: 'success' | 'error'
  title: string
  message: string
}

const uploadFile = ref<File | null>(null)
const overwriteFile = ref<File | null>(null)
const busyOperation = ref<OperationKey | null>(null)
const notice = ref<NoticeState | null>(null)
const lastResult = ref<FileOperationResult | null>(null)

const uploadForm = reactive({
  targetDirectory: '/course/logs/zookeeper',
  overwrite: false,
})
const mkdirPath = ref('/course/archive')
const downloadPath = ref('/course/logs/zookeeper/Zookeeper.log')
const renameForm = reactive({
  sourcePath: '/course/logs/zookeeper/Zookeeper.log',
  newName: 'zookeeper-2015.log',
})
const moveForm = reactive({
  sourcePath: '/course/logs/zookeeper/zookeeper-2015.log',
  targetPath: '/course/archive/zookeeper-2015.log',
})
const overwritePath = ref('/course/archive/zookeeper-2015.log')
const appendForm = reactive({
  path: '/course/archive/zookeeper-2015.log',
  content: '\n# appended by HDFS Manager demo',
})
const deleteForm = reactive({
  path: '/course/archive/zookeeper-2015.log',
  recursive: false,
})

function isBusy(operation: OperationKey): boolean {
  return busyOperation.value === operation
}

function onUploadFileChange(event: Event): void {
  uploadFile.value = getSelectedFile(event)
}

function onOverwriteFileChange(event: Event): void {
  overwriteFile.value = getSelectedFile(event)
}

async function handleUpload(): Promise<void> {
  if (!uploadFile.value) {
    showError('请选择本地文件', '上传前需要先选择一个文件。')
    return
  }
  await runOperation('upload', () =>
    uploadHdfsFile(uploadFile.value as File, uploadForm.targetDirectory, uploadForm.overwrite),
  )
}

async function handleMkdir(): Promise<void> {
  await runOperation('mkdir', () => mkdirHdfsDirectory(mkdirPath.value))
}

async function handleDownload(): Promise<void> {
  await runDownload('download', async () => {
    const blob = await downloadHdfsFile(downloadPath.value)
    const fileName = downloadPath.value.split('/').filter(Boolean).pop() ?? 'hdfs-file'
    triggerBrowserDownload(blob, fileName)
    return `已开始下载 ${fileName}`
  })
}

async function handleDelete(): Promise<void> {
  const confirmed = window.confirm(`确认删除 HDFS 路径：${deleteForm.path}？`)
  if (!confirmed) {
    return
  }
  await runOperation('delete', () => deleteHdfsPath(deleteForm.path, deleteForm.recursive))
}

async function handleRename(): Promise<void> {
  await runOperation('rename', () => renameHdfsPath({ ...renameForm }))
}

async function handleMove(): Promise<void> {
  await runOperation('move', () => moveHdfsPath({ ...moveForm }))
}

async function handleOverwrite(): Promise<void> {
  if (!overwriteFile.value) {
    showError('请选择覆盖文件', '覆盖写入需要先选择一个本地文件。')
    return
  }
  await runOperation('overwrite', () =>
    overwriteHdfsFile(overwriteFile.value as File, overwritePath.value),
  )
}

async function handleAppend(): Promise<void> {
  await runOperation('append', () => appendHdfsFile({ ...appendForm }))
}

async function runOperation(
  operation: OperationKey,
  action: () => Promise<FileOperationResult>,
): Promise<void> {
  busyOperation.value = operation
  notice.value = null
  try {
    const result = await action()
    lastResult.value = result
    notice.value = {
      type: 'success',
      title: '操作成功',
      message: `${result.operation}：${result.message}`,
    }
  } catch (error) {
    showError('操作失败', getErrorMessage(error))
  } finally {
    busyOperation.value = null
  }
}

async function runDownload(operation: OperationKey, action: () => Promise<string>): Promise<void> {
  busyOperation.value = operation
  notice.value = null
  try {
    const message = await action()
    notice.value = { type: 'success', title: '下载成功', message }
  } catch (error) {
    showError('下载失败', getErrorMessage(error))
  } finally {
    busyOperation.value = null
  }
}

function showError(title: string, message: string): void {
  notice.value = { type: 'error', title, message }
}

function getSelectedFile(event: Event): File | null {
  const input = event.target as HTMLInputElement
  return input.files?.[0] ?? null
}

function triggerBrowserDownload(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  link.click()
  URL.revokeObjectURL(url)
}

function formatTime(value: string): string {
  return new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'medium',
  }).format(new Date(value))
}
</script>

<style scoped>
.file-ops-page {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.hero-panel {
  display: grid;
  grid-template-columns: minmax(0, 1.2fr) minmax(280px, 0.8fr);
  gap: 28px;
  overflow: hidden;
  position: relative;
  border: 1px solid #d5deeb;
  border-radius: 14px;
  padding: 30px;
  background:
    linear-gradient(135deg, rgb(30 64 175 / 10%), transparent 38%),
    radial-gradient(circle at top right, rgb(14 165 233 / 20%), transparent 36%), #ffffff;
  box-shadow: 0 18px 50px rgb(15 23 42 / 8%);
}

.hero-panel::after {
  position: absolute;
  right: -120px;
  bottom: -150px;
  width: 320px;
  height: 320px;
  border: 1px solid rgb(30 64 175 / 16%);
  border-radius: 999px;
  content: '';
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

.hero-panel h1,
.result-panel h2,
.operation-card h2 {
  margin: 0;
  color: #0f172a;
}

.hero-panel h1 {
  font-size: clamp(30px, 5vw, 48px);
  line-height: 1.05;
}

.hero-panel p {
  max-width: 680px;
  margin: 14px 0 0;
  color: #475569;
  font-size: 16px;
  line-height: 1.8;
}

.demo-card {
  z-index: 1;
  display: flex;
  flex-direction: column;
  gap: 10px;
  border: 1px solid #bfdbfe;
  border-radius: 12px;
  padding: 18px;
  background: rgb(255 255 255 / 76%);
  box-shadow: inset 0 1px 0 rgb(255 255 255 / 90%);
}

.demo-card strong {
  color: #172554;
}

.demo-card code {
  overflow-wrap: anywhere;
  border: 1px solid #dbeafe;
  border-radius: 8px;
  padding: 10px;
  color: #1e3a8a;
  background: #eff6ff;
  font-size: 12px;
}

.demo-card span {
  color: #64748b;
  font-size: 13px;
  line-height: 1.6;
}

.notice {
  display: flex;
  gap: 10px;
  align-items: center;
  border-radius: 10px;
  padding: 14px 16px;
  font-size: 14px;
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

.operations-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.operation-card,
.result-panel {
  border: 1px solid #d5deeb;
  border-radius: 12px;
  padding: 20px;
  background: #ffffff;
  box-shadow: 0 12px 34px rgb(15 23 42 / 6%);
}

.operation-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.operation-card--wide {
  grid-row: span 2;
}

.operation-card--danger {
  border-color: #fecaca;
}

.card-heading {
  display: flex;
  gap: 14px;
  align-items: flex-start;
}

.step {
  display: inline-grid;
  flex: 0 0 auto;
  width: 36px;
  height: 36px;
  place-items: center;
  border-radius: 10px;
  color: #ffffff;
  background: #1e40af;
  font-weight: 900;
}

.operation-card h2 {
  font-size: 20px;
}

.operation-card p {
  margin: 5px 0 0;
  color: #64748b;
  font-size: 13px;
}

label {
  display: flex;
  flex-direction: column;
  gap: 7px;
  color: #334155;
  font-size: 13px;
  font-weight: 800;
}

input,
textarea {
  width: 100%;
  box-sizing: border-box;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  padding: 11px 12px;
  color: #0f172a;
  background: #f8fafc;
  font: inherit;
  font-weight: 700;
  outline: none;
  transition:
    border-color 180ms ease,
    box-shadow 180ms ease,
    background-color 180ms ease;
}

input:focus,
textarea:focus {
  border-color: #1e40af;
  background: #ffffff;
  box-shadow: 0 0 0 3px rgb(30 64 175 / 14%);
}

textarea {
  min-height: 108px;
  resize: vertical;
}

.checkbox-row {
  align-items: center;
  flex-direction: row;
  gap: 9px;
}

.checkbox-row input {
  width: 16px;
  height: 16px;
}

button {
  min-height: 42px;
  cursor: pointer;
  border: 1px solid #1e40af;
  border-radius: 8px;
  padding: 0 18px;
  color: #ffffff;
  background: #1e40af;
  font-weight: 900;
  transition:
    transform 180ms ease,
    background-color 180ms ease,
    opacity 180ms ease;
}

button:hover:not(:disabled) {
  background: #172554;
  transform: translateY(-1px);
}

button:disabled {
  cursor: not-allowed;
  opacity: 0.62;
}

.operation-card--danger button {
  border-color: #b91c1c;
  background: #b91c1c;
}

.result-panel {
  display: grid;
  grid-template-columns: minmax(220px, 0.5fr) minmax(0, 1fr);
  gap: 20px;
}

.result-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin: 0;
}

.result-list div {
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  padding: 12px;
  background: #f8fafc;
}

.result-list dt {
  margin-bottom: 6px;
  color: #64748b;
  font-size: 12px;
  font-weight: 900;
}

.result-list dd {
  margin: 0;
  overflow-wrap: anywhere;
  color: #0f172a;
  font-weight: 800;
}

.empty-result {
  margin: 0;
  color: #64748b;
  line-height: 1.7;
}

@media (max-width: 980px) {
  .hero-panel,
  .operations-grid,
  .result-panel {
    grid-template-columns: 1fr;
  }

  .operation-card--wide {
    grid-row: auto;
  }
}

@media (max-width: 640px) {
  .hero-panel,
  .operation-card,
  .result-panel {
    padding: 16px;
  }

  .result-list {
    grid-template-columns: 1fr;
  }
}
</style>
