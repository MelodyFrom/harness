# 数据库全量初始化与数据字典 v1

快照日期：2026-11-26。来源为当前本机 `harness` 数据库，共 **10 张表、67 条记录**。完整保留主键、时间、绑定关系、提示词、Skill 正文、HTTP 配置及历史会话。数据包只替换了模型与天气服务密钥，不包含可用认证信息。

## 1. 文件与导入顺序

| 文件 | 内容 | 记录数 |
| --- | --- | --- |
| [01-schema.sql](01-schema.sql) | 当前真实表结构、索引、外键和自增值 | 10 张表 |
| [02-seed.sql](02-seed.sql) | 模型、主提示词、Skill、工具、Agent 和两张关联表 | 7 |
| [03-history.sql](03-history.sql) | 会话、消息、按用户轮次保存的调用记录 | 60 |
| [counts.json](counts.json) | 每张表的预期行数，用于自动验收 | 67 |
| `records/*.md` | 每张表字段类型、空值约束、默认值、全部记录 | 全量 |
| `records/*.json` | 同一份完整记录的机器可读形式 | 全量 |
| [DatabaseInit.java](../../scripts/DatabaseInit.java) | 初始化及逐字段核对程序 | — |
| [init-db.sh](../../scripts/init-db.sh) | 初始化入口，使用项目现有 Maven 依赖 | — |

SQL 文本值使用 UTF-8 十六进制字面量，以完整保留 Markdown、换行、反斜杠、引号和嵌套 JSON，不受 SQL 字符串转义模式影响。阅读正文请打开对应记录文档；不要手动编辑十六进制内容来替换密钥。

全新安装只执行上述三个 SQL 文件，不再叠加 `docs/sql/` 中的旧增量迁移。完整 SQL 中没有 DROP、TRUNCATE 或忽略冲突的 INSERT。建表 SQL 不包含 CREATE DATABASE/USE，由初始化入口选择目标库，也可由数据库客户端先选择一个空库。

## 2. 推荐：让 AI 执行初始化

把下面这段指令交给克隆工程后的 AI：

> 请阅读 README.md、docs/product-manual-v1.md 和 docs/database/README.md。使用我的 MySQL 连接信息，在指定的全新空库执行 scripts/init-db.sh，按顺序导入当前完整表结构、资源配置和历史数据。连接密码从环境变量 HARNESS_DB_PASSWORD 获取，不要写入文档。若目标库已有表，停止初始化并说明，不删除、不覆盖已有数据。完成后验收全部 10 张表共 67 条记录，并通过应用接口确认 tenantId=1 下存在 id=2 的“客服 agent”，关联 model_config=2、prompt=6、skill=2、tool=1。启动应用时明确设置 SPRING_DATASOURCE_* 连接刚初始化的库。模型和天气密钥先保留占位值；告知我进入页面替换后才能实际调用。

### 2.1 手动执行同一入口

环境：JDK 21、MySQL 8.x。无需 mysql 命令行客户端。首次运行会下载 Maven 依赖。

在工程根目录执行：

```bash
export HARNESS_DB_HOST=localhost
export HARNESS_DB_PORT=3306
export HARNESS_DB_NAME=harness
export HARNESS_DB_USER=root
read -rs HARNESS_DB_PASSWORD
export HARNESS_DB_PASSWORD
bash scripts/init-db.sh
```

输入自己的数据库密码后按回车。空密码可以直接 `export HARNESS_DB_PASSWORD=''`。非交互式执行由调用方注入环境变量，不把密码拼到命令参数里。

脚本会先检查目标库是否已有表或视图；若有则在写入前退出。若没有，则建库、建表、导入配置、导入历史，最后核对每张表的行数及每条记录的所有字段（包括生成列、完整文本和 JSON）。成功输出 `10 tables, 67 records`。验证发现差异会报错。

MySQL DDL 会自动提交，整个建表与导入过程不是原子事务。中途失败时可能留下部分新表，脚本再次执行会拒绝写入。先排查失败原因，再选择另一个空库；不要直接对已有工作库清表。

初始化使用 `HARNESS_DB_*`，应用启动使用 `SPRING_DATASOURCE_*`，二者不会自动互相映射。启动示例见 [项目首页](../../README.md)。数据库采用 utf8mb4，JDBC 使用 Asia/Shanghai；原快照的 DATETIME 时间按字面值保留。

### 2.2 使用数据库客户端导入

也可以在 MySQL 客户端中新建并选中一个空库，然后按顺序运行三个 SQL 文件。客户端要支持 MySQL 8.x，连接字符集使用 utf8mb4。不要使用忽略错误继续执行的选项；必须完整导入历史脚本才能得到这里的 67 条数据。

```sql
CREATE DATABASE harness CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE harness;
SOURCE docs/database/01-schema.sql;
SOURCE docs/database/02-seed.sql;
SOURCE docs/database/03-history.sql;
```

以上 `SOURCE` 是 mysql 命令行指令，工作目录需为工程根目录；其他图形客户端使用“执行 SQL 文件”。库名可自行更换。客户端方式需自行核对下述表数量和 Agent 关联。

## 3. 表清单与全部数据记录

| 表 | 用途 | 行数 | 完整字段与记录 | 原始 JSON |
| --- | --- | --- | --- | --- |
| `model_config` | 模型名称、Endpoint、明文 API Key、参数、状态 | 1 | [文档](records/model_config.md) | [JSON](records/model_config.json) |
| `prompt` | 主提示词名称、版本、完整内容、激活状态 | 1 | [文档](records/prompt.md) | [JSON](records/prompt.json) |
| `skill` | Skill 名称、描述、完整 SKILL.md 文本 | 1 | [文档](records/skill.md) | [JSON](records/skill.json) |
| `tool` | HTTP 工具名称、描述、类型、JSON 配置文本 | 1 | [文档](records/tool.md) | [JSON](records/tool.json) |
| `agent` | Agent 定义、模型与提示词绑定 | 1 | [文档](records/agent.md) | [JSON](records/agent.json) |
| `agent_skill` | Agent 与 Skill 多对多关系、排序、启用标志 | 1 | [文档](records/agent_skill.md) | [JSON](records/agent_skill.json) |
| `agent_tool` | Agent 与工具多对多关系、启用标志 | 1 | [文档](records/agent_tool.md) | [JSON](records/agent_tool.json) |
| `conversation_session` | 会话元数据、最近一轮请求/响应状态、错误信息 | 5 | [文档](records/conversation_session.md) | [JSON](records/conversation_session.json) |
| `conversation_message` | 完整 system/user/assistant/tool 消息序列 | 42 | [文档](records/conversation_message.md) | [JSON](records/conversation_message.json) |
| `conversation_model_call` | 每个用户轮次最后一次模型请求快照与结果 | 13 | [文档](records/conversation_model_call.md) | [JSON](records/conversation_model_call.json) |

各记录文档直接包含全部字段值，长文本没有摘要替代或截断。数据库 JSON/TEXT 中保存的 JSON 在记录文档中仍以字符串展示；这不是丢失结构。`enabled` 以 `0/1` 展示，保持插入语义。

## 4. 租户、约束与关系

当前**没有独立 tenant 表**。`tenant_id` 为 `CHAR(36)`，保存于模型、提示词、Skill、工具、Agent、会话表；快照里统一为字符串 `"1"`。关联表通过 Agent 所属租户确定范围；消息与调用记录通过会话确定范围。服务层校验资源与 Agent 的租户一致，数据库外键本身不编码租户。

```mermaid
erDiagram
    model_config ||--o{ agent : active_model_config_id
    prompt ||--o{ agent : active_prompt_id
    agent ||--o{ agent_skill : agent_id
    skill ||--o{ agent_skill : skill_id
    agent ||--o{ agent_tool : agent_id
    tool ||--o{ agent_tool : tool_id
    agent ||..o{ conversation_session : logical_agent_id
    conversation_session ||--o{ conversation_message : session_id
    conversation_session ||--o{ conversation_model_call : session_id
```

Agent 到会话的虚线是逻辑引用，`conversation_session.agent_id/prompt_id/model_config_id` 没有数据库外键。其他图中的关系有真实外键。Agent 的模型/提示词删除受 RESTRICT 约束；Agent 与 Skill/工具关联删除使用 CASCADE；会话消息和调用记录随会话删除级联。

资源名称按租户唯一；提示词按租户、名称、版本唯一。`prompt.active_tenant_id` 是 STORED 生成列：ACTIVE 时等于 tenant_id，否则为 NULL，通过唯一索引保证同租户最多一份 ACTIVE 主提示词。记录 JSON 展示该列，INSERT 自动省略该列。

`conversation_message` 主键是 `(session_id, sequence_no)`，保存工具调用标识与 `tool_calls_json`；`conversation_model_call` 主键是 `(session_id, turn_no)`。后者每条代表一个用户轮次，不是一次实际 HTTP 模型请求。完整约束以 [建表脚本](01-schema.sql) 为准。

## 5. 客服 Agent 的还原与验收

```text
tenant_id = "1"
└── agent #2 客服 agent [ACTIVE]
    ├── model_config #2 DeepSeek-V4.1-Flash-1017 [ACTIVE]
    ├── prompt #6 customer_service_prompt_v1 / version=1 [ACTIVE]
    ├── skill #2 emotion-detection [ACTIVE, enabled=1, sort_order=0]
    └── tool #1 weather_now [HTTP, ACTIVE, enabled=1]
```

SQL 检查：

```sql
SELECT a.id, a.tenant_id, a.name, a.status,
       a.active_model_config_id, a.active_prompt_id,
       m.name AS model_name, p.name AS prompt_name
FROM agent a
JOIN model_config m ON m.id = a.active_model_config_id
JOIN prompt p ON p.id = a.active_prompt_id
WHERE a.tenant_id = '1' AND a.id = 2;
SELECT * FROM agent_skill WHERE agent_id = 2;
SELECT * FROM agent_tool WHERE agent_id = 2;
```

应用启动后检查 `GET /api/agents?tenantId=1`，预期包含 `id=2`、`skillIds=[2]`、`toolIds=[1]`。打开后台 Agent 管理可见同一记录，打开会话管理可见 5 条会话。现有记录中的 FAILED 状态是过去真实错误的快照，保留用于回溯。

## 6. 密钥替换与数据范围

- `model_config.api_key` 替换为 `YOUR_MODEL_API_KEY`。
- `tool.config` 天气 URL 的 key 替换为 `YOUR_SENIVERSE_API_KEY`。
- 导出时检查了所有记录文本中上述实际密钥的出现位置，并替换；没有在脚本中保存真实外部服务密钥。
- 数据库账号/密码由初始化环境提供；新文档和脚本没有写入本机密码。
- 模型的原 Endpoint、模型名、参数、资源状态及全部主键保持原样。已有会话可离线查看，真实对话需要自己可用的服务配置。

通过页面编辑模型/工具配置替换占位值即可，无需改 SQL 重新初始化。本初始化包是固定版本快照，后续在控制台新增或编辑的数据不会自动同步到这些文件。

## 7. 本次交付验证

2026-11-26，在独立临时数据库 `harness_docs_verify_20261126` 中执行初始化入口：

- 三个 SQL 文件完整执行成功，10 张表、67 条记录与记录 JSON 逐字段一致。
- 验证了生成列、原始时间、空字符串、中文长文本及嵌套 JSON 的恢复。
- 对非空目标库再次执行入口，写入前按预期拒绝。
- 使用恢复库在独立端口启动应用，验证客服 Agent 及模型、提示词、Skill、工具列表接口；全部 5 条历史会话详情可读取，控制台页面正常提供。
- 未使用密钥占位值发起外部模型或天气调用；本次验证完成后删除临时验证库，原工作库保持原样。
