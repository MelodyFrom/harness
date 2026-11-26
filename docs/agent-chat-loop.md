# Agent 首轮对话流程

## 调用流程

1. 页面从 Agent 管理点击“启动对话”，向 `POST /api/agents/{agentId}/sessions?tenantId=1` 发送首条用户消息，默认内容为“你好”。
2. 服务端读取 Agent 当前绑定的 ACTIVE 主提示词和 ACTIVE 模型配置，并校验它们属于当前租户。
3. 首轮 Chat Completions 请求的 `messages` 始终以主提示词作为第一条消息：

```json
[
  {"role": "system", "content": "<Agent 的主提示词>"},
  {"role": "user", "content": "<首条用户消息>"}
]
```

首条用户消息为空时，服务端仍使用“你好”作为用户消息。请求使用模型配置中的完整 Chat Completions 地址、模型名称和 API Key，固定 `stream=false`，支持文本回复及 `assistant.tool_calls`；工具执行结果以 `role=tool` 返回模型，直到得到最终回复。详见 [Skill 加载](skill-load-tool.md) 和 [HTTP 工具](http-tools.md)。

4. 服务端保存 system、user、assistant 消息以及响应 ID、结束原因、用量和耗时，页面显示模型应答。
5. 会话详情的常规对话视图隐藏 `system`，只显示 user/assistant 一问一答。悬停在消息上并点击“查看模型调用详情”可检查该轮请求的 message 数量、role、内容及安全处理后的请求体。会话列表和普通对话详情不返回主提示词；只有主动打开模型调用详情时才加载 system 消息。

## 接口

- `POST /api/agents/{agentId}/sessions?tenantId=1`：启动一次首轮调用。
- `GET /api/sessions?tenantId=1`：查询当前租户最近 100 条会话摘要。
- `GET /api/sessions/{sessionId}?tenantId=1`：查看常规 user/assistant 对话消息。
- `POST /api/sessions/{sessionId}/messages?tenantId=1`：向已有会话发送下一轮用户消息。
- `GET /api/sessions/{sessionId}/model-call?tenantId=1&turnNo=2`：查看指定轮次的模型调用详情。

模型服务返回错误时，会话标记为 `FAILED` 并保存可读错误；不会把上游响应体或 API Key 返回给前端。

全新安装请使用 [完整数据库初始化包](database/README.md)，不要叠加执行历史迁移。以下仅供尚未升级的旧库参考：已有数据库需额外执行一次 `docs/sql/chat-session-request-details.sql` 和 `docs/sql/chat-multi-turn.sql`，分别增加请求体快照和每轮模型调用记录；已有历史记录仍可根据保存的消息查看 message role 和内容，历史请求 JSON 会明确标注为还原内容，且不包含不确定的当时模型参数。
