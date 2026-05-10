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
  padding: 16px max(20px, calc((100vw - 1200px) / 2));
  color: #f8fafc;
  background: linear-gradient(135deg, #0b1530 0%, #173a83 55%, #1e40af 100%);
  box-shadow: 0 14px 38px rgb(15 23 42 / 16%);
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
  width: 44px;
  height: 44px;
  place-items: center;
  border: 1px solid rgb(255 255 255 / 28%);
  border-radius: 14px;
  color: #bfdbfe;
  background: rgb(255 255 255 / 10%);
  font-weight: 900;
  box-shadow: inset 0 1px 0 rgb(255 255 255 / 18%);
}

.brand-kicker {
  display: block;
  margin-bottom: 2px;
  color: #bfdbfe;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.14em;
  text-transform: uppercase;
}

.brand strong {
  display: block;
  overflow: hidden;
  color: #ffffff;
  font-size: 18px;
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
  min-height: 44px;
  display: inline-flex;
  align-items: center;
  border: 1px solid rgb(255 255 255 / 24%);
  border-radius: 999px;
  padding: 0 18px;
  color: #dbeafe;
  text-decoration: none;
  transition:
    background-color 180ms ease,
    color 180ms ease,
    border-color 180ms ease;
}

.nav-links a:hover,
.nav-links a.router-link-active {
  border-color: rgb(255 255 255 / 48%);
  color: #ffffff;
  background: rgb(255 255 255 / 14%);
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
