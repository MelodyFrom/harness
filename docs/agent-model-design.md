# Agent 基础模型设计

本文档作为 Harness 工程 Agent 管理能力的基础设计，定义租户、Agent 及其模型配置、主提示词、Skill、工具和历史会话之间的关系。

## 设计原则

- 每个 Agent 对应一个独立租户，租户是资源隔离和权限控制的边界。
- Agent 的主提示词、模型配置、Skill、工具和会话都归属于该租户。
- 一个 Agent 同时只能激活一份主提示词和一个模型配置。
- 一个 Agent 可以关联多个 Skill 和多个工具。
- 所有业务资源都保留 `tenant_id`，服务层必须校验租户归属，避免跨租户访问。
- 模型配置保存明文 `api_key`，仅限受控的本地开发环境使用；生产环境应增加加密存储和脱敏策略。

## 实体关系图

```mermaid
erDiagram
    TENANT ||--|| AGENT : owns
    TENANT ||--o{ PROMPT : owns
    TENANT ||--o{ MODEL_CONFIG : owns
    TENANT ||--o{ SKILL : owns
    TENANT ||--o{ TOOL : owns
    AGENT }o--|| PROMPT : active_prompt
    AGENT }o--|| MODEL_CONFIG : active_model
    AGENT ||--o{ AGENT_SKILL : has
    SKILL ||--o{ AGENT_SKILL : assigned
    AGENT ||--o{ AGENT_TOOL : has
    TOOL ||--o{ AGENT_TOOL : assigned
    AGENT ||--o{ SESSION : creates
    SESSION ||--o{ MESSAGE : contains

    TENANT {
        uuid id PK
        string name
        string code UK
        string status
        string owner_id
        datetime created_at
    }

    AGENT {
        uuid id PK
        uuid tenant_id UK
        string name
        string description
        uuid active_prompt_id
        uuid active_model_config_id
        string status
        datetime created_at
        datetime updated_at
    }

    PROMPT {
        uuid id PK
        uuid tenant_id
        string name
        int version
        text content
        string status
        datetime created_at
    }

    MODEL_CONFIG {
        uuid id PK
        uuid tenant_id
        string provider
        string model_name
        string endpoint
        string api_key
        json parameters
        string status
        datetime created_at
    }

    SKILL {
        uuid id PK
        uuid tenant_id
        string name
        string description
        text definition
        string status
        datetime created_at
    }

    TOOL {
        uuid id PK
        uuid tenant_id
        string name
        string type
        json input_schema
        json config
        string credential_ref
        string status
        datetime created_at
    }

    AGENT_SKILL {
        uuid agent_id PK
        uuid skill_id PK
        int sort_order
        boolean enabled
    }

    AGENT_TOOL {
        uuid agent_id PK
        uuid tool_id PK
        boolean enabled
    }

    SESSION {
        uuid id PK
        uuid tenant_id
        uuid agent_id
        string external_user_id
        string status
        datetime started_at
        datetime ended_at
    }

    MESSAGE {
        uuid id PK
        uuid session_id
        string role
        text content
        json tool_calls
        json usage
        datetime created_at
    }
```

## 关系说明

| 资源 | 关系 |
|---|---|
| Agent | 一个 Agent 对应一个 Tenant |
| 主提示词 | 一个 Agent 激活一份，多份历史版本属于该 Tenant |
| 模型配置 | 一个 Agent 激活一个，多份配置属于该 Tenant |
| Skill | 一个 Agent 可以绑定多个 |
| 工具 | 一个 Agent 可以绑定多个 |
| 会话 | 一个 Agent 可以拥有多个历史会话 |
| 消息 | 一个会话包含多条消息 |

## Agent 激活配置

`AGENT` 保留两个当前激活配置引用：

```text
active_prompt_id
active_model_config_id
```

这样可以保留提示词和模型配置的历史版本，切换配置时只更新 Agent 当前激活指针。Skill 和工具使用关联表管理，便于控制启用状态和顺序。

## 租户隔离

以下业务表必须包含 `tenant_id`：

- `PROMPT`
- `MODEL_CONFIG`
- `SKILL`
- `TOOL`
- `SESSION`

所有查询、创建、更新和删除操作都必须同时校验 `tenant_id`。不能只根据资源 ID 查询资源归属。

建议约束：

```text
agent.tenant_id UNIQUE
tenant.code UNIQUE
(tenant_id, prompt.name, prompt.version) UNIQUE
(tenant_id, model_config.provider, model_config.model_name) UNIQUE
(agent_id, skill_id) UNIQUE
(agent_id, tool_id) UNIQUE
每个 tenant 最多一份 ACTIVE prompt
```

主提示词内容使用较大文本字段保存；每个租户最多允许一份状态为 `ACTIVE` 的主提示词。提示词管理模块提供版本号，便于同一名称保留多个版本。

## 状态和发布规则

Agent 状态建议使用：

```text
DRAFT      草稿
ACTIVE     已启用
DISABLED   已停用
ARCHIVED   已归档
```

Agent 发布为 `ACTIVE` 前必须满足：

- 存在一份激活的主提示词。
- 存在一个激活的模型配置。
- 所有关联 Skill 和工具均属于同一个 Tenant。
