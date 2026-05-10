<template>
  <header class="app-header">
    <div>
      <p class="eyebrow">HDFS Manager</p>
      <h1>大数据文件管理与元信息分析系统</h1>
    </div>
    <nav class="nav-links" aria-label="主导航">
      <RouterLink to="/cluster">集群状态</RouterLink>
    </nav>
  </header>
</template>

<style scoped>
.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 24px 32px;
  color: #f8fafc;
  background: linear-gradient(135deg, #0f172a, #1d4ed8);
}

.eyebrow {
  margin: 0 0 6px;
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.14em;
  text-transform: uppercase;
  color: #bfdbfe;
}

h1 {
  margin: 0;
  font-size: 24px;
  line-height: 1.3;
}

.nav-links {
  display: flex;
  gap: 12px;
}

.nav-links a {
  padding: 8px 14px;
  border: 1px solid rgb(255 255 255 / 28%);
  border-radius: 999px;
  color: #f8fafc;
  text-decoration: none;
}

.nav-links a.router-link-active {
  background: rgb(255 255 255 / 18%);
}

@media (max-width: 720px) {
  .app-header {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
