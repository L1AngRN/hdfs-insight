<template>
  <article class="node-card" :class="{ 'node-card--dead': node.status !== 'LIVE' }">
    <div class="node-header">
      <div>
        <h3>{{ node.hostName || node.name }}</h3>
        <p>{{ node.name }} · {{ node.networkLocation }}</p>
      </div>
      <span class="status-badge" :class="statusClass">{{ node.status }}</span>
    </div>

    <div class="progress-block">
      <div class="progress-meta">
        <span>DFS 已用</span>
        <strong>{{ formatPercent(node.usedPercent) }}</strong>
      </div>
      <div class="progress-track" aria-hidden="true">
        <div class="progress-value" :style="{ width: progressWidth }"></div>
      </div>
    </div>

    <dl class="node-metrics">
      <div>
        <dt>总容量</dt>
        <dd>{{ formatBytes(node.capacityBytes) }}</dd>
      </div>
      <div>
        <dt>DFS 已用</dt>
        <dd>{{ formatBytes(node.dfsUsedBytes) }}</dd>
      </div>
      <div>
        <dt>非 DFS 已用</dt>
        <dd>{{ formatBytes(node.nonDfsUsedBytes) }}</dd>
      </div>
      <div>
        <dt>剩余</dt>
        <dd>{{ formatBytes(node.remainingBytes) }}</dd>
      </div>
      <div>
        <dt>连接数</dt>
        <dd>{{ node.xceiverCount }}</dd>
      </div>
      <div>
        <dt>最后更新</dt>
        <dd>{{ formatDateTime(node.lastUpdate) }}</dd>
      </div>
    </dl>
  </article>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { DataNodeInfo } from '@/types/cluster'
import { formatBytes, formatDateTime, formatPercent } from '@/utils/storageFormat'

const props = defineProps<{
  node: DataNodeInfo
}>()

const progressWidth = computed(() => `${Math.min(Math.max(props.node.usedPercent, 0), 100)}%`)
const statusClass = computed(() => (props.node.status === 'LIVE' ? 'status-badge--live' : 'status-badge--dead'))
</script>

<style scoped>
.node-card {
  padding: 20px;
  border: 1px solid #dbeafe;
  border-radius: 20px;
  background: #ffffff;
  box-shadow: 0 14px 35px rgb(15 23 42 / 8%);
}

.node-card--dead {
  border-color: #fecaca;
}

.node-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

h3,
p,
dl {
  margin: 0;
}

h3 {
  color: #0f172a;
  font-size: 20px;
}

.node-header p {
  margin-top: 6px;
  color: #64748b;
  font-size: 13px;
}

.status-badge {
  padding: 6px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 800;
}

.status-badge--live {
  color: #166534;
  background: #dcfce7;
}

.status-badge--dead {
  color: #991b1b;
  background: #fee2e2;
}

.progress-block {
  margin: 20px 0;
}

.progress-meta {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
  color: #334155;
}

.progress-track {
  height: 10px;
  overflow: hidden;
  border-radius: 999px;
  background: #e2e8f0;
}

.progress-value {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #2563eb, #22c55e);
}

.node-metrics {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.node-metrics div {
  padding: 12px;
  border-radius: 14px;
  background: #f8fafc;
}

dt {
  color: #64748b;
  font-size: 12px;
}

dd {
  margin: 5px 0 0;
  color: #0f172a;
  font-weight: 700;
}
</style>
