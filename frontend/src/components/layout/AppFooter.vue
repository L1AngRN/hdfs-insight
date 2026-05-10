<template>
  <footer class="app-footer">
    <span>Hadoop 3.3.6 · HDFS 集群监控</span>
    <span>后端接口：/api/cluster/hdfs/status</span>
  </footer>
</template>

<style scoped>
.app-footer {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  padding: 18px 32px;
  color: #64748b;
  background: #f8fafc;
  border-top: 1px solid #e2e8f0;
}

@media (max-width: 720px) {
  .app-footer {
    flex-direction: column;
  }
}
</style>
