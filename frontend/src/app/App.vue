<template>
  <AppShell>
    <RouterView v-slot="{ Component }">
      <KeepAlive>
        <component :is="Component" />
      </KeepAlive>
    </RouterView>
  </AppShell>
</template>

<script setup lang="ts">
import { RouterView } from 'vue-router'
import AppShell from '@/shared/components/layout/AppShell.vue'
</script>
