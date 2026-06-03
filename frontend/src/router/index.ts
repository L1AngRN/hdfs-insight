import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      redirect: '/cluster',
    },
    {
      path: '/cluster',
      name: 'cluster-status',
      component: () => import('@/features/cluster-status/views/ClusterStatusView.vue'),
    },
    {
      path: '/files',
      name: 'hdfs-file-browser',
      component: () => import('@/features/hdfs-file-query/views/HdfsFileBrowserView.vue'),
    },
    {
      path: '/files/block',
      name: 'hdfs-block-analysis',
      component: () => import('@/features/hdfs-file-query/views/HdfsBlockAnalysisView.vue'),
    },
    {
      path: '/files/analysis',
      name: 'hdfs-directory-analysis',
      component: () => import('@/features/hdfs-file-query/views/HdfsDirectoryAnalysisView.vue'),
    },
    {
      path: '/log-analysis',
      name: 'hdfs-log-analysis',
      component: () => import('@/features/hdfs-file-query/views/HdfsLogAnalysisView.vue'),
    },
    {
      path: '/file-operations',
      name: 'hdfs-file-operations',
      component: () => import('@/features/hdfs-file-operations/views/HdfsFileOperationsView.vue'),
    },
    {
      path: '/spark',
      name: 'spark-jobs',
      component: () => import('@/features/spark-jobs/views/SparkJobsView.vue'),
    },
    {
      path: '/metadata/history',
      name: 'metadata-history',
      component: () => import('@/features/metadata-history/views/MetadataHistoryView.vue'),
    },
    {
      path: '/benchmark',
      name: 'benchmark',
      component: () => import('@/features/benchmark/views/BenchmarkView.vue'),
    },
  ],
})

export default router
