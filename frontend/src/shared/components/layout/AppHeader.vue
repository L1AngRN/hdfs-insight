<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()

const navLinks = [
  { label: '集群状态', to: '/cluster' },
  { label: '文件管理', to: '/files' },
  { label: '目录分析', to: '/files/analysis' },
  { label: '日志分析', to: '/log-analysis' },
  { label: '性能对比', to: '/benchmark' },
]

const activeNavPath = computed(() => {
  return navLinks
    .filter((link) => route.path === link.to || route.path.startsWith(`${link.to}/`))
    .sort((left, right) => right.to.length - left.to.length)[0]?.to
})

function isNavLinkActive(linkPath: string): boolean {
  return activeNavPath.value === linkPath
}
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

    <nav class="nav-links" aria-label="主导航">
      <RouterLink
        v-for="link in navLinks"
        :key="link.to"
        :to="link.to"
        :class="{ 'is-active': isNavLinkActive(link.to) }"
      >
        {{ link.label }}
      </RouterLink>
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

.nav-links {
  display: flex;
  flex: 0 0 auto;
  gap: 10px;
}

.nav-links a {
  min-height: 40px;
  display: inline-flex;
  align-items: center;
  border: 1px solid transparent;
  border-radius: 999px;
  padding: 0 16px;
  color: #475569;
  text-decoration: none;
  font-size: 14px;
  font-weight: 800;
  white-space: nowrap;
  transition:
    border-color 180ms ease,
    color 180ms ease,
    background 180ms ease,
    box-shadow 180ms ease;
}

.nav-links a:hover,
.nav-links a.is-active {
  border-color: #bfdbfe;
  color: #1e40af;
  background: #eff6ff;
  box-shadow: 0 8px 18px rgb(30 64 175 / 10%);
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

  .nav-links {
    width: 100%;
    flex-wrap: wrap;
  }
}
</style>
