<template>
  <div class="app-shell">
    <AppHeader />
    <main class="app-main">
      <slot />
    </main>
    <AppFooter />
  </div>
</template>

<script setup lang="ts">
import AppFooter from '@/components/layout/AppFooter.vue'
import AppHeader from '@/components/layout/AppHeader.vue'
</script>

<style scoped>
.app-shell {
  min-height: 100vh;
  background: #eef2f7;
}

.app-main {
  width: min(1180px, calc(100% - 32px));
  min-height: calc(100vh - 170px);
  margin: 0 auto;
  padding: 28px 0 40px;
}
</style>
