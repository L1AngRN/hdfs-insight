<template>
  <section class="cluster-page">
    <div class="page-heading">
      <div>
        <p class="eyebrow">Cluster Status</p>
        <h2>HDFS 集群状态</h2>
        <p>通过 Hadoop Java API 获取 NameNode、容量和 DataNode 状态。</p>
      </div>
      <button type="button" :disabled="clusterStore.loading" @click="clusterStore.refresh">
        {{ clusterStore.loading ? '刷新中...' : '刷新状态' }}
      </button>
    </div>

    <div v-if="clusterStore.loading && !clusterStore.status" class="state-panel">正在加载 HDFS 集群状态...</div>

    <div v-else-if="clusterStore.error" class="state-panel state-panel--error">
      <strong>无法获取 HDFS 集群状态</strong>
      <p>{{ clusterStore.error }}</p>
      <button type="button" @click="clusterStore.refresh">重试</button>
    </div>

    <template v-else-if="clusterStore.status">
      <div class="meta-bar">
        <span>NameNode：{{ clusterStore.status.nameNodeUri }}</span>
        <span>访问用户：{{ clusterStore.status.user }}</span>
        <span>采集时间：{{ formatDateTime(clusterStore.status.collectedAt) }}</span>
      </div>

      <div class="summary-grid">
        <SummaryStatisticCard title="总容量" :value="formatBytes(clusterStore.status.storage.capacityBytes)" />
        <SummaryStatisticCard title="DFS 已用" :value="formatBytes(clusterStore.status.storage.usedBytes)" :subtitle="formatPercent(clusterStore.status.storage.usedPercent)" />
        <SummaryStatisticCard title="剩余容量" :value="formatBytes(clusterStore.status.storage.remainingBytes)" status="success" />
        <SummaryStatisticCard title="存活 DataNode" :value="clusterStore.status.liveDataNodeCount" status="success" />
        <SummaryStatisticCard title="异常 DataNode" :value="clusterStore.status.deadDataNodeCount" :status="clusterStore.status.deadDataNodeCount > 0 ? 'danger' : 'normal'" />
      </div>

      <section class="nodes-section">
        <div class="section-heading">
          <h3>DataNode 列表</h3>
          <p>共 {{ clusterStore.status.dataNodes.length }} 个节点</p>
        </div>

        <div v-if="clusterStore.status.dataNodes.length > 0" class="node-grid">
          <DataNodeStatusCard v-for="node in clusterStore.status.dataNodes" :key="node.name" :node="node" />
        </div>
        <div v-else class="state-panel">当前没有可展示的 DataNode 信息。</div>
      </section>
    </template>
  </section>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import DataNodeStatusCard from '@/components/DataNodeStatusCard.vue'
import SummaryStatisticCard from '@/components/SummaryStatisticCard.vue'
import { useClusterStatusStore } from '@/stores/clusterStatus'
import { formatBytes, formatDateTime, formatPercent } from '@/utils/storageFormat'

const clusterStore = useClusterStatusStore()

onMounted(() => {
  void clusterStore.fetchStatus()
})
</script>

<style scoped>
.cluster-page {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.page-heading,
.section-heading,
.meta-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.page-heading {
  padding: 26px;
  border-radius: 24px;
  color: #f8fafc;
  background: linear-gradient(135deg, #1e293b, #2563eb);
  box-shadow: 0 18px 45px rgb(37 99 235 / 22%);
}

.eyebrow,
h2,
h3,
p {
  margin: 0;
}

.eyebrow {
  margin-bottom: 8px;
  color: #bfdbfe;
  font-size: 13px;
  font-weight: 800;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

h2 {
  margin-bottom: 8px;
  font-size: 30px;
}

.page-heading p {
  color: #dbeafe;
}

button {
  cursor: pointer;
  border: 0;
  border-radius: 999px;
  padding: 10px 18px;
  color: #1e3a8a;
  background: #ffffff;
  font-weight: 800;
}

button:disabled {
  cursor: not-allowed;
  opacity: 0.65;
}

.meta-bar {
  flex-wrap: wrap;
  padding: 14px 18px;
  border: 1px solid #dbeafe;
  border-radius: 16px;
  color: #334155;
  background: #ffffff;
}

.summary-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 16px;
}

.nodes-section {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.section-heading h3 {
  color: #0f172a;
  font-size: 22px;
}

.section-heading p {
  color: #64748b;
}

.node-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.state-panel {
  padding: 28px;
  border: 1px dashed #cbd5e1;
  border-radius: 20px;
  color: #334155;
  background: #ffffff;
  text-align: center;
}

.state-panel--error {
  border-color: #fecaca;
  color: #991b1b;
  background: #fff1f2;
}

.state-panel--error p {
  margin: 10px 0 18px;
}

@media (max-width: 980px) {
  .summary-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .node-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 720px) {
  .page-heading,
  .section-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .summary-grid {
    grid-template-columns: 1fr;
  }
}
</style>
