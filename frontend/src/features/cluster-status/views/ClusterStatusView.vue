<template>
  <section class="cluster-page" :aria-busy="clusterStore.loading">
    <div class="hero-panel">
      <div class="hero-copy">
        <p class="eyebrow">Cluster Status</p>
        <h2>HDFS 集群状态</h2>
        <p>实时查看 NameNode、容量占用和 DataNode 健康状态。</p>
      </div>
      <button type="button" :disabled="clusterStore.loading" @click="clusterStore.refresh">
        {{ clusterStore.loading ? '刷新中...' : '刷新状态' }}
      </button>
    </div>

    <div v-if="clusterStore.loading && !clusterStore.status" class="state-panel">
      正在加载 HDFS 集群状态...
    </div>

    <div v-else-if="clusterStore.error" class="state-panel state-panel--error">
      <strong>无法获取 HDFS 集群状态</strong>
      <p>{{ clusterStore.error }}</p>
      <button type="button" @click="clusterStore.refresh">重试</button>
    </div>

    <template v-else-if="clusterStore.status">
      <dl class="meta-bar">
        <div>
          <dt>NameNode</dt>
          <dd>{{ clusterStore.status.nameNodeUri }}</dd>
        </div>
        <div>
          <dt>访问用户</dt>
          <dd>{{ clusterStore.status.user }}</dd>
        </div>
        <div>
          <dt>采集时间</dt>
          <dd>{{ formatDateTime(clusterStore.status.collectedAt) }}</dd>
        </div>
      </dl>

      <div class="summary-grid">
        <SummaryStatisticCard
          title="总容量"
          :value="formatBytes(clusterStore.status.storage.capacityBytes)"
        />
        <SummaryStatisticCard
          title="HDFS 已用"
          :value="formatBytes(clusterStore.status.storage.usedBytes)"
          :subtitle="formatPercent(clusterStore.status.storage.usedPercent)"
          :status="storageStatus"
        />
        <SummaryStatisticCard
          title="剩余容量"
          :value="formatBytes(clusterStore.status.storage.remainingBytes)"
          status="success"
        />
        <SummaryStatisticCard
          title="存活 DataNode"
          :value="clusterStore.status.liveDataNodeCount"
          status="success"
        />
        <SummaryStatisticCard
          title="异常 DataNode"
          :value="clusterStore.status.deadDataNodeCount"
          :status="clusterStore.status.deadDataNodeCount > 0 ? 'danger' : 'normal'"
        />
      </div>

      <section class="nodes-section" aria-labelledby="nodes-title">
        <div class="section-heading">
          <div>
            <p class="eyebrow eyebrow--dark">DataNodes</p>
            <h3 id="nodes-title">节点列表</h3>
          </div>
          <span>共 {{ sortedDataNodes.length }} 个节点</span>
        </div>

        <div v-if="sortedDataNodes.length > 0" class="node-grid">
          <DataNodeStatusCard
            v-for="node in sortedDataNodes"
            :key="node.name"
            :node="node"
          />
        </div>
        <div v-else class="state-panel">当前没有可展示的 DataNode 信息。</div>
      </section>
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import DataNodeStatusCard from '@/features/cluster-status/components/DataNodeStatusCard.vue'
import SummaryStatisticCard from '@/features/cluster-status/components/SummaryStatisticCard.vue'
import { useClusterStatusStore } from '@/features/cluster-status/stores/clusterStatus'
import { formatBytes, formatDateTime, formatPercent } from '@/shared/utils/storageFormat'

const clusterStore = useClusterStatusStore()

const sortedDataNodes = computed(() =>
  [...(clusterStore.status?.dataNodes ?? [])].sort((left, right) =>
    (left.hostName || left.name).localeCompare(right.hostName || right.name, undefined, {
      numeric: true,
      sensitivity: 'base',
    }),
  ),
)

const storageStatus = computed(() => {
  const usedPercent = clusterStore.status?.storage.usedPercent ?? 0

  if (usedPercent >= 90) {
    return 'danger'
  }

  if (usedPercent >= 75) {
    return 'warning'
  }

  return 'normal'
})

onMounted(() => {
  void clusterStore.fetchStatus()
})
</script>

<style scoped>
.cluster-page {
  display: flex;
  flex-direction: column;
  gap: 22px;
}

.hero-panel {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: clamp(24px, 4vw, 34px);
  border: 1px solid #c7d4e4;
  border-radius: 10px;
  color: #172554;
  background: #ffffff;
  box-shadow: 0 12px 32px rgb(15 23 42 / 6%);
}

.hero-copy {
  max-width: 720px;
}

.eyebrow,
h2,
h3,
p,
dl,
dd {
  margin: 0;
}

.eyebrow {
  margin-bottom: 10px;
  color: #2f5b9f;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 0.16em;
  text-transform: uppercase;
}

.eyebrow--dark {
  color: #1e40af;
}

h2 {
  margin-bottom: 10px;
  color: #0f172a;
  font-size: clamp(28px, 4vw, 40px);
  line-height: 1.14;
  letter-spacing: -0.03em;
}

.hero-panel p:not(.eyebrow) {
  max-width: 52rem;
  color: #465b73;
  font-size: 16px;
  line-height: 1.7;
}

button {
  min-height: 42px;
  cursor: pointer;
  border: 1px solid #1e40af;
  border-radius: 6px;
  padding: 0 18px;
  color: #ffffff;
  background: #1e40af;
  font-weight: 800;
  transition:
    background-color 180ms ease,
    border-color 180ms ease,
    opacity 180ms ease;
}

button:hover:not(:disabled) {
  border-color: #172554;
  background: #172554;
}

button:disabled {
  cursor: not-allowed;
  opacity: 0.64;
}

.meta-bar {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(180px, 0.7fr) minmax(220px, 0.9fr);
  overflow: hidden;
  border: 1px solid #d5deeb;
  border-radius: 8px;
  background: #ffffff;
  box-shadow: 0 10px 28px rgb(15 23 42 / 5%);
}

.meta-bar div {
  min-width: 0;
  padding: 17px 20px;
  border-right: 1px solid #e4ebf4;
}

.meta-bar div:last-child {
  border-right: 0;
}

.meta-bar dt {
  margin-bottom: 8px;
  color: #51657d;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.meta-bar dd {
  overflow-wrap: anywhere;
  color: #0f172a;
  font-weight: 800;
}

.summary-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 14px;
}

.nodes-section {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.section-heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 16px;
  border-bottom: 1px solid #dbe4ef;
  padding-bottom: 12px;
}

.section-heading h3 {
  color: #0f172a;
  font-size: 22px;
  line-height: 1.2;
}

.section-heading span {
  color: #51657d;
  font-size: 14px;
  font-weight: 800;
}

.node-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.state-panel {
  padding: 30px;
  border: 1px dashed #94a3b8;
  border-radius: 8px;
  color: #334155;
  background: #ffffff;
  text-align: center;
  box-shadow: 0 10px 28px rgb(15 23 42 / 5%);
}

.state-panel--error {
  border-color: #fca5a5;
  color: #991b1b;
  background: #fff7f7;
}

.state-panel--error p {
  margin: 10px 0 18px;
}

.state-panel--error button {
  border-color: #b91c1c;
  color: #ffffff;
  background: #b91c1c;
}

@media (max-width: 1080px) {
  .summary-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .meta-bar {
    grid-template-columns: 1fr;
  }

  .meta-bar div {
    border-right: 0;
    border-bottom: 1px solid #e4ebf4;
  }

  .meta-bar div:last-child {
    border-bottom: 0;
  }

  .node-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 720px) {
  .hero-panel,
  .section-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .summary-grid {
    grid-template-columns: 1fr;
  }
}
</style>
