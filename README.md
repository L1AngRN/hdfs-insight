# HDFS 大数据文件管理与元信息分析系统

面向 Hadoop 集群的一站式 Web 管理与分析平台。系统把原本散落在命令行、Web UI 和脚本中的 HDFS 运维与数据分析工作，收敛到一个统一的浏览器界面中：既能做常规的文件管理与集群巡检，也能一键把日志分析任务下发到 Spark on YARN 上分布式执行，并把每次分析的结果沉淀到 HBase 中形成可追溯的历史。

---

## 技术栈

**后端**

![Java](https://img.shields.io/badge/Java-11-007396?style=flat-square&logo=openjdk&logoColor=white) ![Spring Boot](<https://img.shields.io/badge/Spring%20Boot-2.7.18-6DB33F?style=flat-square&logo=springboot&logoColor=white>) ![Hadoop](<https://img.shields.io/badge/Hadoop%20Client-3.3.6-66CCFF?style=flat-square&logo=apachehadoop&logoColor=black>) ![HBase](<https://img.shields.io/badge/HBase%20Client-2.5.10-BB2222?style=flat-square&logo=apache&logoColor=white>) ![YARN](<https://img.shields.io/badge/YARN-REST%20API-1F6FEB?style=flat-square&logo=apache&logoColor=white>) ![Spark](<https://img.shields.io/badge/Apache%20Spark-3.5.8-E25A1C?style=flat-square&logo=apachespark&logoColor=white>) ![Spark on YARN](<https://img.shields.io/badge/Spark%20on%20YARN-cluster%20mode-E25A1C?style=flat-square&logo=apache&logoColor=white>) ![Vue](https://img.shields.io/badge/Vue-3.5-4FC08D?style=flat-square&logo=vuedotjs&logoColor=white) ![TypeScript](https://img.shields.io/badge/TypeScript-6.x-3178C6?style=flat-square&logo=typescript&logoColor=white) ![Vite](https://img.shields.io/badge/Vite-8.x-646CFF?style=flat-square&logo=vite&logoColor=white) ![Pinia](https://img.shields.io/badge/Pinia-3.x-FFD859?style=flat-square&logo=vuedotjs&logoColor=black) ![Vue Router](<https://img.shields.io/badge/Vue%20Router-5.x-42B883?style=flat-square&logo=vuedotjs&logoColor=white>) ![ECharts](https://img.shields.io/badge/ECharts-6.x-AA344D?style=flat-square&logo=apacheecharts&logoColor=white) ![Axios](https://img.shields.io/badge/Axios-1.x-5A29E4?style=flat-square&logo=axios&logoColor=white) 

---

## 核心功能

### 集群状态监控

- HDFS 总容量、已用容量、剩余容量与使用率一览
- DataNode 在线／离线状态、各节点存储明细
- 通过 YARN ResourceManager REST API 获取 NodeManager 健康状态与资源占用
- NameNode 与 ResourceManager 连通性探测，异常时给出明确的失败原因而非空白页面

### HDFS 文件管理

- 多级目录浏览与面包屑导航
- 上传（支持最大 2 GB 单文件）、下载、删除、重命名、移动
- 文件覆盖写入与文本追加写入
- 目录创建
- 文件与目录详情：大小、修改时间、权限、属主、副本数、块大小
- 目录内容汇总（文件数、目录数、总占用空间）

### 文件块分布分析

- 针对单个文件查询其 Block 在集群中的实际分布
- 展示每个块的偏移、长度与所在 DataNode，直观呈现 HDFS 的分块与副本机制

### 目录分析

- 以**异步任务**方式执行，提交后立即返回任务 ID，可轮询进度，避免大目录扫描阻塞请求
- 文件数量、总大小统计
- 文件类型分布
- 大文件 Top N 排行
- 结果以 ECharts 图表呈现

### 日志分析（双引擎）

系统提供两条互补的分析路径，用户可按数据规模与响应要求自由选择：

- **在线快速分析**：直接读取日志文件尾部样本，秒级返回，适合快速定位与预览
- **Spark 分布式分析**：把作业提交到 Spark on YARN 完整扫描全量数据，适合大规模日志

分析能力包括：

- 日志级别统计（INFO / WARN / ERROR / DEBUG / TRACE）
- 时间序列分析（按时间分桶聚合）
- 时间戳解析质量评估——统计可解析／不可解析行数，让结果的可信度本身可被度量
- Spark 作业全生命周期管理：提交、状态查询、stdout/stderr 尾部日志查看、取消运行中的作业、历史作业列表

### 性能对比（单机 vs 分布式）

- 对同一份日志数据，分别用单机方式和 Spark 分布式方式执行相同的分析任务
- 可配置采样大小，控制对比规模
- 自动计算耗时差异与加速比
- 对比结果可持久化，支持多次实验的横向比较

这一模块使系统不仅是一个管理工具，也是一个**可复现的分布式计算效果验证平台**——分布式的收益不再靠口述，而是有数据支撑。

### HBase 元数据历史

- 日志级别分析结果与性能对比结果自动写入 HBase
- 按文件路径 + 时间维度检索历史快照
- 支持对同一份数据在不同时间点的分析结果做纵向追踪

---

## 项目亮点

**完整覆盖大数据技术栈的真实协作场景**
HDFS 负责存储、YARN 负责调度、Spark 负责计算、HBase 负责元数据沉淀，四者不是孤立演示，而是在同一条业务链路上真实串联。

**双引擎分析设计**
在线分析与分布式分析并存，前者保证交互体验，后者保证处理能力。用户无需在"快"和"全"之间做一次性妥协，而是按场景切换。

**分布式收益可量化**
内置的性能对比模块把"为什么要用 Spark"这个问题转化为可运行、可复现、可展示的实验结果。

**分析结果可追溯**
每次分析都在 HBase 中留下带时间戳的快照，历史结果可回溯查询，而不是随页面刷新而消失。

**面向大目录与大文件的工程化处理**
目录分析采用异步任务模型并对扫描范围设边界，Spark 作业设置超时与自动清理，避免单次请求拖垮服务或在 YARN 上留下僵尸作业。

**优雅降级而非硬性依赖**
HBase 与 Spark 均可独立开关。在缺少可选组件的环境中，系统核心的文件管理与集群监控功能依然完整可用，相关接口按条件装配自动隐藏。

**可观测的失败**
集群连通性、YARN 健康状态、Spark 提交前置检查均有显式校验，失败时返回结构化的错误信息与作业日志尾部内容，而不是让用户面对一个无声超时。

**统一的 API 契约与类型安全**
后端接口统一响应结构并由 SpringDoc 自动生成 OpenAPI 文档；前端全量 TypeScript，配合 ESLint / oxlint / Prettier 保证工程规范。

**灵活的部署适配**
关键参数（集群地址、用户、HBase 与 Spark 开关、执行器资源规格等）全部支持环境变量覆盖，同一份构建产物可适配不同集群环境。

---

## 系统架构

```
┌──────────────────────────────────────────────┐
│  Frontend (Vue 3 + TypeScript + Vite)        │
│  集群监控 · 文件管理 · 目录分析                │
│  日志分析 · 性能对比 · 历史记录                │
└──────────────────┬───────────────────────────┘
                   │ REST API
┌──────────────────▼───────────────────────────┐
│  Backend (Spring Boot)                        │
│  HDFS 操作 · 块分析 · 在线日志分析             │
│  Spark 作业管理 · HBase 元数据服务             │
└──┬────────────┬──────────────┬───────────────┘
   │            │              │ SSH 提交
   │ HDFS       │ HBase        │
   │ Client     │ Client   ┌───▼──────────┐
   │            │          │ spark-submit │
   │            │          └───┬──────────┘
┌──▼────────────▼──────────────▼───────────────┐
│  Hadoop Cluster                               │
│  HDFS  ·  YARN  ·  HBase  ·  ZooKeeper        │
└───────────────────────────────────────────────┘
```

---

## 模块划分

| 模块           | 说明                                              |
| -------------- | ------------------------------------------------- |
| `backend`    | Spring Boot 后端服务，提供 REST API               |
| `frontend`   | Vue 3 单页应用，提供可视化操作界面                |
| `spark-jobs` | 独立打包的 Spark 分布式分析作业，提交至 YARN 执行 |
