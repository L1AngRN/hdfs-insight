# HDFS Manager Backend

Spring Boot 后端服务，负责调用 Hadoop Java API，向前端提供 HDFS 集群状态、后续文件操作和元信息分析接口。

## 1. 技术栈

- Java 11
- Spring Boot 2.7.18
- Maven
- Hadoop Client 3.3.6
- Springdoc OpenAPI

## 2. 目录结构

基础包名：

```text
com.hdfsmanager
```

当前结构：

```text
src/main/java/com/hdfsmanager/
├── HdfsManagerApplication.java
├── common/
│   ├── api/
│   └── error/
├── config/
├── infrastructure/
│   └── hdfs/
├── health/
├── cluster/
└── util/
```

说明：

| 目录 | 作用 |
| --- | --- |
| `common/api` | 统一响应结构 |
| `common/error` | 错误码、业务异常、全局异常处理 |
| `config` | Hadoop/HDFS 配置 |
| `infrastructure/hdfs` | HDFS FileSystem 创建和底层访问封装 |
| `health` | 健康检查模块 |
| `cluster` | HDFS 集群状态模块 |
| `util` | 通用工具 |

## 3. 配置文件

提交到仓库：

```text
src/main/resources/application.yml
```

本地私有配置，不提交：

```text
src/main/resources/application-local.yml
```

首次本地运行时复制：

```powershell
Copy-Item src/main/resources/application.yml src/main/resources/application-local.yml
```

然后修改 `application-local.yml`：

```yaml
server:
  port: 8080
  servlet:
    context-path: /api

hdfs:
  default-fs: hdfs://<MASTER_PUBLIC_IP>:8020
  config-dir: classpath:hadoop
  user: hadoop
  connection-timeout-ms: 5000
  read-timeout-ms: 10000
```

`<MASTER_PUBLIC_IP>` 替换为 HDFS NameNode 所在服务器地址。

## 4. 启动

在 `backend` 目录执行：

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```

或在项目根目录执行：

```powershell
mvn -f backend/pom.xml spring-boot:run "-Dspring-boot.run.profiles=local"
```

默认服务地址：

```text
http://localhost:8080/api
```

如果本机 8080 被占用，修改 `application-local.yml` 的：

```yaml
server:
  port: 其他端口
```

## 5. 当前接口

健康检查：

```http
GET /api/health
```

HDFS 集群状态：

```http
GET /api/cluster/hdfs/status
```

Swagger：

```text
http://localhost:8080/api/swagger-ui/index.html
```

OpenAPI JSON：

```text
http://localhost:8080/api/v3/api-docs
```

## 6. 当前模块

### 6.1 健康检查模块

路径：

```text
src/main/java/com/hdfsmanager/health
```

职责：确认后端服务是否正常启动。

### 6.2 HDFS 集群状态模块

路径：

```text
src/main/java/com/hdfsmanager/cluster
```

职责：

- 获取 NameNode URI。
- 获取 HDFS 总容量、已用容量、剩余容量、使用率。
- 获取 Live DataNode 数量。
- 获取 Dead DataNode 数量。
- 获取 DataNode 容量、DFS 已用、非 DFS 已用、剩余容量、连接数、最后更新时间。

实现方式：Hadoop Java API。

不使用：解析 `hdfs dfsadmin -report`。

## 7. 后续模块放置规范

文件操作模块：

```text
src/main/java/com/hdfsmanager/file/
├── controller/
├── dto/
└── service/
```

元信息分析模块：

```text
src/main/java/com/hdfsmanager/metadata/
├── controller/
├── dto/
└── service/
```

底层 HDFS 连接能力继续复用：

```text
src/main/java/com/hdfsmanager/infrastructure/hdfs
```

不要把上传、下载、删除等业务逻辑写进 `infrastructure/hdfs`。

## 8. 测试

在项目根目录执行：

```powershell
mvn -f backend/pom.xml test
```

或在 `backend` 目录执行：

```powershell
mvn test
```

当前测试覆盖：

- 健康检查接口。
- HDFS 集群状态接口成功响应。
- HDFS 不可用时的 503 错误响应。
- 集群状态服务 DTO 映射和异常包装。

## 9. Git 注意事项

不要提交：

```text
target/
src/main/resources/application-local.yml
logs/
*.log
```

可以提交：

```text
src/main/resources/application.yml
src/main/resources/hadoop/core-site.xml
src/main/resources/hadoop/hdfs-site.xml
```

真实服务器地址、账号、密钥等只放在本地配置或环境变量里。
