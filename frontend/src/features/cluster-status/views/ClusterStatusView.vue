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
          title="DFS 已用"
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
          <span>共 {{ clusterStore.status.dataNodes.length }} 个节点</span>
        </div>

        <div v-if="clusterStore.status.dataNodes.length > 0" class="node-grid">
          <DataNodeStatusCard
            v-for="node in clusterStore.status.dataNodes"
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
  gap: 24px;
}

.hero-panel {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  overflow: hidden;
  padding: clamp(24px, 4vw, 36px);
  border: 1px solid rgb(191 219 254 / 28%);
  border-radius: 30px;
  color: #f8fafc;
  background:
    radial-gradient(circle at 80% 20%, rgb(96 165 250 / 32%), transparent 20rem),
    linear-gradient(135deg, #0b1530 0%, #12306d 50%, #1d4ed8 100%);
  box-shadow: 0 24px 62px rgb(30 64 175 / 22%);
}

.hero-panel::after {
  position: absolute;
  right: -90px;
  bottom: -120px;
  width: 260px;
  height: 260px;
  border: 1px solid rgb(255 255 255 / 18%);
  border-radius: 999px;
  content: '';
}

.hero-copy {
  position: relative;
  z-index: 1;
  max-width: 680px;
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
  color: #bfdbfe;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 0.16em;
  text-transform: uppercase;
}

.eyebrow--dark {
  color: #2563eb;
}

h2 {
  margin-bottom: 10px;
  font-size: clamp(30px, 5vw, 46px);
  line-height: 1.08;
  letter-spacing: -0.04em;
}

.hero-panel p:not(.eyebrow) {
  max-width: 52rem;
  color: #dbeafe;
  font-size: 16px;
  line-height: 1.7;
}

button {
  position: relative;
  z-index: 1;
  min-height: 44px;
  cursor: pointer;
  border: 0;
  border-radius: 999px;
  padding: 0 20px;
  color: #0f172a;
  background: #ffffff;
  font-weight: 900;
  box-shadow: 0 12px 30px rgb(15 23 42 / 18%);
  transition:
    transform 180ms ease,
    box-shadow 180ms ease,
    opacity 180ms ease;
}

button:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 16px 34px rgb(15 23 42 / 24%);
}

button:disabled {
  cursor: not-allowed;
  opacity: 0.64;
}

.meta-bar {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(180px, 0.7fr) minmax(220px, 0.9fr);
  gap: 1px;
  overflow: hidden;
  border: 1px solid rgb(203 213 225 / 72%);
  border-radius: 22px;
  background: rgb(203 213 225 / 72%);
  box-shadow: 0 14px 42px rgb(15 23 42 / 6%);
}

.meta-bar div {
  min-width: 0;
  padding: 18px 20px;
  background: rgb(255 255 255 / 92%);
}

.meta-bar dt {
  margin-bottom: 8px;
  color: #64748b;
  font-size: 12px;
  font-weight: 800;
}

.meta-bar dd {
  overflow-wrap: anywhere;
  color: #0f172a;
  font-weight: 800;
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

.section-heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 16px;
}

.section-heading h3 {
  color: #0f172a;
  font-size: 24px;
  line-height: 1.2;
}

.section-heading span {
  color: #64748b;
  font-size: 14px;
  font-weight: 800;
}

.node-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.state-panel {
  padding: 34px;
  border: 1px dashed #94a3b8;
  border-radius: 24px;
  color: #334155;
  background: rgb(255 255 255 / 92%);
  text-align: center;
  box-shadow: 0 14px 42px rgb(15 23 42 / 6%);
}

.state-panel--error {
  border-color: #fca5a5;
  color: #991b1b;
  background: #fff1f2;
}

.state-panel--error p {
  margin: 10px 0 18px;
}

.state-panel--error button {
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
