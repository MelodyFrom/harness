# `model_config` 数据记录

快照日期：2026-11-26。密钥已替换为占位值，其余字段完整保留。生成列参与记录展示，不参与 INSERT。

## 字段

| 字段 | 类型 | 可空 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | bigint unsigned | NO | null | 主键标识；auto_increment 主键 |
| `tenant_id` | char(36) | NO | null | 资源归属租户，本快照为 1；租户 ID |
| `name` | varchar(100) | NO | null | 资源名称；工具为模型调用函数名；配置名称 |
| `provider` | varchar(50) | NO | null | 模型服务提供方标识；模型提供商 |
| `model_name` | varchar(100) | NO | null | 服务端实际模型名称；会话中为创建时保存的名称；模型名称 |
| `endpoint` | varchar(500) | YES | null | 完整 Chat Completions 请求地址；模型服务地址 |
| `api_key` | varchar(500) | YES | null | 明文模型密钥，快照已替换为占位值；模型 API Key 明文 |
| `parameters` | json | YES | null | 模型请求参数 JSON；调用参数 |
| `status` | varchar(20) | NO | DRAFT | 资源状态或会话/轮次执行状态；DRAFT/ACTIVE/DISABLED/ARCHIVED |
| `created_at` | datetime(6) | NO | CURRENT_TIMESTAMP(6) | 创建时间，保留微秒精度；DEFAULT_GENERATED |
| `updated_at` | datetime(6) | NO | CURRENT_TIMESTAMP(6) | 最后更新时间，保留微秒精度；DEFAULT_GENERATED on update CURRENT_TIMESTAMP(6) |

## 全部记录（1 条）

````json
[ {
  "id" : 2,
  "tenant_id" : "1",
  "name" : "DeepSeek-V4.1-Flash-1017",
  "provider" : "deepseek",
  "model_name" : "deepseek-flash",
  "endpoint" : "https://api.deepseek.com/chat/completions",
  "api_key" : "YOUR_MODEL_API_KEY",
  "parameters" : "{\"temperature\": 0.7}",
  "status" : "ACTIVE",
  "created_at" : "2026-11-08 23:12:34.465689",
  "updated_at" : "2026-11-08 23:46:03.381186"
} ]
````
