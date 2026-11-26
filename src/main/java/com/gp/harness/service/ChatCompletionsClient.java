package com.gp.harness.service;

import com.gp.harness.model.ChatSession.ChatMessage;
import com.gp.harness.model.ModelConfig;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ChatCompletionsClient {
    public static final String SKILL_LOAD_TOOL = "skill_load";
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public ChatCompletionsClient(ObjectMapper mapper) { this.mapper = mapper; }

    public record ToolCall(String id, String name, Map<String, Object> arguments) {}
    public record Completion(String content, String responseId, String finishReason, String usageJson,
                             String assistantToolCallsJson, List<ToolCall> toolCalls) {
        public Completion(String content, String responseId, String finishReason, String usageJson) {
            this(content, responseId, finishReason, usageJson, null, List.of());
        }
    }
    public record PreparedRequest(String json, String detailsJson) {}

    public static class ModelCallException extends RuntimeException {
        public ModelCallException(String message) { super(message); }
    }

    public PreparedRequest prepare(ModelConfig config, List<ChatMessage> messages) { return prepare(config, messages, false); }

    public PreparedRequest prepare(ModelConfig config, List<ChatMessage> messages, boolean skillLoadAvailable) {
        return prepare(config, messages, skillLoadAvailable, List.of());
    }

    public PreparedRequest prepare(ModelConfig config, List<ChatMessage> messages, boolean skillLoadAvailable,
                                   List<Map<String, Object>> httpTools) {
        try {
            Map<String, Object> body = requestBody(config, messages, skillLoadAvailable, httpTools);
            return new PreparedRequest(mapper.writeValueAsString(body), mapper.writeValueAsString(redactSecrets(body)));
        } catch (Exception e) {
            throw new ModelCallException("模型请求参数无效，请检查模型配置");
        }
    }

    private Object redactSecrets(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> safe = new LinkedHashMap<>();
            map.forEach((key, item) -> {
                String name = String.valueOf(key);
                safe.put(name, name.toLowerCase().matches(".*(api.?key|authorization|access.?token|secret|password).*")
                        ? "[已隐藏]" : redactSecrets(item));
            });
            return safe;
        }
        if (value instanceof List<?> list) {
            List<Object> safe = new ArrayList<>();
            for (Object item : list) safe.add(redactSecrets(item));
            return safe;
        }
        return value;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> requestBody(ModelConfig config, List<ChatMessage> messages, boolean skillLoadAvailable, List<Map<String, Object>> httpTools) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        if (config.parameters() != null && !config.parameters().isBlank()) body.putAll(mapper.readValue(config.parameters(), Map.class));
        for (String key : List.of("tools", "tool_choice", "functions", "function_call", "stream_options")) body.remove(key);
        body.put("model", config.modelName());
        body.put("messages", messages.stream().map(this::messageMap).toList());
        var declarations = new ArrayList<Map<String, Object>>(httpTools);
        if (skillLoadAvailable) {
            declarations.add(Map.of("type", "function", "function", Map.of(
                    "name", SKILL_LOAD_TOOL,
                    "description", "Load the full text of one skill assigned to this agent by its exact name.",
                    "parameters", Map.of("type", "object", "properties", Map.of(
                            "skill_name", Map.of("type", "string", "description", "Exact name of an available skill")),
                            "required", List.of("skill_name"), "additionalProperties", false))));
        }
        if (!declarations.isEmpty()) {
            body.put("tools", declarations);
            body.put("tool_choice", "auto");
        }
        body.put("stream", false);
        body.put("n", 1);
        return body;
    }

    private Map<String, Object> messageMap(ChatMessage message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("role", message.role());
        result.put("content", message.content());
        if (message.name() != null) result.put("name", message.name());
        if (message.toolCallId() != null) result.put("tool_call_id", message.toolCallId());
        if (message.toolCallsJson() != null) {
            try { result.put("tool_calls", mapper.readValue(message.toolCallsJson(), List.class)); }
            catch (Exception e) { throw new ModelCallException("会话中保存的 tool_calls 格式无效"); }
        }
        return result;
    }

    public Completion complete(ModelConfig config, PreparedRequest prepared) {
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(config.endpoint()))
                    .timeout(Duration.ofSeconds(90)).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(prepared.json()));
            if (config.apiKey() != null && !config.apiKey().isBlank()) request.header("Authorization", "Bearer " + config.apiKey());
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ModelCallException("模型服务返回 HTTP " + response.statusCode() + "，请检查模型配置和服务可用性");
            }
            var root = mapper.readTree(response.body());
            var choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) throw new ModelCallException("模型响应缺少 choices");
            var choice = choices.get(0);
            var message = choice.path("message");
            if (!"assistant".equals(message.path("role").asText())) throw new ModelCallException("模型响应不是 assistant 消息");
            List<ToolCall> toolCalls = new ArrayList<>();
            String toolCallsJson = null;
            var toolCallsNode = message.path("tool_calls");
            if (toolCallsNode.isArray() && !toolCallsNode.isEmpty()) {
                toolCallsJson = mapper.writeValueAsString(toolCallsNode);
                for (var call : toolCallsNode) {
                    String callId = call.path("id").asText("");
                    String name = call.path("function").path("name").asText("");
                    var argumentsNode = call.path("function").path("arguments");
                    String argumentsJson = argumentsNode.isString() ? argumentsNode.asText() : argumentsNode.toString();
                    Map<String, Object> arguments = mapper.readValue(argumentsJson.isBlank() ? "{}" : argumentsJson, Map.class);
                    if (callId.isBlank() || name.isBlank()) throw new ModelCallException("模型 tool_call 缺少 id 或 function name");
                    toolCalls.add(new ToolCall(callId, name, arguments));
                }
            }
            var content = message.path("content");
            String text = content.isString() ? content.asText() : message.path("refusal").asText(null);
            String finishReason = choice.path("finish_reason").asText(null);
            if (toolCalls.isEmpty() && (text == null || text.isBlank())) throw new ModelCallException("模型未返回文本应答");
            if (!toolCalls.isEmpty() && !"tool_calls".equals(finishReason)) throw new ModelCallException("模型 tool_call 响应的 finish_reason 无效");
            return new Completion(text, root.path("id").asText(null), finishReason,
                    root.has("usage") ? mapper.writeValueAsString(root.get("usage")) : null, toolCallsJson, List.copyOf(toolCalls));
        } catch (ModelCallException e) {
            throw e;
        } catch (HttpTimeoutException e) {
            throw new ModelCallException("模型调用超时，请稍后重新发起会话");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ModelCallException("模型调用已中断");
        } catch (Exception e) {
            throw new ModelCallException("模型调用失败，请检查 Chat Completions 地址、网络和模型参数");
        }
    }
}
