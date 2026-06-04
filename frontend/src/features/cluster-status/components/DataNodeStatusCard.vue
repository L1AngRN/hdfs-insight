<template>
  <article class="node-card" :class="{ 'node-card--dead': node.status !== 'LIVE' }">
    <div class="node-header">
      <div class="node-title">
        <div>
          <h3>{{ node.hostName || node.name }}</h3>
          <p>{{ node.name }}</p>
        </div>
      </div>
      <span class="status-badge" :class="statusClass">{{ node.status }}</span>
    </div>

    <div class="progress-block" :aria-label="`HDFS 已用 ${formatPercent(node.usedPercent)}`">
      <div class="progress-meta">
        <span>HDFS 已用率</span>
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
      <div class="metric-card metric-card--capacity">
        <dt>总容量</dt>
        <dd>{{ formatBytes(node.capacityBytes) }}</dd>
      </div>
      <div class="metric-card metric-card--hdfs">
        <dt>HDFS 已用</dt>
        <dd>{{ formatBytes(node.dfsUsedBytes) }}</dd>
      </div>
      <div class="metric-card metric-card--other">
        <dt>其他磁盘占用</dt>
        <dd>{{ formatBytes(node.nonDfsUsedBytes) }}</dd>
      </div>
      <div class="metric-card metric-card--remaining">
        <dt>剩余</dt>
        <dd>{{ formatBytes(node.remainingBytes) }}</dd>
      </div>
    </dl>

    <dl class="node-footnote">
      <div>
        <dt>角色</dt>
        <dd>DataNode</dd>
      </div>
      <div>
        <dt>网络位置</dt>
        <dd>{{ node.networkLocation || '-' }}</dd>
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
  padding: 20px;
  border: 1px solid #d5deeb;
  border-radius: 8px;
  background: #ffffff;
  box-shadow: 0 10px 28px rgb(15 23 42 / 5%);
}

.node-card--dead {
  border-color: #f3b5b5;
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

h3,
p,
dl {
  margin: 0;
}

h3 {
  overflow-wrap: anywhere;
  color: #0f172a;
  font-size: 17px;
  line-height: 1.25;
}

.node-header p {
  margin-top: 6px;
  overflow-wrap: anywhere;
  color: #51657d;
  font-size: 13px;
  line-height: 1.45;
}

.status-badge {
  flex: 0 0 auto;
  min-height: 30px;
  display: inline-flex;
  align-items: center;
  border: 1px solid currentColor;
  border-radius: 5px;
  padding: 0 10px;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 0.04em;
}

.status-badge--live {
  color: #166534;
  background: #f0fdf4;
}

.status-badge--dead {
  color: #991b1b;
  background: #fff1f2;
}

.progress-block {
  margin: 20px 0;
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
  height: 10px;
  overflow: hidden;
  border: 1px solid #d5deeb;
  border-radius: 4px;
  background: #eef3f8;
}

.progress-value {
  height: 100%;
  background: #2563eb;
}

.node-card--dead .progress-value {
  background: #dc2626;
}

.node-metrics {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.metric-card {
  min-width: 0;
  padding: 13px;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  background: #f8fafc;
}

.node-footnote {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 18px;
  margin: 14px 0 0;
  border-top: 1px solid #e2e8f0;
  padding-top: 12px;
  color: #51657d;
}

.node-footnote div {
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
}

dt {
  color: #51657d;
  font-size: 12px;
  font-weight: 700;
}

dd {
  margin: 6px 0 0;
  overflow-wrap: anywhere;
  color: #0f172a;
  font-weight: 800;
}

.node-footnote dd {
  margin: 0;
  color: #334155;
  font-size: 13px;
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
