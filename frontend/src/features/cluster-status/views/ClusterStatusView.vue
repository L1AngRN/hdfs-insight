<template>
  <section class="cluster-page" :aria-busy="clusterStore.loading">
    <div class="hero-panel">
      <div class="hero-copy">
        <p class="eyebrow">Cluster Overview</p>
        <h2>集群运行概览</h2>
        <p>查看 HDFS、YARN、DataNode 和 NodeManager 的连接状态、容量使用和节点健康情况。</p>
      </div>
      <button type="button" :disabled="clusterStore.loading" @click="clusterStore.refresh">
        {{ clusterStore.loading ? '刷新中...' : '刷新状态' }}
      </button>
    </div>

    <div v-if="clusterStore.loading" class="refresh-banner" role="status">
      正在同步最新集群状态，请稍候...
    </div>

    <div v-if="clusterStore.loading" class="skeleton-layout" aria-hidden="true">
      <dl class="meta-bar skeleton-meta">
        <div v-for="item in 3" :key="`meta-${item}`">
          <dt><span class="skeleton-line skeleton-line--label"></span></dt>
          <dd><span class="skeleton-line"></span></dd>
        </div>
      </dl>

      <div class="summary-grid">
        <article v-for="item in 5" :key="`summary-${item}`" class="summary-skeleton">
          <span class="skeleton-line skeleton-line--short"></span>
          <span class="skeleton-line skeleton-line--value"></span>
          <span class="skeleton-line skeleton-line--medium"></span>
        </article>
      </div>

      <section class="nodes-section">
        <div class="section-heading skeleton-heading">
          <div>
            <span class="skeleton-line skeleton-line--label"></span>
            <span class="skeleton-line skeleton-line--title"></span>
          </div>
          <span class="skeleton-line skeleton-line--short"></span>
        </div>

        <div class="node-grid">
          <article v-for="item in 2" :key="`node-${item}`" class="node-skeleton">
            <span class="skeleton-line skeleton-line--title"></span>
            <span class="skeleton-line skeleton-line--medium"></span>
            <span class="skeleton-line"></span>
            <div class="node-skeleton-metrics">
              <span
                v-for="metric in 6"
                :key="`node-${item}-metric-${metric}`"
                class="skeleton-tile"
              ></span>
            </div>
          </article>
        </div>
      </section>
    </div>

    <div
      v-else-if="!clusterStore.status && !clusterStore.yarnStatus"
      class="state-panel state-panel--error"
    >
      <strong>无法获取集群状态</strong>
      <p>HDFS：{{ clusterStore.error ?? '未获取到状态。' }}</p>
      <p>YARN：{{ clusterStore.yarnError ?? '未获取到状态。' }}</p>
      <button type="button" @click="clusterStore.refresh">重试</button>
    </div>

    <template v-else>
      <div v-if="clusterStore.error || clusterStore.yarnError" class="status-alerts" role="alert">
        <div v-if="clusterStore.error" class="status-alert status-alert--danger">
          <strong>HDFS 状态获取失败</strong>
          <p>{{ clusterStore.error }}</p>
        </div>
        <div v-if="clusterStore.yarnError" class="status-alert status-alert--warning">
          <strong>YARN 状态获取失败</strong>
          <p>{{ clusterStore.yarnError }}。Spark 作业提交和 YARN 节点监控可能暂时不可用。</p>
        </div>
      </div>

      <dl v-if="clusterStore.status" class="meta-bar">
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

      <section class="verification-panel" aria-labelledby="verification-title">
        <div class="section-heading section-heading--plain">
          <div>
            <p class="eyebrow eyebrow--dark">Status Check</p>
            <h3 id="verification-title">集群运行状态检查</h3>
          </div>
          <span>HDFS 与 YARN 独立检查</span>
        </div>

        <div class="verification-grid">
          <article class="verification-card" :class="hdfsNameNodeStatusClass">
            <span class="verification-label">HDFS NameNode</span>
            <strong>{{ hdfsNameNodeText }}</strong>
            <p>{{ hdfsNameNodeDescription }}</p>
          </article>
          <article class="verification-card" :class="hdfsNodeStatusClass">
            <span class="verification-label">HDFS DataNode</span>
            <strong>{{ dataNodeCheckText }}</strong>
            <p>{{ dataNodeDescription }}</p>
          </article>
          <article class="verification-card" :class="yarnResourceManagerStatusClass">
            <span class="verification-label">YARN ResourceManager</span>
            <strong>{{ yarnResourceManagerText }}</strong>
            <p>{{ yarnResourceManagerDescription }}</p>
          </article>
          <article class="verification-card" :class="nodeManagerStatusClass">
            <span class="verification-label">YARN NodeManager</span>
            <strong>{{ nodeManagerCheckText }}</strong>
            <p>{{ nodeManagerDescription }}</p>
          </article>
        </div>
      </section>

      <div v-if="clusterStore.status" class="summary-grid">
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

      <section
        v-if="clusterStore.status"
        class="metadata-section"
        aria-labelledby="namenode-metadata-title"
      >
        <div class="section-heading section-heading--plain">
          <div>
            <p class="eyebrow eyebrow--dark">NameNode Metadata</p>
            <h3 id="namenode-metadata-title">NameNode 元数据概览</h3>
          </div>
          <span>文件、目录、Block 与默认副本配置</span>
        </div>
        <p v-if="!clusterStore.status.nameNodeMetadata" class="metadata-empty">
          暂未获取到 NameNode 元数据，请确认后端已重启并重新刷新状态。
        </p>
        <div v-else class="metadata-grid">
          <SummaryStatisticCard title="文件数" :value="clusterStore.status.nameNodeMetadata.fileCount" />
          <SummaryStatisticCard title="目录数" :value="clusterStore.status.nameNodeMetadata.directoryCount" />
          <SummaryStatisticCard title="Block 数" :value="clusterStore.status.nameNodeMetadata.blockCount" />
          <SummaryStatisticCard title="元数据对象" :value="clusterStore.status.nameNodeMetadata.metadataObjectCount" />
          <SummaryStatisticCard title="默认副本因子" :value="clusterStore.status.nameNodeMetadata.defaultReplication" />
          <SummaryStatisticCard
            title="默认 Block 大小"
            :value="formatBytes(clusterStore.status.nameNodeMetadata.defaultBlockSizeBytes)"
          />
        </div>
      </section>

      <section v-if="clusterStore.status" class="chart-section" aria-label="HDFS 集群图表">
        <article class="chart-card">
          <div class="chart-heading">
            <div>
              <p class="eyebrow eyebrow--dark">HDFS Storage</p>
              <h3>HDFS 存储使用情况</h3>
              <p class="chart-description">用于判断 HDFS 是否接近存储上限。</p>
            </div>
            <span>{{ formatPercent(clusterStore.status.storage.usedPercent) }}</span>
          </div>
          <EChartPanel :option="storageChartOption" label="HDFS 存储使用情况图" />
        </article>

        <article class="chart-card">
          <div class="chart-heading">
            <div>
              <p class="eyebrow eyebrow--dark">DataNode Storage</p>
              <h3>DataNode 存储使用率</h3>
              <p class="chart-description">用于发现是否有节点存储占用明显偏高。</p>
            </div>
            <span>{{ sortedDataNodes.length }} 个节点</span>
          </div>
          <EChartPanel :option="dataNodeUsageChartOption" label="DataNode 存储使用率图" />
        </article>
      </section>
      <section
        v-if="clusterStore.yarnStatus"
        class="nodes-section"
        aria-labelledby="yarn-nodes-title"
      >
        <div class="section-heading">
          <div>
            <p class="eyebrow eyebrow--dark">NodeManagers</p>
            <h3 id="yarn-nodes-title">YARN 计算节点</h3>
          </div>
          <span>展示 NodeManager 的运行状态和资源占用</span>
        </div>

        <div class="yarn-node-grid">
          <article
            v-for="node in clusterStore.yarnStatus.nodes"
            :key="node.id"
            class="yarn-node-card"
          >
            <div class="yarn-node-header">
              <div>
                <h4>{{ formatNodeDisplayName(node.hostName || node.id) }}</h4>
                <p>{{ node.id }}</p>
              </div>
              <span
                class="status-badge"
                :class="node.state === 'RUNNING' ? 'status-badge--live' : 'status-badge--dead'"
              >
                {{ node.state }}
              </span>
            </div>
            <dl class="yarn-node-metrics">
              <div>
                <dt>已用内存</dt>
                <dd>{{ node.usedMemoryMb }} MB</dd>
              </div>
              <div>
                <dt>可用内存</dt>
                <dd>{{ node.availableMemoryMb }} MB</dd>
              </div>
              <div>
                <dt>运行任务数</dt>
                <dd>{{ node.containerCount }}</dd>
              </div>
            </dl>
          </article>
        </div>
      </section>
      <section v-if="clusterStore.status" class="nodes-section" aria-labelledby="nodes-title">
        <div class="section-heading">
          <div>
            <p class="eyebrow eyebrow--dark">DataNodes</p>
            <h3 id="nodes-title">HDFS 存储节点</h3>
          </div>
          <span>展示 DataNode 的在线状态和存储占用</span>
        </div>

        <div v-if="sortedDataNodes.length > 0" class="node-grid">
          <DataNodeStatusCard v-for="node in sortedDataNodes" :key="node.name" :node="node" />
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
import EChartPanel from '@/shared/components/chart/EChartPanel.vue'
import type { EChartsOption } from 'echarts'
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

const hdfsNameNodeText = computed(() => (clusterStore.status ? '已连接' : '查询失败'))

const hdfsNameNodeDescription = computed(() => {
  if (clusterStore.status) {
    return 'HDFS 文件系统可访问'
  }

  return clusterStore.error ?? '未获取到 NameNode 状态。'
})

const hdfsNameNodeStatusClass = computed(() =>
  clusterStore.status ? 'verification-card--success' : 'verification-card--danger',
)

const dataNodeCheckText = computed(() => {
  const status = clusterStore.status

  if (!status) {
    return '未获取到 DataNode 状态'
  }

  if (status.liveDataNodeCount > 0 && status.deadDataNodeCount === 0) {
    return '正常'
  }

  if (status.liveDataNodeCount > 0) {
    return '部分可用'
  }

  return '未检测到存活 DataNode'
})

const dataNodeDescription = computed(() => {
  const status = clusterStore.status

  if (!status) {
    return clusterStore.error ?? '请确认 NameNode 是否可访问。'
  }

  return `当前存活 ${status.liveDataNodeCount} 个，异常 ${status.deadDataNodeCount} 个。`
})

const hdfsNodeStatusClass = computed(() => {
  const status = clusterStore.status

  if (!status) {
    return 'verification-card--danger'
  }

  if (status.liveDataNodeCount > 0 && status.deadDataNodeCount === 0) {
    return 'verification-card--success'
  }

  return 'verification-card--warning'
})

const yarnResourceManagerText = computed(() => {
  if (clusterStore.yarnStatus) {
    return '已连接'
  }

  return '查询失败'
})

const yarnResourceManagerDescription = computed(() => {
  if (clusterStore.yarnStatus) {
    return 'YARN 资源管理服务可访问'
  }

  return clusterStore.yarnError ?? '未获取到 ResourceManager 状态。'
})

const yarnResourceManagerStatusClass = computed(() =>
  clusterStore.yarnStatus ? 'verification-card--success' : 'verification-card--danger',
)

const nodeManagerCheckText = computed(() => {
  const yarnStatus = clusterStore.yarnStatus

  if (!yarnStatus) {
    return '未获取到 NodeManager 状态'
  }

  if (yarnStatus.runningNodeManagerCount > 0 && yarnStatus.unhealthyNodeManagerCount === 0) {
    return '正常'
  }

  if (yarnStatus.runningNodeManagerCount > 0) {
    return '部分可用'
  }

  return '未检测到运行中的 NodeManager'
})

const nodeManagerDescription = computed(() => {
  const yarnStatus = clusterStore.yarnStatus

  if (!yarnStatus) {
    return clusterStore.yarnError ?? '请确认 ResourceManager REST 服务是否可访问。'
  }

  return `当前 RUNNING ${yarnStatus.runningNodeManagerCount} 个，异常 ${yarnStatus.unhealthyNodeManagerCount} 个。`
})

const nodeManagerStatusClass = computed(() => {
  const yarnStatus = clusterStore.yarnStatus

  if (!yarnStatus) {
    return 'verification-card--danger'
  }

  if (yarnStatus.runningNodeManagerCount > 0 && yarnStatus.unhealthyNodeManagerCount === 0) {
    return 'verification-card--success'
  }

  return 'verification-card--warning'
})

function formatNodeDisplayName(value: string): string {
  return value.split(':')[0] || value
}

const storageChartOption = computed<EChartsOption>(() => {
  const storage = clusterStore.status?.storage
  const usedBytes = storage?.usedBytes ?? 0
  const remainingBytes = storage?.remainingBytes ?? 0

  return {
    color: ['#1d4ed8', '#38bdf8'],
    tooltip: {
      trigger: 'item',
      formatter: '{b}: {c}',
    },
    legend: {
      bottom: 0,
      textStyle: { color: '#475569', fontWeight: 700 },
    },
    series: [
      {
        name: 'HDFS 容量',
        type: 'pie',
        radius: ['42%', '64%'],
        center: ['50%', '52%'],
        avoidLabelOverlap: true,
        label: {
          formatter: '{b}\n{d}%',
          color: '#0f172a',
          fontWeight: 800,
        },
        data: [
          { name: '已用', value: usedBytes },
          { name: '剩余', value: remainingBytes },
        ],
      },
    ],
  }
})

const dataNodeUsageChartOption = computed<EChartsOption>(() => {
  const nodes = sortedDataNodes.value
  const names = nodes.map((node) => node.hostName || node.name)
  const usage = nodes.map((node) => Number(node.usedPercent.toFixed(2)))

  return {
    color: ['#0ea5e9'],
    grid: { left: 44, right: 18, top: 26, bottom: 58 },
    tooltip: {
      trigger: 'axis',
      formatter: '{b}: {c}%',
    },
    xAxis: {
      type: 'category',
      data: names,
      axisLabel: { color: '#475569', interval: 0, rotate: names.length > 3 ? 28 : 0 },
    },
    yAxis: {
      type: 'value',
      min: 0,
      max: 100,
      axisLabel: { formatter: '{value}%', color: '#475569' },
      splitLine: { lineStyle: { color: '#e2e8f0' } },
    },
    series: [
      {
        name: '使用率',
        type: 'bar',
        barMaxWidth: 38,
        data: usage,
        itemStyle: { borderRadius: [8, 8, 0, 0] },
        label: {
          show: true,
          position: 'top',
          formatter: '{c}%',
          color: '#0f172a',
          fontWeight: 800,
        },
      },
    ],
  }
})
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
  if (!clusterStore.status && !clusterStore.loading) {
    void clusterStore.fetchStatus()
  }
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

.refresh-banner {
  border: 1px solid #bfdbfe;
  border-radius: 8px;
  padding: 12px 16px;
  color: #1e3a8a;
  background: #eff6ff;
  font-size: 14px;
  font-weight: 800;
}

.status-alerts {
  display: grid;
  gap: 12px;
}

.status-alert {
  border: 1px solid #fed7aa;
  border-radius: 8px;
  padding: 14px 16px;
  color: #7c2d12;
  background: #fff7ed;
  box-shadow: 0 10px 28px rgb(15 23 42 / 5%);
}

.status-alert--danger {
  border-color: #fca5a5;
  color: #991b1b;
  background: #fff7f7;
}

.status-alert strong {
  display: block;
  margin-bottom: 6px;
  font-size: 15px;
}

.status-alert p {
  color: inherit;
  font-size: 14px;
  font-weight: 700;
  line-height: 1.6;
}

.skeleton-layout {
  display: flex;
  flex-direction: column;
  gap: 22px;
}

.summary-skeleton,
.node-skeleton {
  border: 1px solid #d5deeb;
  border-radius: 8px;
  background: #ffffff;
  box-shadow: 0 10px 28px rgb(15 23 42 / 5%);
}

.summary-skeleton {
  min-height: 126px;
  padding: 18px;
}

.node-skeleton {
  padding: 20px;
}

.skeleton-line,
.skeleton-tile {
  display: block;
  overflow: hidden;
  position: relative;
  border-radius: 4px;
  background: #e5edf6;
}

.skeleton-line::after,
.skeleton-tile::after {
  position: absolute;
  inset: 0;
  background: linear-gradient(90deg, transparent, rgb(255 255 255 / 70%), transparent);
  animation: skeleton-sweep 1.2s ease-in-out infinite;
  content: '';
  transform: translateX(-100%);
}

.skeleton-line {
  width: 100%;
  height: 14px;
}

.skeleton-line--label {
  width: 82px;
  height: 12px;
}

.skeleton-line--short {
  width: 96px;
}

.skeleton-line--medium {
  width: 58%;
}

.skeleton-line--value {
  width: 70%;
  height: 28px;
  margin: 16px 0 12px;
}

.skeleton-line--title {
  width: 160px;
  height: 22px;
  margin: 10px 0;
}

.skeleton-meta dt,
.skeleton-meta dd {
  margin: 0;
}

.skeleton-heading .skeleton-line--title {
  margin-bottom: 0;
}

.node-skeleton > .skeleton-line + .skeleton-line {
  margin-top: 10px;
}

.node-skeleton-metrics {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-top: 20px;
}

.skeleton-tile {
  height: 64px;
  border: 1px solid #e2e8f0;
  background: #f0f4f9;
}

@keyframes skeleton-sweep {
  to {
    transform: translateX(100%);
  }
}

@media (prefers-reduced-motion: reduce) {
  .skeleton-line::after,
  .skeleton-tile::after {
    animation: none;
  }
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

.metadata-section {
  display: flex;
  flex-direction: column;
  gap: 16px;
  border: 1px solid #d5deeb;
  border-radius: 10px;
  padding: 18px;
  background: #ffffff;
  box-shadow: 0 10px 28px rgb(15 23 42 / 5%);
}

.metadata-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 14px;
}

.verification-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
  border: 1px solid #d5deeb;
  border-radius: 10px;
  padding: 18px;
  background: #ffffff;
  box-shadow: 0 10px 28px rgb(15 23 42 / 5%);
}

.section-heading--plain {
  border-bottom: 0;
  padding-bottom: 0;
}

.verification-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.verification-card {
  min-width: 0;
  border: 1px solid #e2e8f0;
  border-left: 4px solid #2563eb;
  border-radius: 8px;
  padding: 14px;
  background: #f8fafc;
}

.verification-card--success {
  border-left-color: #15803d;
}

.verification-card--warning {
  border-left-color: #d97706;
}

.verification-card--danger {
  border-left-color: #dc2626;
}

.verification-card--pending {
  border-left-color: #64748b;
}

.verification-label {
  display: block;
  margin-bottom: 8px;
  color: #51657d;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.verification-card strong {
  display: block;
  overflow-wrap: anywhere;
  color: #0f172a;
  font-size: 16px;
  line-height: 1.35;
}

.verification-card p {
  margin-top: 8px;
  overflow-wrap: anywhere;
  color: #51657d;
  font-size: 13px;
  font-weight: 700;
  line-height: 1.55;
}

.chart-section {
  display: grid;
  grid-template-columns: minmax(0, 0.95fr) minmax(0, 1.05fr);
  gap: 16px;
}

.chart-card {
  border: 1px solid #d5deeb;
  border-radius: 10px;
  padding: 18px;
  background: linear-gradient(135deg, rgb(219 234 254 / 54%), transparent 42%), #ffffff;
  box-shadow: 0 12px 32px rgb(15 23 42 / 6%);
}

.chart-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 8px;
}

.chart-heading h3 {
  color: #0f172a;
  font-size: 20px;
  line-height: 1.2;
}

.chart-description {
  margin-top: 6px;
  color: #51657d;
  font-size: 13px;
  font-weight: 700;
  line-height: 1.5;
}

.chart-heading span {
  border-radius: 999px;
  padding: 6px 10px;
  color: #075985;
  background: #e0f2fe;
  font-size: 12px;
  font-weight: 900;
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

.yarn-node-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.yarn-node-card {
  border: 1px solid #d5deeb;
  border-radius: 8px;
  padding: 18px;
  background: #ffffff;
  box-shadow: 0 10px 28px rgb(15 23 42 / 5%);
}

.yarn-node-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.yarn-node-header h4,
.yarn-node-header p,
.yarn-node-metrics {
  margin: 0;
}

.yarn-node-header h4 {
  overflow-wrap: anywhere;
  color: #0f172a;
  font-size: 17px;
  line-height: 1.25;
}

.yarn-node-header p {
  margin-top: 6px;
  overflow-wrap: anywhere;
  color: #51657d;
  font-size: 13px;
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

.yarn-node-metrics {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.yarn-node-metrics div {
  min-width: 0;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  padding: 11px;
  background: #f8fafc;
}

.yarn-node-metrics dt {
  margin-bottom: 6px;
  color: #51657d;
  font-size: 12px;
  font-weight: 700;
}

.yarn-node-metrics dd {
  margin: 0;
  overflow-wrap: anywhere;
  color: #0f172a;
  font-size: 13px;
  font-weight: 800;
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
  .summary-grid,
  .metadata-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .verification-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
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

  .chart-section,
  .yarn-node-grid,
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

  .summary-grid,
  .metadata-grid {
    grid-template-columns: 1fr;
  }

  .verification-grid {
    grid-template-columns: 1fr;
  }

  .yarn-node-header {
    flex-direction: column;
  }

  .yarn-node-metrics {
    grid-template-columns: 1fr;
  }
}
</style>
