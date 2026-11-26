# Skill 按需加载

Agent 对话请求会把 Agent 当前启用且已绑定的 Skill 名称和描述追加到 system prompt 的 `<available_skills>` 区块。存在可用 Skill 时，请求会声明 OpenAI Chat Completions function tool `skill_load`，参数为 Skill 的精确名称 `skill_name`。

当模型返回 `finish_reason: tool_calls`，服务端按 `tool_call_id` 处理调用。对于 `skill_load`，从当前租户、当前 Agent 已绑定且 ACTIVE 的 Skill 中读取 `definition`（完整 SKILL.md）。服务端向模型追加 assistant `tool_calls` 消息与 `role: tool` 结果，再次调用模型。每轮最多处理 8 组工具调用；找不到或不可访问的 Skill 会返回错误结果，不会暴露其他租户资源。

工具调用消息会保存在会话历史中，以供后续轮次按 Chat Completions 协议继续传递；普通会话记录界面仍只展示用户消息和最终 assistant 回复。模型调用详情保留完整请求消息与工具声明。

升级已有数据库时执行 `docs/sql/skill-load-chat-messages.sql`。

当前同时支持注册的 HTTP 工具，详见 [HTTP 工具](http-tools.md)。
