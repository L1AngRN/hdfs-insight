import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import {
  getHdfsClusterStatus,
  getYarnClusterStatus,
} from '@/features/cluster-status/api/clusterApi'
import { getErrorMessage } from '@/shared/api/request'
import type { HdfsClusterStatus, YarnClusterStatus } from '@/features/cluster-status/types/cluster'

export const useClusterStatusStore = defineStore('clusterStatus', () => {
  const status = ref<HdfsClusterStatus | null>(null)
  const yarnStatus = ref<YarnClusterStatus | null>(null)
  const loading = ref(false)
  const error = ref<string | null>(null)
  const yarnError = ref<string | null>(null)
  const lastLoadedAt = ref<string | null>(null)
  const isAvailable = computed(() => status.value !== null && error.value === null)

  async function fetchStatus() {
    loading.value = true
    error.value = null
    yarnError.value = null

    const [hdfsResult, yarnResult] = await Promise.all([
      getHdfsClusterStatus()
        .then((data) => ({ data, error: null }))
        .catch((err) => ({ data: null, error: getErrorMessage(err) })),
      getYarnClusterStatus()
        .then((data) => ({ data, error: null }))
        .catch((err) => ({ data: null, error: getErrorMessage(err) })),
    ])

    status.value = hdfsResult.data
    error.value = hdfsResult.error
    yarnStatus.value = yarnResult.data
    yarnError.value = yarnResult.error
    lastLoadedAt.value = new Date().toISOString()
    loading.value = false
  }

  async function refresh() {
    await fetchStatus()
  }

  return {
    status,
    yarnStatus,
    loading,
    error,
    yarnError,
    lastLoadedAt,
    isAvailable,
    fetchStatus,
    refresh,
  }
})
