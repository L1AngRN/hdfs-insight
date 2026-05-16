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
      <RouterLink to="/cluster">集群状态</RouterLink>
      <RouterLink to="/files">文件浏览</RouterLink>
      <RouterLink to="/files/analysis">目录分析</RouterLink>
      <RouterLink to="/log-analysis">日志分析</RouterLink>
      <RouterLink to="/file-operations">文件操作</RouterLink>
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
  gap: 6px;
}

.nav-links a {
  min-height: 40px;
  display: inline-flex;
  align-items: center;
  border-bottom: 2px solid transparent;
  padding: 0 4px;
  color: #475569;
  text-decoration: none;
  font-size: 14px;
  font-weight: 800;
  transition:
    border-color 180ms ease,
    color 180ms ease;
}

.nav-links a:hover,
.nav-links a.router-link-active {
  border-color: #1e40af;
  color: #1e40af;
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
}
</style>

