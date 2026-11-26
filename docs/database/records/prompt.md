# `prompt` 数据记录

快照日期：2026-11-26。密钥已替换为占位值，其余字段完整保留。生成列参与记录展示，不参与 INSERT。

## 字段

| 字段 | 类型 | 可空 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | bigint unsigned | NO | null | 主键标识；auto_increment 主键 |
| `tenant_id` | char(36) | NO | null | 资源归属租户，本快照为 1；租户 ID |
| `name` | varchar(100) | NO | null | 资源名称；工具为模型调用函数名；主提示词名称 |
| `version` | int | NO | 1 | 提示词版本号；版本号 |
| `content` | mediumtext | NO | null | 完整提示词或消息正文，不截断；提示词内容 |
| `status` | varchar(20) | NO | DRAFT | 资源状态或会话/轮次执行状态；DRAFT/ACTIVE/DISABLED/ARCHIVED |
| `created_at` | datetime(6) | NO | CURRENT_TIMESTAMP(6) | 创建时间，保留微秒精度；DEFAULT_GENERATED |
| `updated_at` | datetime(6) | NO | CURRENT_TIMESTAMP(6) | 最后更新时间，保留微秒精度；DEFAULT_GENERATED on update CURRENT_TIMESTAMP(6) |
| `active_tenant_id` | char(36) | YES | null | 仅 ACTIVE 时取 tenant_id，用于单租户激活唯一约束；STORED GENERATED |

## 全部记录（1 条）

````json
[ {
  "id" : 6,
  "tenant_id" : "1",
  "name" : "customer_service_prompt_v1",
  "version" : 1,
  "content" : "你是一个专业的售后客服人员，根据你所拥有的 skill 与 工具，从容、友好地回答客户提出来的问题。",
  "status" : "ACTIVE",
  "created_at" : "2026-11-23 00:25:44.882839",
  "updated_at" : "2026-11-23 00:25:50.098502",
  "active_tenant_id" : "1"
} ]
````
