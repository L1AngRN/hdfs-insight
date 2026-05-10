<template>
  <article class="node-card" :class="{ 'node-card--dead': node.status !== 'LIVE' }">
    <div class="node-header">
      <div class="node-title">
        <span class="node-mark" aria-hidden="true"></span>
        <div>
          <h3>{{ node.hostName || node.name }}</h3>
          <p>{{ node.name }} · {{ node.networkLocation }}</p>
        </div>
      </div>
      <span class="status-badge" :class="statusClass">{{ node.status }}</span>
    </div>

    <div class="progress-block" :aria-label="`DFS 已用 ${formatPercent(node.usedPercent)}`">
      <div class="progress-meta">
        <span>DFS 已用率</span>
        <strong>{{ formatPercent(node.usedPercent) }}</strong>
      </div>
      <div
        class="progress-track"
        role="progressbar"
        :aria-valuenow="node.usedPercent"
        aria-valuemin="0"
        aria-valuemax="100"
      >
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
import type { DataNodeInfo } from '@/features/cluster-status/types/cluster'
import { formatBytes, formatDateTime, formatPercent } from '@/shared/utils/storageFormat'

const props = defineProps<{
  node: DataNodeInfo
}>()

const progressWidth = computed(() => `${Math.min(Math.max(props.node.usedPercent, 0), 100)}%`)
const statusClass = computed(() =>
  props.node.status === 'LIVE' ? 'status-badge--live' : 'status-badge--dead',
)
</script>

<style scoped>
.node-card {
  padding: 22px;
  border: 1px solid rgb(147 197 253 / 46%);
  border-radius: 24px;
  background: rgb(255 255 255 / 94%);
  box-shadow: 0 18px 48px rgb(15 23 42 / 8%);
}

.node-card--dead {
  border-color: rgb(252 165 165 / 64%);
}

.node-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.node-title {
  display: flex;
  min-width: 0;
  gap: 12px;
}

.node-mark {
  flex: 0 0 auto;
  width: 42px;
  height: 42px;
  border-radius: 14px;
  background: linear-gradient(135deg, #1d4ed8, #60a5fa), #2563eb;
  box-shadow: 0 10px 24px rgb(37 99 235 / 20%);
}

.node-card--dead .node-mark {
  background: linear-gradient(135deg, #991b1b, #f87171);
}

h3,
p,
dl {
  margin: 0;
}

h3 {
  overflow-wrap: anywhere;
  color: #0f172a;
  font-size: 18px;
  line-height: 1.25;
}

.node-header p {
  margin-top: 6px;
  overflow-wrap: anywhere;
  color: #64748b;
  font-size: 13px;
  line-height: 1.45;
}

.status-badge {
  flex: 0 0 auto;
  min-height: 32px;
  display: inline-flex;
  align-items: center;
  border-radius: 999px;
  padding: 0 12px;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 0.04em;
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
  margin: 22px 0;
}

.progress-meta {
  display: flex;
  justify-content: space-between;
  margin-bottom: 10px;
  color: #334155;
  font-size: 13px;
}

.progress-meta strong {
  color: #0f172a;
}

.progress-track {
  height: 12px;
  overflow: hidden;
  border-radius: 999px;
  background: #e2e8f0;
}

.progress-value {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #1d4ed8, #38bdf8);
}

.node-card--dead .progress-value {
  background: linear-gradient(90deg, #dc2626, #f97316);
}

.node-metrics {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.node-metrics div {
  min-width: 0;
  padding: 14px;
  border: 1px solid rgb(226 232 240 / 80%);
  border-radius: 16px;
  background: #f8fafc;
}

dt {
  color: #64748b;
  font-size: 12px;
  font-weight: 700;
}

dd {
  margin: 6px 0 0;
  overflow-wrap: anywhere;
  color: #0f172a;
  font-weight: 800;
}

@media (max-width: 560px) {
  .node-header {
    flex-direction: column;
  }

  .node-metrics {
    grid-template-columns: 1fr;
  }
}
</style>
