<template>
  <Teleport to="body">
    <div v-if="open" class="block-dialog-backdrop" role="presentation" @click.self="emit('close')">
      <section
        class="block-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="block-dialog-title"
      >
        <header class="block-dialog__header">
          <div>
            <span class="eyebrow">Block Distribution</span>
            <h2 id="block-dialog-title">单文件 Block 分布</h2>
            <p>{{ normalizedPath }}</p>
          </div>
          <button class="ghost-button" @click="emit('close')">关闭</button>
        </header>

        <div class="block-dialog__body">
          <p class="block-dialog__intro">
            展示当前文件每个 Block 副本所在的 DataNode，节点名称来自 HDFS 返回的真实 hosts。
          </p>

          <p v-if="loading" class="notice notice--warn">正在读取 BlockLocation，请稍候…</p>
          <p v-if="errorMessage" class="notice notice--error">{{ errorMessage }}</p>

          <div v-if="analysis" class="summary-grid block-dialog__summary">
            <article class="metric-card">
              <span>文件大小</span><strong>{{ formatBytes(analysis.fileSizeBytes) }}</strong>
            </article>
            <article class="metric-card">
              <span>Block Size</span><strong>{{ formatBytes(analysis.blockSizeBytes) }}</strong>
            </article>
            <article class="metric-card">
              <span>Block 数</span><strong>{{ analysis.blockCount }}</strong>
            </article>
            <article class="metric-card replication-card">
              <span>副本数</span><strong>{{ analysis.replication }}</strong>
              <div v-if="analysis.blockCount > 0" class="replica-locations">
                <div v-for="block in analysis.blocks" :key="block.index" class="replica-location-row">
                  <div>
                    <b>Block {{ block.index }}</b>
                    <small>offset {{ block.offset }} · {{ formatBytes(block.length) }}</small>
                  </div>
                  <ul>
                    <li v-for="host in block.hosts" :key="`${block.index}-${host}`">{{ host }}</li>
                  </ul>
                </div>
              </div>
            </article>
          </div>

          <p v-if="analysis && analysis.blockCount === 0" class="notice notice--warn">
            该文件为空，暂无 Block 分布。
          </p>
        </div>
      </section>
    </div>
  </Teleport>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { getFileBlocks } from '@/features/hdfs-file-query/api/fileQueryApi'
import type { FileBlockAnalysis } from '@/features/hdfs-file-query/types/fileQuery'
import { getErrorMessage } from '@/shared/api/request'
import { formatBytes } from '@/shared/utils/storageFormat'

const props = defineProps<{
  open: boolean
  path: string
}>()

const emit = defineEmits<{
  close: []
}>()

const analysis = ref<FileBlockAnalysis | null>(null)
const loading = ref(false)
const errorMessage = ref('')
const activeRequestKey = ref('')

const normalizedPath = computed(() => normalizePath(props.path))

watch(
  () => [props.open, props.path] as const,
  ([open]) => {
    if (!open) {
      resetDialog()
      return
    }
    void loadBlocks()
  },
  { immediate: true },
)

async function loadBlocks(): Promise<void> {
  const path = normalizedPath.value
  if (!path || path === '/') {
    analysis.value = null
    errorMessage.value = '请选择一个 HDFS 文件'
    return
  }

  const requestKey = path
  activeRequestKey.value = requestKey
  loading.value = true
  errorMessage.value = ''
  analysis.value = null
  try {
    const data = await getFileBlocks(path)
    if (activeRequestKey.value === requestKey) {
      analysis.value = data
    }
  } catch (error) {
    if (activeRequestKey.value === requestKey) {
      errorMessage.value = getErrorMessage(error)
    }
  } finally {
    if (activeRequestKey.value === requestKey) {
      loading.value = false
    }
  }
}

function resetDialog(): void {
  activeRequestKey.value = ''
  loading.value = false
  errorMessage.value = ''
  analysis.value = null
}

function normalizePath(value: string): string {
  const trimmed = value.trim() || '/'
  const normalized = trimmed.startsWith('/') ? trimmed : `/${trimmed}`
  return normalized.length > 1 ? normalized.replace(/\/+$/, '') : normalized
}
</script>

<style scoped src="@/features/hdfs-file-query/views/file-query.css"></style>
<style scoped>
.block-dialog-backdrop {
  position: fixed;
  z-index: 50;
  inset: 0;
  display: grid;
  place-items: center;
  padding: 24px;
  background: rgb(15 23 42 / 46%);
}

.block-dialog {
  display: grid;
  grid-template-rows: auto minmax(0, 1fr);
  width: min(1080px, 100%);
  max-height: min(860px, calc(100vh - 48px));
  overflow: hidden;
  border-radius: 18px;
  background: #ffffff;
  box-shadow: 0 24px 80px rgb(15 23 42 / 30%);
}

.block-dialog__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  border-bottom: 1px solid #e2e8f0;
  padding: 20px 22px;
  background: #f8fafc;
}

.block-dialog__header h2 {
  margin: 8px 0 6px;
  color: #0f172a;
  font-size: 24px;
}

.block-dialog__header p,
.block-dialog__intro {
  margin: 0;
  color: #64748b;
  line-height: 1.6;
  overflow-wrap: anywhere;
  font-weight: 800;
}

.block-dialog__body {
  display: grid;
  gap: 16px;
  overflow: auto;
  padding: 18px 22px 22px;
}

.block-dialog__summary {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.replication-card {
  grid-column: 1 / -1;
  display: grid;
  grid-template-columns: minmax(120px, 0.18fr) minmax(0, 1fr);
  gap: 12px 18px;
  align-items: start;
}

.replication-card > span,
.replication-card > strong {
  grid-column: 1;
}

.replica-locations {
  grid-column: 2;
  grid-row: 1 / span 2;
  display: grid;
  gap: 10px;
  margin-top: 0;
}

.replica-location-row {
  display: grid;
  grid-template-columns: minmax(140px, 0.28fr) minmax(0, 1fr);
  gap: 12px;
  align-items: center;
  border: 1px solid #dbeafe;
  border-radius: 12px;
  padding: 12px;
  background: linear-gradient(90deg, #eff6ff, #ffffff);
}

.replica-location-row b,
.replica-location-row small {
  display: block;
}

.replica-location-row b {
  color: #0f172a;
  font-size: 13px;
}

.replica-location-row small {
  margin-top: 4px;
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
}

.replica-location-row ul {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.replica-location-row li {
  border: 1px solid #bae6fd;
  border-radius: 999px;
  padding: 7px 10px;
  color: #075985;
  background: #ecfeff;
  font-size: 12px;
  font-weight: 900;
}

@media (max-width: 980px) {
  .block-dialog-backdrop {
    padding: 12px;
  }

  .block-dialog__header,
  .block-dialog__summary,
  .replication-card,
  .replica-location-row {
    display: grid;
    grid-template-columns: 1fr;
  }

  .replication-card > span,
  .replication-card > strong,
  .replica-locations {
    grid-column: 1;
    grid-row: auto;
  }
}
</style>
