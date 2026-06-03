<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()

const navGroups = [
  {
    label: '集群概览',
    links: [
      { label: '集群状态', to: '/cluster' },
      { label: '性能对比', to: '/benchmark' },
    ],
  },
  {
    label: 'HDFS 管理',
    links: [
      { label: '文件浏览', to: '/files' },
      { label: '目录分析', to: '/files/analysis' },
      { label: '文件操作', to: '/file-operations' },
    ],
  },
  {
    label: '任务与分析',
    links: [
      { label: 'Spark 作业', to: '/spark' },
      { label: '日志分析', to: '/log-analysis' },
      { label: '历史趋势', to: '/metadata/history' },
    ],
  },
]

const activeGroupLabel = computed(() => {
  return navGroups.find((group) => group.links.some((link) => route.path === link.to))?.label
})
</script>

<template>
  <header class="app-header">
    <RouterLink class="brand" to="/cluster" aria-label="返回集群状态首页">
      <span class="brand-mark" aria-hidden="true">H</span>
      <span>
        <span class="brand-kicker">HDFS Manager</span>
        <strong>大数据文件管理与元信息分析系统</strong>
      </span>
    </RouterLink>

    <nav class="nav-groups" aria-label="主导航">
      <div
        v-for="group in navGroups"
        :key="group.label"
        class="nav-group"
        :class="{ 'is-active': activeGroupLabel === group.label }"
      >
        <button class="nav-group-trigger" type="button">
          {{ group.label }}
          <span aria-hidden="true">⌄</span>
        </button>
        <div class="nav-menu">
          <RouterLink v-for="link in group.links" :key="link.to" :to="link.to">
            {{ link.label }}
          </RouterLink>
        </div>
      </div>
    </nav>
  </header>
</template>

<style scoped>
.app-header {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  border-bottom: 1px solid #dbe4ef;
  padding: 14px max(24px, calc((100vw - 1240px) / 2));
  color: #172554;
  background: rgb(248 250 252 / 94%);
  backdrop-filter: blur(14px);
}

.brand {
  display: inline-flex;
  align-items: center;
  min-width: 0;
  gap: 14px;
  color: inherit;
  text-decoration: none;
}

.brand-mark {
  display: inline-grid;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  place-items: center;
  border: 1px solid #b7c7dd;
  border-radius: 6px;
  color: #1e40af;
  background: #ffffff;
  font-weight: 900;
}

.brand-kicker {
  display: block;
  margin-bottom: 2px;
  color: #3b5f96;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.16em;
  text-transform: uppercase;
}

.brand strong {
  display: block;
  overflow: hidden;
  color: #172554;
  font-size: 17px;
  line-height: 1.3;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.nav-groups {
  display: flex;
  flex: 0 0 auto;
  gap: 10px;
}

.nav-group {
  position: relative;
}

.nav-group-trigger {
  min-height: 40px;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  border: 1px solid transparent;
  border-radius: 999px;
  padding: 0 16px;
  color: #475569;
  background: transparent;
  font: inherit;
  font-size: 14px;
  font-weight: 800;
  cursor: pointer;
  transition:
    border-color 180ms ease,
    color 180ms ease,
    background 180ms ease,
    box-shadow 180ms ease;
}

.nav-group:hover .nav-group-trigger,
.nav-group:focus-within .nav-group-trigger,
.nav-group.is-active .nav-group-trigger {
  border-color: #bfdbfe;
  color: #1e40af;
  background: #eff6ff;
  box-shadow: 0 8px 18px rgb(30 64 175 / 10%);
}

.nav-menu {
  position: absolute;
  top: calc(100% + 10px);
  right: 0;
  min-width: 148px;
  display: grid;
  gap: 4px;
  border: 1px solid #dbe4ef;
  border-radius: 14px;
  padding: 8px;
  background: #ffffff;
  box-shadow: 0 18px 40px rgb(15 23 42 / 14%);
  opacity: 0;
  pointer-events: none;
  transform: translateY(-6px);
  transition:
    opacity 160ms ease,
    transform 160ms ease;
}

.nav-group:hover .nav-menu,
.nav-group:focus-within .nav-menu {
  opacity: 1;
  pointer-events: auto;
  transform: translateY(0);
}

.nav-menu a {
  display: flex;
  align-items: center;
  border-radius: 10px;
  padding: 10px 12px;
  color: #475569;
  text-decoration: none;
  font-size: 14px;
  font-weight: 800;
  white-space: nowrap;
  transition:
    color 180ms ease,
    background 180ms ease;
}

.nav-menu a:hover,
.nav-menu a.router-link-active {
  color: #1e40af;
  background: #eff6ff;
}

@media (max-width: 720px) {
  .app-header {
    align-items: flex-start;
    flex-direction: column;
    padding: 14px 16px;
  }

  .brand strong {
    white-space: normal;
  }

  .nav-groups {
    width: 100%;
    flex-wrap: wrap;
  }

  .nav-menu {
    right: auto;
    left: 0;
  }
}
</style>

