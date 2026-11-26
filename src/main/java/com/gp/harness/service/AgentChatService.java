package com.gp.harness.service;

import com.gp.harness.model.ChatSession;
import com.gp.harness.model.ChatSession.ChatMessage;
import com.gp.harness.model.StartChatRequest;
import com.gp.harness.model.Skill;
import com.gp.harness.model.Agent;
import com.gp.harness.model.ModelConfig;
import com.gp.harness.repository.AgentResourceRepository;
import com.gp.harness.repository.ChatSessionRepository;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AgentChatService {
    private final AgentService agents;
    private final PromptService prompts;
    private final ModelConfigService models;
    private final ChatCompletionsClient client;
    private final ChatSessionRepository sessions;
    private final AgentResourceRepository resources;
    private final HttpToolService httpTools;
    private static final int MAX_TOOL_ROUNDS = 8;

    public AgentChatService(AgentService agents, PromptService prompts, ModelConfigService models,
                            ChatCompletionsClient client, ChatSessionRepository sessions, AgentResourceRepository resources, HttpToolService httpTools) {
        this.agents = agents;
        this.prompts = prompts;
        this.models = models;
        this.client = client;
        this.sessions = sessions;
        this.resources = resources;
        this.httpTools = httpTools;
    }

    public ChatSession start(String tenantId, long agentId, StartChatRequest request) {
        String tenant = tenant(tenantId);
        var agent = agents.get(tenant, agentId);
        if (!"ACTIVE".equals(agent.status())) throw new IllegalArgumentException("请先启用 Agent 后再启动对话");
        if (agent.activePromptId() == null || agent.activeModelConfigId() == null) throw new IllegalArgumentException("Agent 尚未配置主提示词或模型");
        var prompt = prompts.get(tenant, agent.activePromptId());
        var model = models.get(tenant, agent.activeModelConfigId());
        if (!"ACTIVE".equals(prompt.status()) || !"ACTIVE".equals(model.status())) {
            throw new IllegalArgumentException("Agent 绑定的主提示词和模型必须处于 ACTIVE 状态");
        }
        if (prompt.content() == null || prompt.content().isBlank()) throw new IllegalArgumentException("主提示词内容不能为空");
        validateModelEndpoint(model.endpoint());
        List<ChatMessage> messages = new ArrayList<>();
        var skills = resources.activeAssignedSkills(tenant, agent.id());
        messages.add(new ChatMessage("system", systemPrompt(prompt.content(), skills), null));
        String userMessage = request == null || request.message() == null || request.message().isBlank() ? "你好" : request.message().trim();
        messages.add(new ChatMessage("user", userMessage, 1));
        var toolDefinitions = httpTools.definitions(tenant, agent.id());
        ChatCompletionsClient.PreparedRequest prepared;
        try { prepared = prepare(model, messages, !skills.isEmpty(), toolDefinitions); }
        catch (ChatCompletionsClient.ModelCallException e) { throw new IllegalArgumentException(e.getMessage()); }
        String id = UUID.randomUUID().toString();
        sessions.create(id, agent, model, prepared.detailsJson(), messages);
        long start = System.nanoTime();
        // Keep the external model call outside database transactions.
        try {
            runLoop(tenant, agent, model, id, 1, messages.size(), messages, prepared, !skills.isEmpty(), toolDefinitions, start);
        } catch (ChatCompletionsClient.ModelCallException e) {
            sessions.fail(tenant, id, 1, e.getMessage(), elapsed(start));
        }
        return get(tenant, id);
    }

    public ChatSession nextMessage(String tenantId, String sessionId, StartChatRequest request) {
        String tenant = tenant(tenantId);
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new IllegalArgumentException("请输入本轮问题");
        }
        ChatSession existing = get(tenant, sessionId);
        var agent = agents.get(tenant, existing.agentId());
        if (!"ACTIVE".equals(agent.status())) throw new IllegalArgumentException("Agent 已停用，不能继续对话");
        var model = models.get(tenant, existing.modelConfigId());
        if (!"ACTIVE".equals(model.status())) throw new IllegalArgumentException("会话所用模型已停用，不能继续对话");
        validateModelEndpoint(model.endpoint());

        var toolDefinitions = httpTools.definitions(tenant, agent.id());
        var turn = sessions.beginTurn(tenant, sessionId, request.message().trim())
                .orElseThrow(() -> new IllegalArgumentException("会话不存在"));
        long start = System.nanoTime();
        try {
            var skills = resources.activeAssignedSkills(tenant, agent.id());
            var messages = new ArrayList<>(turn.messages());
            var prepared = prepare(model, messages, !skills.isEmpty(), toolDefinitions);
            sessions.recordRequest(tenant, sessionId, turn.turnNo(), prepared.detailsJson());
            runLoop(tenant, agent, model, sessionId, turn.turnNo(), turn.assistantSequence(), messages, prepared, !skills.isEmpty(), toolDefinitions, start);
        } catch (ChatCompletionsClient.ModelCallException e) {
            sessions.fail(tenant, sessionId, turn.turnNo(), e.getMessage(), elapsed(start));
        }
        return get(tenant, sessionId);
    }

    private void runLoop(String tenant, Agent agent, ModelConfig model, String sessionId, int turnNo,
                         int sequence, List<ChatMessage> messages, ChatCompletionsClient.PreparedRequest prepared,
                         boolean toolsAvailable, List<java.util.Map<String, Object>> toolDefinitions, long start) {
        var intermediate = new ArrayList<ChatMessage>();
        for (int round = 0; round <= MAX_TOOL_ROUNDS; round++) {
            var result = client.complete(model, prepared);
            if (result.toolCalls().isEmpty()) {
                if (intermediate.isEmpty()) sessions.complete(tenant, sessionId, turnNo, sequence, result, elapsed(start));
                else sessions.completeWithTools(tenant, sessionId, turnNo, sequence, result, elapsed(start), intermediate);
                return;
            }
            if (round == MAX_TOOL_ROUNDS) throw new ChatCompletionsClient.ModelCallException("已达到工具调用轮数上限（8），请调整问题后重试");
            intermediate.add(new ChatMessage("assistant", result.content(), turnNo, null, null, result.assistantToolCallsJson()));
            messages.add(intermediate.getLast());
            for (var call : result.toolCalls()) {
                String content;
                if (!ChatCompletionsClient.SKILL_LOAD_TOOL.equals(call.name())) {
                    content = httpTools.executeAssigned(tenant, agent.id(), call.name(), call.arguments());
                } else {
                    Object name = call.arguments().get("skill_name");
                    if (!(name instanceof String skillName) || skillName.isBlank()) {
                        content = "{\"error\":\"skill_name 必须为非空字符串\"}";
                    } else {
                        try {
                            content = resources.findActiveAssignedSkill(tenant, agent.id(), skillName)
                                    .map(Skill::definition).filter(definition -> definition != null && !definition.isBlank())
                                    .orElse("{\"error\":\"Skill 不存在、未激活或内容为空\"}");
                        } catch (RuntimeException e) {
                            throw new ChatCompletionsClient.ModelCallException("加载 Skill 失败，请检查 Skill 配置和数据库状态");
                        }
                    }
                }
                var response = new ChatMessage("tool", content, turnNo, call.id(), null, null);
                messages.add(response);
                intermediate.add(response);
            }
            prepared = prepare(model, messages, toolsAvailable, toolDefinitions);
            sessions.recordRequest(tenant, sessionId, turnNo, prepared.detailsJson());
        }
    }

    private ChatCompletionsClient.PreparedRequest prepare(ModelConfig model, List<ChatMessage> messages,
                                                          boolean skillsAvailable, List<java.util.Map<String, Object>> definitions) {
        return definitions.isEmpty() ? client.prepare(model, List.copyOf(messages), skillsAvailable)
                : client.prepare(model, List.copyOf(messages), skillsAvailable, definitions);
    }

    private String systemPrompt(String prompt, List<Skill> skills) {
        var result = new StringBuilder(prompt).append("\n\n<available_skills>\n");
        for (var skill : skills) result.append("  <skill><name>").append(xml(skill.name()))
                .append("</name><description>").append(xml(skill.description())).append("</description></skill>\n");
        return result.append("</available_skills>").toString();
    }

    private String xml(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
    }

    public List<ChatSession> list(String tenantId) { return sessions.list(tenant(tenantId)); }
    public ChatSession get(String tenantId, String id) {
        return sessions.findById(tenant(tenantId), id).orElseThrow(() -> new IllegalArgumentException("会话不存在"));
    }
    public ChatSession modelCall(String tenantId, String id, Integer turnNo) {
        return sessions.findModelCall(tenant(tenantId), id, turnNo).orElseThrow(() -> new IllegalArgumentException("会话或模型调用记录不存在"));
    }
    private void validateModelEndpoint(String address) {
        if (address == null || address.isBlank()) throw new IllegalArgumentException("模型服务地址不能为空");
        URI endpoint;
        try { endpoint = URI.create(address); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("模型服务地址无效"); }
        if (!("http".equalsIgnoreCase(endpoint.getScheme()) || "https".equalsIgnoreCase(endpoint.getScheme())) || endpoint.getHost() == null) {
            throw new IllegalArgumentException("模型服务地址必须是完整的 HTTP/HTTPS Chat Completions 地址");
        }
    }
    private long elapsed(long start) { return (System.nanoTime() - start) / 1_000_000; }
    private String tenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) throw new IllegalArgumentException("tenantId 不能为空");
        return tenantId.trim();
    }
}
