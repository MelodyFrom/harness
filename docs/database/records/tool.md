# `tool` 数据记录

快照日期：2026-11-26。密钥已替换为占位值，其余字段完整保留。生成列参与记录展示，不参与 INSERT。

## 字段

| 字段 | 类型 | 可空 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | bigint unsigned | NO | null | 主键标识；auto_increment 主键 |
| `tenant_id` | char(36) | NO | null | 资源归属租户，本快照为 1；租户 ID |
| `name` | varchar(100) | NO | null | 资源名称；工具为模型调用函数名；工具名称 |
| `description` | varchar(500) | YES | null | 资源描述，供用户或模型判断用途；工具描述 |
| `type` | varchar(50) | NO | CUSTOM | 工具类型，当前示例为 HTTP；工具类型 |
| `config` | text | YES | null | 工具配置 JSON 文本，包含 URL、请求头、参数 Schema 等；工具配置 |
| `status` | varchar(20) | NO | DRAFT | 资源状态或会话/轮次执行状态；DRAFT/ACTIVE/DISABLED/ARCHIVED |
| `created_at` | datetime(6) | NO | CURRENT_TIMESTAMP(6) | 创建时间，保留微秒精度；DEFAULT_GENERATED |
| `updated_at` | datetime(6) | NO | CURRENT_TIMESTAMP(6) | 最后更新时间，保留微秒精度；DEFAULT_GENERATED on update CURRENT_TIMESTAMP(6) |

## 全部记录（1 条）

````json
[ {
  "id" : 1,
  "tenant_id" : "1",
  "name" : "weather_now",
  "description" : "查询指定城市的当前实时天气、气温和更新时间。用户询问城市天气或温度时调用；location 使用城市拼音，例如 beijing、shanghai。返回温度单位为摄氏度。",
  "type" : "HTTP",
  "config" : "{\"url\":\"https://api.seniverse.com/v3/weather/now.json?key=YOUR_SENIVERSE_API_KEY&location=beijing&language=zh-Hans&unit=c\",\"method\":\"GET\",\"headers\":{},\"parameters\":{\"required\":[\"location\"],\"type\":\"object\",\"properties\":{\"location\":{\"type\":\"string\",\"description\":\"要查询的城市拼音，如 beijing 或 shanghai\",\"default\":\"beijing\"}},\"additionalProperties\":false},\"parameterLocation\":\"QUERY\",\"timeoutSeconds\":15}",
  "status" : "ACTIVE",
  "created_at" : "2026-11-26 00:42:23.501555",
  "updated_at" : "2026-11-26 00:42:23.501555"
} ]
````
