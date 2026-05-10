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
  ],
})

export default router
