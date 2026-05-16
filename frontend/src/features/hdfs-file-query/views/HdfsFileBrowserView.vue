<template>
  <section class="query-page">
    <div class="query-hero">
      <div>
        <span class="eyebrow">C 组 · HDFS File Browser</span>
        <h1>HDFS 文件查询展示台</h1>
        <p>只做轻量元数据浏览：一级目录列表、文件详情和 ContentSummary，不在页面加载时触发深度递归扫描。</p>
      </div>
      <div class="principle-card">
        <strong>查询边界</strong>
        <span>Block 与目录统计均按需触发，避免把 NameNode 当实时分析数据库。</span>
      </div>
    </div>

    <div class="toolbar-card">
      <label>
        HDFS 路径
        <input v-model="pathInput" placeholder="/course/logs" @keyup.enter="loadBrowser" />
      </label>
      <button :disabled="loading" @click="loadBrowser">{{ loading ? '查询中...' : '刷新列表' }}</button>
      <RouterLink class="ghost-button" :to="`/files/analysis?path=${encodeURIComponent(currentPath)}`">目录统计分析</RouterLink>
    </div>

    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>

    <div class="summary-grid">
      <article class="metric-card">
        <span>汇总大小</span>
        <strong>{{ summary ? formatBytes(summary.totalSizeBytes) : '-' }}</strong>
      </article>
      <article class="metric-card">
        <span>文件数</span>
        <strong>{{ summary?.fileCount ?? '-' }}</strong>
      </article>
      <article class="metric-card">
        <span>目录数</span>
        <strong>{{ summary?.directoryCount ?? '-' }}</strong>
      </article>
      <article class="metric-card">
        <span>副本空间</span>
        <strong>{{ summary ? formatBytes(summary.spaceConsumedBytes) : '-' }}</strong>
      </article>
    </div>

    <div class="browser-grid">
      <section class="panel">
        <div class="panel-heading">
          <h2>一级目录列表</h2>
          <span>{{ files.length }} 项</span>
        </div>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>名称</th>
                <th>类型</th>
                <th>大小</th>
                <th>权限</th>
                <th>修改时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in files" :key="item.path" :class="{ selected: detail?.path === item.path }">
                <td>
                  <button class="link-button" @click="selectItem(item)">{{ item.name }}</button>
                </td>
                <td><span class="type-pill">{{ item.type === 'DIRECTORY' ? '目录' : '文件' }}</span></td>
                <td>{{ item.type === 'FILE' && item.sizeBytes !== null ? formatBytes(item.sizeBytes) : '-' }}</td>
                <td>{{ item.permission ?? '-' }}</td>
                <td>{{ item.modificationTime ? formatDateTime(item.modificationTime) : '-' }}</td>
                <td class="actions-cell">
                  <button v-if="item.type === 'DIRECTORY'" class="mini-button" @click="enterDirectory(item.path)">进入</button>
                  <a v-if="item.type === 'FILE'" class="mini-button" :href="downloadUrl(item.path)">下载</a>
                  <RouterLink v-if="item.type === 'FILE'" class="mini-button" :to="`/files/block?path=${encodeURIComponent(item.path)}`">Block</RouterLink>
                  <RouterLink v-if="item.type === 'FILE' && isLogFile(item.path)" class="mini-button" :to="`/log-analysis?path=${encodeURIComponent(item.path)}`">日志</RouterLink>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <aside class="panel detail-panel">
        <div class="panel-heading">
          <h2>文件详情</h2>
          <span>点击列表项加载</span>
        </div>
        <p v-if="!detail" class="empty-state">请选择一个文件或目录查看基础元信息，Block 信息不会在这里自动查询。</p>
        <dl v-else class="detail-list">
          <div><dt>路径</dt><dd>{{ detail.path }}</dd></div>
          <div><dt>类型</dt><dd>{{ detail.type }}</dd></div>
          <div><dt>大小</dt><dd>{{ detail.sizeBytes !== null ? formatBytes(detail.sizeBytes) : '-' }}</dd></div>
          <div><dt>副本数</dt><dd>{{ detail.replication ?? '-' }}</dd></div>
          <div><dt>Block Size</dt><dd>{{ detail.blockSize ? formatBytes(detail.blockSize) : '-' }}</dd></div>
          <div><dt>Owner / Group</dt><dd>{{ detail.owner ?? '-' }} / {{ detail.group ?? '-' }}</dd></div>
          <div><dt>Access Time</dt><dd>{{ detail.accessTime ? formatDateTime(detail.accessTime) : '可能未开启访问时间更新' }}</dd></div>
        </dl>
      </aside>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { getDirectorySummary, getFileDetail, listFiles } from '@/features/hdfs-file-query/api/fileQueryApi'
import type { DirectorySummary, FileMetadata } from '@/features/hdfs-file-query/types/fileQuery'
import { getErrorMessage } from '@/shared/api/request'
import { formatBytes, formatDateTime } from '@/shared/utils/storageFormat'

const pathInput = ref('/course/logs')
const currentPath = ref(pathInput.value)
const files = ref<FileMetadata[]>([])
const summary = ref<DirectorySummary | null>(null)
const detail = ref<FileMetadata | null>(null)
const loading = ref(false)
const errorMessage = ref('')

async function loadBrowser() {
  loading.value = true
  errorMessage.value = ''
  currentPath.value = normalizePath(pathInput.value)
  detail.value = null
  try {
    const [listResult, summaryResult] = await Promise.all([
      listFiles(currentPath.value),
      getDirectorySummary(currentPath.value),
    ])
    files.value = listResult
    summary.value = summaryResult
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function selectItem(item: FileMetadata) {
  errorMessage.value = ''
  try {
    detail.value = await getFileDetail(item.path)
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  }
}

function enterDirectory(path: string) {
  pathInput.value = path
  void loadBrowser()
}

function normalizePath(value: string) {
  const trimmed = value.trim() || '/'
  return trimmed.startsWith('/') ? trimmed : `/${trimmed}`
}

function isLogFile(path: string) {
  return /\.(log|txt)$/i.test(path)
}

function downloadUrl(path: string) {
  return `/api/files/download?path=${encodeURIComponent(path)}`
}

onMounted(loadBrowser)
</script>

<style scoped src="./file-query.css"></style>
