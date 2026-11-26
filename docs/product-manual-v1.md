# Harness 产品使用说明书 v1

版本日期：2026-11-26。本文对应当前已实现的管理后台和 Agent 对话能力。

## 1. 产品与使用入口

Harness 用于把模型、主提示词、Skill 和 HTTP 接口组合成 Agent，再通过对话验证其行为。打开 [管理后台](http://localhost:8080) 后，左侧包含 Agent 管理、主提示词管理、Skill 管理、工具管理、模型管理、会话管理六个入口。

当前无需登录，页面固定使用租户 `1`；接口通过 `tenantId` 区分资源。尚无租户管理页面、独立租户表或登录鉴权。同租户下的 Agent 可以复用资源，每个 Agent 绑定一份主提示词、一个模型以及多个 Skill 和工具。当前实现并非“每个 Agent 自动创建一个独立租户”。

## 2. 安装与恢复现有工作台

### 2.1 准备环境

- JDK 21；MySQL 8.x，建议使用 MySQL 8.0 或 8.4。
- 数据库账户具备建库、建表、写入和读取权限。
- 首次运行能下载 Maven 依赖；调用模型或工具时能访问相应服务。
- 前端随 Spring Boot 一起运行，无需 Node.js 或额外启动前端服务。

### 2.2 初始化数据库

在项目根目录按 [数据库初始化指引](database/README.md) 执行 `bash scripts/init-db.sh`。脚本导入当前表结构、资源配置、绑定关系和所有历史会话，并逐字段核对数据。目标库必须不存在或为空；脚本不会覆盖已有表。

数据库快照为 2026-11-26 版本，共 10 张表、67 条记录。这里保存的是当时实际数据，包含完整提示词、完整 SKILL.md、工具配置和历史请求。模型和工具密钥已替换为占位值。

不要在全量脚本后继续执行 `docs/sql/` 下的旧迁移文件。应用配置的 `spring.sql.init.mode=never` 表示应用启动本身不会自动建表。

### 2.3 启动

初始化后，设置 `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD` 为自己的连接信息，再执行：

```bash
./mvnw spring-boot:run
```

完整环境变量示例见 [项目首页](../README.md)。默认端口 `8080`，访问 `http://localhost:8080`。如端口被占用，可使用 `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081`。

### 2.4 恢复后应看到什么

| 资源 | ID | 名称或内容 | 状态 |
| --- | --- | --- | --- |
| Agent | 2 | 客服 agent | ACTIVE |
| 模型 | 2 | DeepSeek-V4.1-Flash-1017，调用模型名 deepseek-flash | ACTIVE |
| 主提示词 | 6 | customer_service_prompt_v1，版本 1 | ACTIVE |
| Skill | 2 | emotion-detection | ACTIVE |
| HTTP 工具 | 1 | weather_now | ACTIVE |

以上资源归属租户 `1`。客服 Agent 已绑定上述模型、提示词、Skill 和工具。会话管理还会显示 5 条历史会话；历史失败记录按原样保留，不代表当前初始化失败。

模型配置中的 Endpoint 和模型名称保留原值。要实际对话，在模型管理中把 `YOUR_MODEL_API_KEY` 换为自己的密钥，并根据账号可用性核对 Endpoint、模型名；在工具管理中把天气 URL 中的 `YOUR_SENIVERSE_API_KEY` 换为自己的心知天气密钥。完成初始化即可查看 Agent 和历史记录，完成密钥配置后才能验证实时调用。

## 3. 模型管理

1. 点击“新建模型配置”，填写显示名称、提供商、模型名称、完整 Chat Completions Endpoint、API Key 和模型参数。
2. 参数使用 JSON，例如 `{"temperature":0.7}`。模型名称须为服务端实际支持的名称。
3. 保存后可编辑、删除、修改状态或试运行。试运行提示词固定为“你好”。
4. 确认试运行成功后设为 `ACTIVE`，才能在 Agent 的模型选项中使用。试运行通过本身不会自动把草稿激活。

API Key 按当前产品设计明文存储并在页面展示。试运行成功说明基础文本调用可用；要运行带 Skill/工具的 Agent，模型还需支持 `tools` 与 `tool_calls`。

## 4. 主提示词管理

点击“新建提示词”，填写名称、版本、完整正文及状态。正文用于规定 Agent 的身份、回答风格和行为要求，作为对话的 `role=system` 内容。

列表支持编辑、预览完整正文、修改状态和删除。当前同租户最多只有一份 `ACTIVE` 主提示词；激活另一份会停用此前激活的提示词。因此切换提示词后，还应检查其他 Agent 的绑定是否仍可用。

快照中的客服提示词：

> 你是一个专业的售后客服人员，根据你所拥有的 skill 与 工具，从容、友好地回答客户提出来的问题。

## 5. Skill 管理

点击“新建 Skill”，填写唯一名称、描述和完整 SKILL.md 文本。`definition` 是文本内容字段，可直接粘贴整篇操作说明，无需填写文件路径或 JSON。

名称用于模型选择加载哪个 Skill，描述告诉模型何时应使用它。列表支持编辑、状态切换、删除和完整文本预览。保存为 `ACTIVE` 后，在 Agent 编辑页勾选绑定。

Agent 绑定 Skill 后，服务端会在 system 提示词末尾追加 `<available_skills>`，其中仅提供该 Agent 可用 Skill 的名称与描述。模型需要具体步骤时，调用内置 `skill_load`，参数为 `skill_name`；服务端读取该 Skill 完整正文，以工具结果交给模型继续回答。无需在工具管理中另建 `skill_load`。

本版 Skill 只有表内文本，尚无附件、脚本或文件目录执行能力。

## 6. 工具管理

### 6.1 注册 HTTP 工具

点击新建 HTTP 工具，配置：

| 字段 | 填写方式 |
| --- | --- |
| 工具名称 | 模型调用的函数名，如 `weather_now`；英文、数字、下划线或短横线，首位不能是数字；`skill_load` 是保留名称 |
| 工具用途 | 描述能做什么、何时调用、参数如何填写 |
| URL | 完整 HTTP/HTTPS 地址，可包含固定查询参数 |
| 请求方法 | GET、POST、PUT、PATCH 或 DELETE |
| 参数发送位置 | QUERY 或 JSON BODY；GET 使用 QUERY |
| 参数定义 | 在页面添加参数，设置类型、说明、必填、默认值；也可从 URL 读取非敏感查询参数 |
| 更多配置 | 请求头 JSON 和超时时间（1～60 秒） |

密钥应放在固定 URL 参数或请求头中。模型只接收工具名、描述及参数定义，服务端保存 URL 和请求头。QUERY 参数会覆盖 URL 中的同名参数，其他固定参数保留。JSON BODY 会把模型参数作为 JSON 请求体。

支持的模型参数类型为 string、number、integer、boolean。保存后先使用“试运行”检查接口，再设为 `ACTIVE` 并绑定 Agent。完整配置和接口示例见 [HTTP 工具文档](http-tools.md)。

### 6.2 使用当前天气示例

快照内 `weather_now` 调用心知天气当前天气接口，固定中文和摄氏度，模型填写 `location`（城市拼音），例如 `beijing`、`shanghai`。替换 URL 中的密钥后，可在试运行页面填写城市，确认返回 `success=true` 与天气数据。

HTTP 接口失败或超时会作为工具错误结果传回模型，模型可能解释失败；不能仅凭最终回复判断工具是否成功，应查看调用详情。

## 7. Agent 管理

推荐顺序：先准备并激活模型、主提示词、Skill、工具，再新建 Agent。

1. 点击“新建 Agent”，填写名称、描述和状态。
2. 选择同租户下的一份已激活主提示词和一个已激活模型。
3. 按需勾选多个已激活 Skill、工具，保存。
4. 将 Agent 设为 `ACTIVE`，点击“启动对话”。首条消息默认“你好”，可按需要修改后发送。

资源未出现在选项中时，检查其租户是否为 `1`、状态是否为 `ACTIVE`。绑定并不复制资源：编辑同一资源会影响使用它的 Agent，停用后也会影响后续可用性。

客服 Agent 演示建议：

- 发送“你好”，确认客服能正常回应。
- 发送“你能评估我的情绪吗？最近工作压力很大。”，查看模型是否按需要调用 `skill_load` 加载 `emotion-detection`。
- 发送“北京现在天气怎么样？”，查看 `weather_now` 是否收到 `location=beijing`。
- 继续问“那上海呢？”，验证多轮上下文和第二次天气调用。

工具由模型自主决定是否调用；若没有触发，先检查绑定、状态、描述以及模型工具调用能力。

## 8. 会话管理与调用详情

会话管理列出当前租户最近 100 条会话。点击“查看对话”进入完整对话界面：用户气泡靠右，Agent 回复靠左；底部可继续输入下一轮问题，等待服务端完成本轮调用后展示结果。当前为非流式返回。

普通对话只展示用户问题和 Agent 最终应答。system、工具调用过程及工具响应不会作为普通聊天气泡显示。鼠标移到具体消息后点击“查看模型调用详情”，可检查该轮 messages 的数量、role、内容与请求参数，包括 `assistant.tool_calls`、`role=tool`、对应的 `tool_call_id`。

每个用户轮次可能执行多次模型请求。当前 `conversation_model_call` 按用户轮次保存一条记录，保存该轮**最后一次模型请求快照**及最终响应信息，并非每次实际模型请求各存一条。最后一次请求中的 messages 通常包含此前工具调用和结果；用量取自最终模型响应，不是全轮累计用量；耗时覆盖本轮模型与工具循环，不能作为单次模型请求耗时。

新会话开始时保存 system 提示词；后续轮次携带已保存的消息上下文。主提示词正文的修改不会直接重写旧会话里已有的 system 消息，要验证修改后的提示词请新建会话。

会话 `COMPLETED` 表示最近一轮成功结束，仍可继续提问；`FAILED` 表示该轮发生错误，查看错误信息定位。导入的旧错误保留用于回溯。

## 9. 调用流程与接口入口

```mermaid
sequenceDiagram
    participant U as 用户
    participant H as Harness
    participant M as 模型
    participant T as Skill/HTTP 工具
    U->>H: 发起或继续对话
    H->>M: system + 历史消息 + 本轮问题 + tools
    alt 模型要求调用工具
        M->>H: assistant.tool_calls
        H->>T: 校验绑定并执行
        T->>H: Skill 全文或 HTTP 结果
        H->>M: assistant 调用消息 + role=tool 结果
    end
    M->>H: 最终 assistant 回复
    H->>U: 保存并展示本轮结果
```

模型可以继续请求工具，每轮最多处理 8 组工具调用。HTTP 单次返回上限为 128 KB，不自动跟随重定向。

| 模块 | API 基础路径 | 操作 |
| --- | --- | --- |
| 模型 | `/api/model-configs` | 列表、新增、详情、编辑、删除、`/{id}/test` |
| 主提示词 | `/api/prompts` | 列表、新增、详情、编辑、删除 |
| Skill | `/api/skills` | 列表、新增、详情、编辑、删除 |
| 工具 | `/api/tools` | 列表、新增、详情、编辑、删除、`/{id}/test` |
| Agent | `/api/agents` | CRUD、`/resources/models`、`/resources/prompts`、`/resources/skills`、`/resources/tools` |
| 启动对话 | `POST /api/agents/{id}/sessions?tenantId=1` | 请求体 `{"message":"你好"}` |
| 会话 | `GET /api/sessions?tenantId=1` | 最近 100 条会话 |
| 会话详情 | `GET /api/sessions/{id}?tenantId=1` | 普通对话消息 |
| 继续对话 | `POST /api/sessions/{id}/messages?tenantId=1` | 请求体 `{"message":"那上海呢？"}` |
| 调用详情 | `GET /api/sessions/{id}/model-call?tenantId=1&turnNo=2` | 指定用户轮次的调用快照 |

CRUD 通常使用 GET/POST/PUT/DELETE；读取和按 ID 操作携带 `tenantId` 查询参数，保存请求体含 `tenantId`。当前租户参数属于业务隔离，不是身份验证。

## 10. 常见问题

| 现象 | 检查方式 |
| --- | --- |
| 初始化提示库已有表 | 使用新空库；不要在现有工作库重跑全量脚本 |
| 启动连接数据库失败 | 检查 MySQL 服务、数据库名、账户与 `SPRING_DATASOURCE_*` 环境变量 |
| 页面没有客服 Agent | 确认应用连接的是刚初始化的库，租户为 `1`，刷新列表 |
| Agent 无法选择资源 | 资源需属于同一租户且为 ACTIVE；同租户只允许一份激活提示词 |
| 模型 401/403 或试运行失败 | 替换模型密钥占位值，核对 Endpoint、账号权限、模型名和网络 |
| 天气工具返回失败 | 替换天气密钥，检查配额、城市拼音，先独立试运行工具 |
| 模型不调用 Skill/工具 | 确认绑定和启用状态；完善描述，确认模型支持工具调用 |
| 旧会话与新提示词不一致 | 新建会话验证；旧会话保留原 system 内容 |
| 初始化后有 FAILED 会话 | 这是快照中的历史记录，可打开详情，不代表新库恢复失败 |

## 11. 数据与版本边界

[数据库文档](database/README.md) 包含全部表的真实结构、逐字段数据记录以及可执行 SQL；其中 Skill 和请求快照均未截断。记录中的 JSON 字段在 JSON 文档里以原数据库字符串展示，属于保留原始存储格式。

本版是开发工作台：无登录、租户管理、流式输出、Skill 附件、后台异步任务和上下文自动压缩。模型密钥和工具认证信息按当前设计明文保存。历史对话内容包含原始业务文本，分享此快照前应确认其内容适合接收方。
