# HDFS 大数据文件管理与元信息分析系统

大数据文件管理与元信息分析系统，提供 HDFS 文件浏览、日志分析、性能对比、集群监控等功能。

## 技术栈

### 后端
- **Java 17** + **Spring Boot 3.x**
- **Hadoop 3.3.6** (HDFS Client)
- **HBase 2.x** (元数据存储)
- **Spark 3.x** (分布式日志分析)
- **Maven** (构建工具)

### 前端
- **Vue 3** + **TypeScript**
- **Vite** (构建工具)
- **ECharts** (数据可视化)
- **Axios** (HTTP 客户端)

## 系统架构

```
┌─────────────┐
│   浏览器     │
└──────┬──────┘
       │ HTTP
┌──────▼──────────────────────────────────────┐
│  Frontend (Vue3 + Vite)                      │
│  - 文件浏览、日志分析、性能对比、集群监控    │
└──────┬──────────────────────────────────────┘
       │ REST API
┌──────▼──────────────────────────────────────┐
│  Backend (Spring Boot)                       │
│  - HDFS 操作                                 │
│  - 在线日志分析                              │
│  - Spark 作业管理                            │
│  - HBase 元数据存储                          │
└──┬────┬────┬─────────────────────────────────┘
   │    │    │
   │    │    │ SSH
   │    │    └──────────────────┐
   │    │                       │
   │    │ HBase Client    ┌─────▼─────┐
   │    └─────────────────►  Spark     │
   │                      │  Submit    │
   │ HDFS Client          └─────┬─────┘
   │                            │
┌──▼──────────────────────┐    │ YARN
│  Hadoop Cluster         │    │
│  ┌──────┐  ┌──────┐    │◄───┘
│  │ HDFS │  │ YARN │    │
│  └──────┘  └──────┘    │
│  ┌──────┐  ┌──────┐    │
│  │HBase │  │  ZK  │    │
│  └──────┘  └──────┘    │
└─────────────────────────┘
```

## 前置要求

### 本地开发环境
- **JDK 17+** (后端编译运行)
- **Maven 3.8+** (后端依赖管理)
- **Node.js 20.19+ / 22.12+** (前端构建)
- **pnpm / npm / yarn** (前端包管理器)

### 远程 Hadoop 集群（必须）
- **Hadoop 3.x** (HDFS + YARN)
- **HBase 2.x** (元数据存储，可选)
- **Spark 3.x** (分布式日志分析，可选)
- **ZooKeeper** (HBase 依赖，可选)

### 网络要求
- 本地开发机器能访问 Hadoop 集群的以下端口：
  - HDFS NameNode: **8020** (RPC)
  - YARN ResourceManager: **8088** (REST API)
  - HBase ZooKeeper: **2181** (可选)
- 如果使用 SSH 模式提交 Spark 作业，需要 SSH 访问权限

## 配置说明

### 1. hosts 文件配置

**Windows:** `C:\Windows\System32\drivers\etc\hosts`

**Linux/Mac:** `/etc/hosts`

添加 Hadoop 集群节点映射：
```
<集群IP>  master
<集群IP>  slave1
<集群IP>  slave2
```

例如：
```
43.xxx.xxx.xxx  master
```

### 2. 后端配置

#### 方式一：环境变量配置（推荐）

在 IDE 或启动脚本中设置环境变量：

**核心配置（必须）：**
```bash
# HDFS 配置
HDFS_DEFAULT_FS=hdfs://master:8020
HDFS_USER=hadoop

# YARN 配置
YARN_RM_REST_URL=http://master:8088
```

**HBase 配置（可选）：**
```bash
HBASE_ENABLED=true
HBASE_ZK_QUORUM=master
HBASE_ZK_PORT=2181
HBASE_NAMESPACE=hdfs_meta
```

**Spark 配置（可选）：**
```bash
# Spark 提交模式：ssh 或 local
SPARK_SUBMIT_MODE=ssh
SPARK_ENABLED=true

# SSH 模式配置
SPARK_REMOTE_HOST=master
SPARK_REMOTE_PORT=22
SPARK_REMOTE_USER=ubuntu
SPARK_REMOTE_PRIVATE_KEY_PATH=/path/to/your/private-key.pem
SPARK_REMOTE_RUN_AS_USER=hadoop

# Spark 作业配置
SPARK_JOB_JAR=hdfs://master:8020/spark-jars/hdfs-analysis-spark-1.0.0.jar
SPARK_MASTER=yarn
SPARK_DEPLOY_MODE=cluster
SPARK_NUM_EXECUTORS=2
SPARK_EXECUTOR_MEMORY=1g
SPARK_EXECUTOR_CORES=2
```

#### 方式二：修改 application.yml

直接修改 `backend/src/main/resources/application.yml` 文件中的默认值。

**注意：不要将敏感信息（如私钥路径、集群地址）提交到 Git！**

### 3. 前端配置

在 `frontend/` 目录下创建 `.env.local` 文件（可选）：

```bash
# 开发服务器配置
VITE_DEV_HOST=127.0.0.1
VITE_DEV_PORT=5173

# 后端 API 代理（默认已配置）
VITE_API_PROXY_TARGET=http://localhost:18080
```

**注意：`.env.local` 已在 `.gitignore` 中，不会被提交。**

### 4. SSH 私钥配置（Spark SSH 模式）

如果使用 SSH 模式提交 Spark 作业：

1. 将私钥文件放到本地（如：`~/.ssh/tencent_server_home.pem`）
2. 设置环境变量 `SPARK_REMOTE_PRIVATE_KEY_PATH` 指向该文件
3. 确保私钥权限正确（Linux/Mac: `chmod 600`）
4. 确保远程服务器上有对应的公钥

### 5. Spark JAR 包准备

#### 编译 Spark 作业
```bash
cd spark-jobs
mvn clean package
```

生成的 JAR 包位于：`spark-jobs/target/hdfs-analysis-spark-1.0.0.jar`

#### 上传到 HDFS
```bash
hdfs dfs -mkdir -p /spark-jars
hdfs dfs -put spark-jobs/target/hdfs-analysis-spark-1.0.0.jar /spark-jars/
```

#### 上传 Spark 依赖归档（可选，加速启动）
```bash
# 在 Spark 安装目录下
cd $SPARK_HOME
zip -r spark-libs.zip jars/*
hdfs dfs -mkdir -p /spark-archives
hdfs dfs -put spark-libs.zip /spark-archives/spark-libs.tar.gz
```

然后设置环境变量：
```bash
SPARK_YARN_ARCHIVE=hdfs://master:8020/spark-archives/spark-libs.tar.gz
```

### 6. HBase 表初始化（可选）

如果启用了 HBase，系统会自动创建所需的表和列族：

- **命名空间**: `hdfs_meta`
- **表**:
  - `logLevelStat` - 日志级别分析历史
  - `benchmarkResult` - 性能对比历史

如果需要手动创建：
```bash
hbase shell

# 创建命名空间
create_namespace 'hdfs_meta'

# 创建表
create 'hdfs_meta:logLevelStat', {NAME => 'stat', VERSIONS => 1}
create 'hdfs_meta:benchmarkResult', {NAME => 'result', VERSIONS => 1}
```

## 启动步骤

### 1. 启动后端

```bash
cd backend
mvn clean install -DskipTests
mvn spring-boot:run
```

或者在 IDE 中运行 `HdfsManagerApplication` 主类。

**默认端口**: `http://localhost:18080`

**API 基础路径**: `/api`

**健康检查**: `http://localhost:18080/api/actuator/health` (如果启用了 Actuator)

### 2. 启动前端

```bash
cd frontend
npm install
npm run dev
```

**访问地址**: `http://localhost:5173`

### 3. 验证启动

访问前端页面，检查：

- ✅ **集群状态**页面能正常显示 HDFS/YARN 信息
- ✅ **文件管理**页面能浏览 HDFS 目录
- ✅ **日志分析**页面能提交 Spark 作业（如果配置了 Spark）
- ✅ **性能对比**页面能运行对比测试

## 构建部署

### 后端打包

```bash
cd backend
mvn clean package -DskipTests
```

生成的 JAR 包：`backend/target/hdfs-manager-0.0.1-SNAPSHOT.jar`

### 前端打包

```bash
cd frontend
npm run build
```

生成的静态文件：`frontend/dist/`

### 部署方式

#### 方式一：独立部署

**后端**:
```bash
java -jar backend/target/hdfs-manager-0.0.1-SNAPSHOT.jar \
  --HDFS_DEFAULT_FS=hdfs://master:8020 \
  --HDFS_USER=hadoop \
  --YARN_RM_REST_URL=http://master:8088
```

**前端**: 使用 Nginx 托管 `frontend/dist/` 目录

**Nginx 配置示例**:
```nginx
server {
    listen 80;
    server_name your-domain.com;
    
    root /path/to/frontend/dist;
    index index.html;
    
    location / {
        try_files $uri $uri/ /index.html;
    }
    
    location /api {
        proxy_pass http://localhost:18080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
    }
}
```

#### 方式二：Docker 部署（TODO）

Docker 配置文件待添加。

## 功能模块

### 1. 集群状态监控
- HDFS 容量、使用率、数据节点状态
- YARN 资源使用、节点健康状态
- 实时刷新集群指标

### 2. 文件管理
- HDFS 文件浏览（支持多级目录）
- 文件上传/下载/删除/重命名
- 目录创建
- 文件详情查看（大小、修改时间、权限、副本数）

### 3. 目录分析
- 统计目录下文件数量、总大小
- 文件类型分布分析
- 大文件 Top N 排行
- 可视化图表展示

### 4. 日志分析
- **在线分析**: 读取日志文件尾部快速分析（秒级）
- **Spark 分析**: 提交分布式作业完整分析（分钟级）
- 日志级别统计（INFO/WARN/ERROR/DEBUG/TRACE）
- 时间序列分析（按时间分桶）
- 时间戳解析质量评估
- 历史记录查询

### 5. 性能对比
- 单机 vs Spark 分布式性能对比
- 可配置采样大小
- 加速比计算
- 历史对比记录

## 常见问题

### 1. 连接 HDFS 失败

**问题**: `java.net.UnknownHostException: master`

**解决**:
- 检查 hosts 文件是否正确配置了 `master` 的 IP 映射
- 确认网络能 ping 通集群节点
- 检查防火墙是否开放 8020 端口

### 2. Spark 作业提交失败

**问题**: SSH 连接失败或私钥权限错误

**解决**:
- 确认 `SPARK_REMOTE_PRIVATE_KEY_PATH` 路径正确
- Linux/Mac 下检查私钥权限: `chmod 600 /path/to/key.pem`
- 确认私钥对应的公钥已添加到远程服务器的 `~/.ssh/authorized_keys`
- 尝试手动 SSH 登录验证: `ssh -i /path/to/key.pem ubuntu@master`

### 3. HBase 连接失败

**问题**: `org.apache.hadoop.hbase.ZooKeeperConnectionException`

**解决**:
- 检查 ZooKeeper 服务是否运行
- 确认 `HBASE_ZK_QUORUM` 和 `HBASE_ZK_PORT` 配置正确
- 检查防火墙是否开放 2181 端口
- 如果不需要 HBase，可设置 `HBASE_ENABLED=false`

### 4. YARN 状态查询失败

**问题**: YARN REST API 无法访问

**解决**:
- 确认 ResourceManager 的 8088 端口可访问
- 检查 `YARN_RM_REST_URL` 配置是否正确
- 访问 `http://master:8088/cluster` 验证 YARN Web UI

### 5. 前端代理错误

**问题**: 前端调用后端 API 失败

**解决**:
- 确认后端已启动并监听 18080 端口
- 检查 `vite.config.ts` 中的代理配置
- 查看浏览器控制台和网络请求详情

### 6. Spark 作业一直 RUNNING

**问题**: Spark 作业长时间不完成

**解决**:
- 检查 YARN ResourceManager 的作业列表
- 查看 Spark 作业日志: `yarn logs -applicationId <app_id>`
- 确认 YARN 集群有足够资源
- 调整 Spark 资源配置（executor 数量、内存）

## 开发指南

### 后端开发

```bash
cd backend
mvn spring-boot:run
```

修改代码后会自动重启（Spring Boot DevTools）。

### 前端开发

```bash
cd frontend
npm run dev
```

Vite 提供热更新，修改代码后浏览器自动刷新。

### 代码格式化

**后端**: 使用 IDE 的 Java 格式化工具

**前端**:
```bash
cd frontend
npm run format  # Prettier 格式化
npm run lint    # ESLint 检查并修复
```

## 项目结构

```
big-data-file-management-and-metadata-analysis-system/
├── backend/                    # 后端 Spring Boot 应用
│   ├── src/main/java/
│   │   └── com/hdfsmanager/
│   │       ├── cluster/       # 集群状态监控
│   │       ├── hdfs/          # HDFS 文件操作
│   │       ├── loganalysis/   # 日志分析
│   │       ├── benchmark/     # 性能对比
│   │       ├── spark/         # Spark 作业管理
│   │       ├── metadata/      # HBase 元数据
│   │       └── config/        # 配置类
│   └── src/main/resources/
│       ├── application.yml    # 主配置文件
│       └── hadoop/            # Hadoop 配置文件
├── frontend/                   # 前端 Vue3 应用
│   ├── src/
│   │   ├── features/          # 功能模块
│   │   │   ├── cluster-state/ # 集群状态
│   │   │   ├── hdfs-file-query/ # 文件管理
│   │   │   ├── directory-analysis/ # 目录分析
│   │   │   ├── spark-jobs/    # 日志分析
│   │   │   └── benchmark/     # 性能对比
│   │   ├── router/            # 路由配置
│   │   └── shared/            # 共享组件/工具
│   └── vite.config.ts         # Vite 配置
├── spark-jobs/                 # Spark 分析作业
│   └── src/main/java/
│       └── com/hdfsmanager/spark/
│           └── LogLevelAnalysisJob.java
└── README.md                   # 本文档
```

## 许可证

[待添加]

## 贡献指南

[待添加]

## 联系方式

[待添加]
