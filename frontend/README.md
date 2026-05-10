# 前端项目说明

本目录是大数据文件管理与元信息分析系统的前端应用，基于 Vue 3、TypeScript、Vite、Pinia 和 Vue Router 构建。

## 功能范围

当前前端已实现 HDFS 集群状态页面：

- 查看 NameNode 地址、访问用户和采集时间
- 展示集群总容量、HDFS 已用、剩余容量和 DataNode 数量
- 展示 DataNode 节点状态、HDFS 使用率、容量指标、连接数和最后更新时间
- 支持手动刷新集群状态
- 初次加载和刷新期间展示骨架屏

## 本地开发

```bash
npm install
npm run dev
```

常用检查命令：

```bash
npm run type-check
npm run lint
npm run format
```

## 目录结构

```text
src/
  app/                    # 应用入口和全局样式
  features/cluster-status # HDFS 集群状态业务模块
  router/                 # 前端路由
  shared/                 # 共享 API、组件、类型和工具
```

## 核心页面

- **路由：** `/cluster`
- **页面位置：** `src/features/cluster-status/views/ClusterStatusView.vue`
- **状态管理：** `src/features/cluster-status/stores/clusterStatus.ts`
- **接口封装：** `src/features/cluster-status/api/clusterApi.ts`
- **类型定义：** `src/features/cluster-status/types/cluster.ts`

## 接口依赖

集群状态页调用后端接口：

- `GET /cluster/hdfs/status`

前端通过 `src/shared/api/request.ts` 中的 Axios 实例发起请求。后端地址配置以 Vite 环境变量和项目本地配置为准，不应将个人本地或远程 Hadoop 连接信息提交到仓库。

## 文档索引

更细的页面和组件说明见：

- `../docs/pages/README.md`
- `../docs/components/README.md`

新增页面或组件时，请同步更新对应文档。
