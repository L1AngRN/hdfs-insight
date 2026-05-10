import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { getHdfsClusterStatus } from '@/features/cluster-status/api/clusterApi'
import { getErrorMessage } from '@/shared/api/request'
import type { HdfsClusterStatus } from '@/features/cluster-status/types/cluster'

export const useClusterStatusStore = defineStore('clusterStatus', () => {
  const status = ref<HdfsClusterStatus | null>(null)
  const loading = ref(false)
  const error = ref<string | null>(null)
  const lastLoadedAt = ref<string | null>(null)
  const isAvailable = computed(() => status.value !== null && error.value === null)

  async function fetchStatus() {
    loading.value = true
    error.value = null

    try {
      status.value = await getHdfsClusterStatus()
      lastLoadedAt.value = new Date().toISOString()
    } catch (err) {
      status.value = null
      error.value = getErrorMessage(err)
    } finally {
      loading.value = false
    }
  }

  async function refresh() {
    await fetchStatus()
  }

  return { status, loading, error, lastLoadedAt, isAvailable, fetchStatus, refresh }
})
