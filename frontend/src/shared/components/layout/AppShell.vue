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
  width: min(1200px, calc(100% - 40px));
  min-height: calc(100dvh - 154px);
  margin: 0 auto;
  padding: 28px 0 44px;
}

@media (max-width: 720px) {
  .app-main {
    width: min(100% - 24px, 1200px);
    padding-top: 18px;
  }
}
</style>
