# Harness 智能体工作台

第一版提供 Agent 定义、模型配置、主提示词、Skill、HTTP 工具和多轮会话管理，内置 `skill_load`，通过 OpenAI Chat Completions 协议完成模型与工具之间的循环调用。管理后台无登录页，默认租户为 `1`。

- [产品使用说明书 v1](docs/product-manual-v1.md)：安装、页面操作、客服 Agent 使用和常见问题。
- [数据库初始化与完整数据文档](docs/database/README.md)：当前全部 10 张表、67 条记录、可执行建表和数据脚本，以及供 AI 执行的初始化指令。

## 快速启动

准备 JDK 21、MySQL 8.x，以及首次下载 Maven 依赖所需的网络。项目自带 Maven Wrapper，无需安装 Node.js 或单独构建前端。

在工程根目录执行（数据库账户需要建库建表权限；已有数据的数据库会被拒绝初始化）：

```bash
export HARNESS_DB_USER=root
read -rs HARNESS_DB_PASSWORD
export HARNESS_DB_PASSWORD
bash scripts/init-db.sh
```

密码输入完成后按回车。初始化脚本默认连接 `localhost:3306/harness`，可通过 `HARNESS_DB_HOST`、`HARNESS_DB_PORT`、`HARNESS_DB_NAME` 修改。

启动应用时明确传入自己的数据库配置，避免沿用仓库现有的本地开发配置：

```bash
export SPRING_DATASOURCE_URL="jdbc:mysql://${HARNESS_DB_HOST:-localhost}:${HARNESS_DB_PORT:-3306}/${HARNESS_DB_NAME:-harness}?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8"
export SPRING_DATASOURCE_USERNAME="$HARNESS_DB_USER"
export SPRING_DATASOURCE_PASSWORD="$HARNESS_DB_PASSWORD"
./mvnw spring-boot:run
```

访问 [管理后台](http://localhost:8080)，Agent 管理中即可看到 **客服 agent**。初始化同时恢复已有历史会话，可直接查看。

快照中的模型密钥和天气接口密钥已替换为占位值。要发起真实对话，请先在模型管理和工具管理中编辑为自己的可用配置；模型服务必须支持 Chat Completions 及工具调用。完整操作见使用说明书。

技术栈：Java 21、Spring Boot 4.1.2、Spring JDBC、MySQL、原生 HTML/CSS/JavaScript。
