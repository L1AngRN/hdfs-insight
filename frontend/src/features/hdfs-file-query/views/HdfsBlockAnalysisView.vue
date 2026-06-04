<template>
  <section class="query-page">
    <div class="query-hero">
      <div>
        <span class="eyebrow">Block Analysis</span>
        <h1>单文件 Block 分布分析</h1>
        <p>
          仅在用户进入该页后按需查询单个文件的 BlockLocation，展示 Block 到 DataNode
          的真实落点关系。
        </p>
      </div>
      <div class="principle-card">
        <strong>展示语义</strong>
        <span>这里不是目录负载均衡统计，而是单文件每个 Block 副本所在 DataNode 的拓扑矩阵。</span>
      </div>
    </div>

    <div class="toolbar-card block-toolbar">
      <label>
        文件路径
        <input
          v-model="pathInput"
          placeholder="/course/logs/Zookeeper.log"
          @keyup.enter="loadBlocks"
        />
      </label>
      <button :disabled="loading" @click="loadBlocks">
        {{ loading ? '分析中...' : '查看 Block 分布' }}
      </button>
      <RouterLink class="ghost-button" :to="buildMetadataHistoryRoute('file', normalizePath(pathInput))">
        文件历史趋势
      </RouterLink>
      <RouterLink class="ghost-button" to="/files">返回文件浏览</RouterLink>
    </div>

    <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>

    <div v-if="analysis" class="summary-grid">
      <article class="metric-card">
        <span>文件大小</span><strong>{{ formatBytes(analysis.fileSizeBytes) }}</strong>
      </article>
      <article class="metric-card">
        <span>Block Size</span><strong>{{ formatBytes(analysis.blockSizeBytes) }}</strong>
      </article>
      <article class="metric-card">
        <span>Block 数</span><strong>{{ analysis.blockCount }}</strong>
      </article>
      <article class="metric-card">
        <span>副本数</span><strong>{{ analysis.replication }}</strong>
      </article>
    </div>

    <p v-if="analysis && analysis.blockCount === 0" class="notice notice--warn">
      该文件为空，暂无 Block 分布。
    </p>

    <div v-if="analysis && analysis.blockCount > 0" class="analysis-grid">
      <section class="panel">
        <div class="panel-heading">
          <h2>Block 到 DataNode 矩阵</h2>
          <span>{{ analysis.nodes.length }} 个节点</span>
        </div>
        <div class="block-matrix">
          <article v-for="block in analysis.blocks" :key="block.index" class="block-card">
            <div>
              <strong>Block {{ block.index }}</strong>
              <span>offset {{ block.offset }} · {{ formatBytes(block.length) }}</span>
            </div>
            <ul>
              <li v-for="host in block.hosts" :key="`${block.index}-${host}`">{{ host }}</li>
            </ul>
          </article>
        </div>
      </section>

      <aside class="panel">
        <div class="panel-heading">
          <h2>DataNode 边界</h2>
          <span>去重自 hosts</span>
        </div>
        <div class="node-cloud">
          <span v-for="node in analysis.nodes" :key="node">{{ node }}</span>
        </div>
        <dl class="key-value-list">
          <div>
            <dt>文件路径</dt>
            <dd>{{ analysis.path }}</dd>
          </div>
          <div>
            <dt>说明</dt>
            <dd>每个 Block 的 hosts 表示物理副本所在 DataNode。</dd>
          </div>
        </dl>
      </aside>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getFileBlocks } from '@/features/hdfs-file-query/api/fileQueryApi'
import type { FileBlockAnalysis } from '@/features/hdfs-file-query/types/fileQuery'
import { buildMetadataHistoryRoute } from '@/features/metadata-history/utils/metadataHistoryRoute'
import { getErrorMessage } from '@/shared/api/request'
import { formatBytes } from '@/shared/utils/storageFormat'

const route = useRoute()
const pathInput = ref((route.query.path as string | undefined) ?? '/course/logs/Zookeeper.log')
const analysis = ref<FileBlockAnalysis | null>(null)
const loading = ref(false)
const errorMessage = ref('')

async function loadBlocks() {
  loading.value = true
  errorMessage.value = ''
  analysis.value = null
  try {
    analysis.value = await getFileBlocks(normalizePath(pathInput.value))
  } catch (error) {
    errorMessage.value = getErrorMessage(error)
  } finally {
    loading.value = false
  }
}

function normalizePath(value: string) {
  const trimmed = value.trim() || '/'
  return trimmed.startsWith('/') ? trimmed : `/${trimmed}`
}

onMounted(loadBlocks)
</script>

<style scoped src="./file-query.css"></style>
<style scoped>
.block-toolbar {
  grid-template-columns: minmax(0, 1fr) auto auto auto;
}

.block-matrix {
  display: grid;
  gap: 12px;
}
.block-card {
  display: grid;
  grid-template-columns: minmax(160px, 0.35fr) minmax(0, 1fr);
  gap: 14px;
  border: 1px solid #dbeafe;
  border-radius: 12px;
  padding: 14px;
  background: linear-gradient(90deg, #eff6ff, #ffffff);
}
.block-card strong,
.block-card span {
  display: block;
}
.block-card span {
  margin-top: 4px;
  color: #64748b;
  font-size: 12px;
}
.block-card ul,
.node-cloud {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.block-card li,
.node-cloud span {
  border: 1px solid #bae6fd;
  border-radius: 999px;
  padding: 7px 10px;
  color: #075985;
  background: #ecfeff;
  font-size: 12px;
  font-weight: 900;
}
</style>
