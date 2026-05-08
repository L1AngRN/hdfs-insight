# HDFS Manager Backend

基于 Spring Boot 2.7.x、Java 11 和 Hadoop Client 3.3.6 的后端服务，用于后续实现 HDFS 文件管理与元信息分析接口。

## 环境要求

- JDK 11
- Maven 3.8+
- 可访问的 Hadoop 3.3.6 HDFS 集群

## 启动方式

```bash
mvn spring-boot:run
```

服务默认启动在：

```text
http://localhost:8080/api
```

健康检查接口：

```text
GET http://localhost:8080/api/health
```

## 配置说明

主要配置文件：`src/main/resources/application.yml`

- `server.port`：后端服务端口，默认 `8080`
- `server.servlet.context-path`：接口前缀，默认 `/api`
- `hdfs.default-fs`：HDFS NameNode RPC 地址，默认 `hdfs://master:8020`
- `hdfs.user`：访问 HDFS 时使用的用户，默认 `hadoop`

Hadoop 客户端配置样例位于：

- `src/main/resources/hadoop/core-site.xml`
- `src/main/resources/hadoop/hdfs-site.xml`

接入真实集群时，请按实际主机名、端口、副本数和块大小修改这些配置。

## 构建验证

```bash
mvn test
mvn package
```
