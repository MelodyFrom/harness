# `agent` 数据记录

快照日期：2026-11-26。密钥已替换为占位值，其余字段完整保留。生成列参与记录展示，不参与 INSERT。

## 字段

| 字段 | 类型 | 可空 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | bigint unsigned | NO | null | 主键标识；auto_increment 主键 |
| `tenant_id` | char(36) | NO | null | 资源归属租户，本快照为 1；租户 ID |
| `name` | varchar(100) | NO | null | 资源名称；工具为模型调用函数名；Agent 名称 |
| `description` | varchar(500) | YES | null | 资源描述，供用户或模型判断用途；Agent 描述 |
| `active_prompt_id` | bigint unsigned | NO | null | 绑定的主提示词 ID |
| `active_model_config_id` | bigint unsigned | NO | null | 绑定的模型配置 ID |
| `status` | varchar(20) | NO | DRAFT | 资源状态或会话/轮次执行状态；DRAFT/ACTIVE/DISABLED/ARCHIVED |
| `created_at` | datetime(6) | NO | CURRENT_TIMESTAMP(6) | 创建时间，保留微秒精度；DEFAULT_GENERATED |
| `updated_at` | datetime(6) | NO | CURRENT_TIMESTAMP(6) | 最后更新时间，保留微秒精度；DEFAULT_GENERATED on update CURRENT_TIMESTAMP(6) |

## 全部记录（1 条）

````json
[ {
  "id" : 2,
  "tenant_id" : "1",
  "name" : "客服 agent",
  "description" : "客服 agent",
  "active_prompt_id" : 6,
  "active_model_config_id" : 2,
  "status" : "ACTIVE",
  "created_at" : "2026-11-23 01:09:35.033770",
  "updated_at" : "2026-11-23 01:09:35.033770"
} ]
````
