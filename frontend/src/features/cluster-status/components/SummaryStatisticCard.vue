<template>
  <article class="summary-card" :class="`summary-card--${status}`">
    <div class="summary-indicator" aria-hidden="true"></div>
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
  position: relative;
  min-height: 126px;
  padding: 18px;
  border: 1px solid #d5deeb;
  border-radius: 8px;
  background: #ffffff;
  box-shadow: 0 10px 28px rgb(15 23 42 / 5%);
}

.summary-indicator {
  width: 28px;
  height: 3px;
  margin-bottom: 16px;
  background: #2563eb;
}

.summary-title,
.summary-subtitle {
  margin: 0;
  color: #51657d;
}

.summary-title {
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.summary-value {
  display: block;
  margin: 10px 0 8px;
  color: #0f172a;
  font-size: clamp(25px, 3vw, 32px);
  line-height: 1;
}

.summary-subtitle {
  font-size: 13px;
  font-weight: 700;
}

.summary-card--success .summary-indicator {
  background: #15803d;
}

.summary-card--warning .summary-indicator {
  background: #d97706;
}

.summary-card--danger .summary-indicator {
  background: #dc2626;
}
</style>
