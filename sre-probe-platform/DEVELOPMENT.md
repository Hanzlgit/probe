# 开发说明

## 项目结构

```
sre-probe-platform/
├── monitor-api/          # API 网关 (:8080) - 登录、JWT、目标 CRUD、结果查询
├── scheduler-service/    # 调度服务 (:8081) - 定时生成探测任务
├── probe-worker/         # 探测 Worker (:8082) - 消费消息、执行 HTTP GET
├── target-simulator/     # 靶场服务 (:8083) - 受控 HTTP 行为
├── frontend/             # Vue 3 + Vite + Element Plus 前端
├── nginx/                # Nginx 配置 (静态文件 + /api 反向代理)
├── docker/               # 各服务 Dockerfile
├── scripts/              # 构建和测试脚本
└── docker-compose.yml    # 容器编排
```

## 技术栈

- **后端**: Spring Boot 3.3, Java 21, Maven 3.9+
- **前端**: Vue 3, Vite 6, Element Plus 2
- **容器**: Docker, Nginx 1.27

## 构建

```bash
# 完整构建 (所有服务 + 前端 + Docker 镜像)
./scripts/build.sh
```

```powershell
# Windows PowerShell
.\scripts\build.ps1
```

## 独立构建

```bash
# 仅后端 (Maven 多模块)
mvn package

# 仅前端
cd frontend && npm install && npm run build
```

## 启动

```bash
# Docker Compose 启动全部服务
docker compose up -d

# 访问
# 前端:       http://localhost
# monitor-api: http://localhost:8080/actuator/health
```

## 冒烟测试

```bash
# 确保服务已启动 (docker compose up -d)
./scripts/smoke-test.sh
```

## 独立启动单个服务

```bash
# 开发时可以直接启动单个 Spring Boot 服务
mvn spring-boot:run -pl monitor-api
mvn spring-boot:run -pl scheduler-service
mvn spring-boot:run -pl probe-worker
mvn spring-boot:run -pl target-simulator

# 前端开发模式 (带 HMR)
cd frontend && npm run dev
```
