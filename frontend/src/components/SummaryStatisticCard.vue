<template>
  <article class="summary-card" :class="`summary-card--${status}`">
    <p class="summary-title">{{ title }}</p>
    <strong class="summary-value">{{ value }}</strong>
    <p v-if="subtitle" class="summary-subtitle">{{ subtitle }}</p>
  </article>
</template>

<script setup lang="ts">
withDefaults(
  defineProps<{
    title: string
    value: string | number
    subtitle?: string
    status?: 'normal' | 'success' | 'warning' | 'danger'
  }>(),
  {
    subtitle: '',
    status: 'normal',
  },
)
</script>

<style scoped>
.summary-card {
  padding: 20px;
  border: 1px solid #e2e8f0;
  border-radius: 18px;
  background: #ffffff;
  box-shadow: 0 14px 35px rgb(15 23 42 / 8%);
}

.summary-title,
.summary-subtitle {
  margin: 0;
  color: #64748b;
}

.summary-title {
  font-size: 14px;
  font-weight: 700;
}

.summary-value {
  display: block;
  margin: 10px 0 8px;
  color: #0f172a;
  font-size: 28px;
  line-height: 1.1;
}

.summary-card--success {
  border-color: #bbf7d0;
}

.summary-card--warning {
  border-color: #fde68a;
}

.summary-card--danger {
  border-color: #fecaca;
}
</style>
