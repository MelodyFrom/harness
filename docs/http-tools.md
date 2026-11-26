# HTTP 工具

工具管理支持创建、编辑、删除、启用/停用与试运行 HTTP 工具。默认租户为 `1`，工具保存到现有 `tool` 表，`type=HTTP`，结构化配置以 JSON 保存到 `config`。不需要新增数据库表或字段。

## 配置方式

- 名称是 OpenAI function 名称，允许 1～64 位英文、数字、下划线和短横线，首位不能是数字。`skill_load` 为保留名称。
- 用途供模型判断何时调用工具。
- URL 和请求头由服务端保存，URL 可以直接携带固定的 key 等参数。
- 参数定义使用 JSON Schema object，支持 string、number、integer、boolean，以及必填和默认值。管理页面可直接添加参数，也可从 URL 读取非敏感查询参数。
- 参数发送位置可选 QUERY 或 JSON BODY，GET 仅支持 QUERY。QUERY 参数会覆盖 URL 中同名参数，其余固定参数保留。
- 支持 GET、POST、PUT、PATCH、DELETE，超时可设为 1～60 秒。
- 密钥应放在固定 URL 或请求头中，不允许声明为模型填写的参数。

## API

所有读取、编辑、删除、试运行操作通过 `tenantId` 隔离。

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| GET | `/api/tools?tenantId=1` | 列表 |
| POST | `/api/tools` | 新增，body 包含 tenantId、name、description、status、config |
| GET | `/api/tools/{id}?tenantId=1` | 详情 |
| PUT | `/api/tools/{id}?tenantId=1` | 编辑 |
| DELETE | `/api/tools/{id}?tenantId=1` | 删除，同时解除 Agent 关联 |
| POST | `/api/tools/{id}/test?tenantId=1` | 试运行，body 为 `{"arguments":{"location":"beijing"}}` |

新增示例（使用自己的认证信息）：

```json
{
  "tenantId": "1",
  "name": "weather_now",
  "description": "查询指定城市当前实时天气和温度，城市参数使用拼音。",
  "status": "ACTIVE",
  "config": {
    "url": "https://api.seniverse.com/v3/weather/now.json?key=YOUR_KEY&language=zh-Hans&unit=c",
    "method": "GET",
    "headers": {},
    "parameterLocation": "QUERY",
    "timeoutSeconds": 15,
    "parameters": {
      "type": "object",
      "properties": {
        "location": {"type": "string", "description": "城市拼音，例如 beijing", "default": "beijing"}
      },
      "required": ["location"],
      "additionalProperties": false
    }
  }
}
```

## Agent 调用

工具设为 ACTIVE 后，在 Agent 编辑页面勾选绑定。每轮 Chat Completions 请求声明当前租户、当前 Agent 已绑定、已启用的 HTTP 工具，并可同时包含 `skill_load`。模型只能看到工具名、用途和参数定义，不会接收工具 URL 或请求头。

模型返回 `assistant.tool_calls` 后，服务端再次校验绑定与启用状态，验证参数并调用 HTTP 接口。结果以 `role=tool` 和对应 `tool_call_id` 传回模型，内容包含 `success`、`statusCode` 和 `data`。未知工具、非法参数、网络超时会转为工具错误结果，由模型继续处理；非 2xx 响应包含 `success=false`。每轮最多执行 8 组工具调用，单次 HTTP 返回限制为 128 KB，接口重定向不自动跟随。

工具调用消息和响应会持久保存，后续对话继续携带完整上下文。普通对话列表仅显示提问和最终回复，调用详情可查看工具请求和响应。
