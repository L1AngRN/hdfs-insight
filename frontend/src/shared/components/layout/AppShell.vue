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
import AppFooter from '@/shared/components/layout/AppFooter.vue'
import AppHeader from '@/shared/components/layout/AppHeader.vue'
</script>

<style scoped>
.app-shell {
  min-height: 100dvh;
}

.app-main {
  width: min(1240px, calc(100% - 48px));
  min-height: calc(100dvh - 146px);
  margin: 0 auto;
  padding: 32px 0 46px;
}

@media (max-width: 720px) {
  .app-main {
    width: min(100% - 24px, 1240px);
    padding-top: 20px;
  }
}
</style>
