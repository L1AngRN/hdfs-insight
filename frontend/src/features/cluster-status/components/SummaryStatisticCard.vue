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
  min-height: 136px;
  overflow: hidden;
  padding: 20px;
  border: 1px solid rgb(148 163 184 / 22%);
  border-radius: 22px;
  background: linear-gradient(180deg, rgb(255 255 255 / 96%), rgb(248 250 252 / 92%));
  box-shadow: 0 18px 48px rgb(15 23 42 / 8%);
}

.summary-card::after {
  position: absolute;
  inset: auto -30px -42px auto;
  width: 92px;
  height: 92px;
  border-radius: 999px;
  background: rgb(59 130 246 / 12%);
  content: '';
}

.summary-indicator {
  width: 34px;
  height: 4px;
  margin-bottom: 18px;
  border-radius: 999px;
  background: #2563eb;
}

.summary-title,
.summary-subtitle {
  margin: 0;
  color: #64748b;
}

.summary-title {
  font-size: 13px;
  font-weight: 800;
  letter-spacing: 0.04em;
}

.summary-value {
  display: block;
  margin: 10px 0 8px;
  color: #0f172a;
  font-size: clamp(26px, 3vw, 34px);
  line-height: 1;
}

.summary-subtitle {
  font-size: 13px;
  font-weight: 700;
}

.summary-card--success .summary-indicator {
  background: #16a34a;
}

.summary-card--warning .summary-indicator {
  background: #f59e0b;
}

.summary-card--danger .summary-indicator {
  background: #dc2626;
}

.summary-card--success::after {
  background: rgb(22 163 74 / 12%);
}

.summary-card--warning::after {
  background: rgb(245 158 11 / 14%);
}

.summary-card--danger::after {
  background: rgb(220 38 38 / 12%);
}
</style>
