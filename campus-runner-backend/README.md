# 校园跑跑后端基础工程

## 启动方式

1. 在 IDEA 中打开本目录。
2. 确认本机 JDK 为 21。
3. 配置本地环境变量，例如 `SPRING_PROFILES_ACTIVE=dev`、`MYSQL_HOST`、`MYSQL_USERNAME`、`MYSQL_PASSWORD`、`REDIS_HOST`、`REDIS_PASSWORD`。
4. 执行 `mvn clean package`。
5. 启动 `CampusRunnerApplication`。

如果使用 Docker 生产样板，可以参考 `.env.example` 创建 `.env`，再执行：

```bash
docker compose -f docker-compose.prod.yml --env-file .env up -d --build
```

## 验证地址

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- Health: http://localhost:8080/actuator/health

生产环境默认关闭 Swagger/OpenAPI，并通过 Nginx 屏蔽 `/actuator/**`、`/swagger-ui.html`、`/v3/api-docs`。

## 当前地基能力

- 统一响应结构：`Result<T>`、`PageResult<T>`。
- 统一异常处理：业务异常、参数校验异常、JSON 格式异常和兜底异常。
- traceId：自动生成或透传 `X-Trace-Id`，写入响应头、日志 MDC 和返回体。
- MyBatis-Plus：分页插件、逻辑删除、防全表更新/删除、基础字段自动填充。
- 数据库迁移：Flyway 基线目录 `src/main/resources/db/migration`。
- 生产部署：`Dockerfile`、`docker-compose.prod.yml`、Nginx 反代配置。

当前仍是基础骨架，不包含订单、钱包、提现等业务代码；核心交易链路还需要补认证授权、事务、幂等、并发控制和业务测试。
