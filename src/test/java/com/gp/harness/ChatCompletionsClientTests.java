package com.gp.harness;

import com.gp.harness.model.ChatSession.ChatMessage;
import com.gp.harness.model.ModelConfig;
import com.gp.harness.service.ChatCompletionsClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ChatCompletionsClientTests {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void sendsSystemFirstWithConfiguredModelAndParsesReply() throws Exception {
        var requestBody = new AtomicReference<String>();
        var authorization = new AtomicReference<String>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] response = """
                    {"id":"chat-test","choices":[{"message":{"role":"assistant","content":"你好，我可以帮你什么？"},"finish_reason":"stop"}],"usage":{"total_tokens":24}}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            var config = config(server, "{\"temperature\":0.2,\"messages\":[],\"stream\":true,\"tools\":[{}],\"custom_secret\":\"parameter-secret\"}");
            var client = new ChatCompletionsClient(mapper);
            var messages = List.of(new ChatMessage("system", "你是一位客服"), new ChatMessage("user", "你好", 1));
            var prepared = client.prepare(config, messages);
            assertFalse(prepared.detailsJson().contains("test-secret"));
            assertFalse(prepared.detailsJson().contains("parameter-secret"));
            assertTrue(prepared.json().contains("parameter-secret"));
            assertEquals("你是一位客服", mapper.readTree(prepared.detailsJson()).path("messages").get(0).path("content").asText());
            var result = client.complete(config, prepared);
            var body = mapper.readTree(requestBody.get());
            assertEquals("configured-model", body.path("model").asText());
            assertEquals("system", body.path("messages").get(0).path("role").asText());
            assertFalse(body.path("messages").get(0).has("turnNo"));
            assertEquals("你是一位客服", body.path("messages").get(0).path("content").asText());
            assertEquals("user", body.path("messages").get(1).path("role").asText());
            assertFalse(body.path("stream").asBoolean());
            assertFalse(body.has("tools"));
            assertEquals(0.2, body.path("temperature").asDouble());
            assertEquals("Bearer test-secret", authorization.get());
            assertEquals("你好，我可以帮你什么？", result.content());
            assertEquals("chat-test", result.responseId());
            assertEquals("stop", result.finishReason());
            assertEquals(24, mapper.readTree(result.usageJson()).path("total_tokens").asInt());
        } finally { server.stop(0); }
    }

    @Test
    void declaresSkillLoadToolAndParsesToolCallResponse() throws Exception {
        var requestBody = new AtomicReference<String>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = """
                    {"id":"chat-tool","choices":[{"message":{"role":"assistant","content":null,"tool_calls":[{"id":"call_1","type":"function","function":{"name":"skill_load","arguments":"{\\\"skill_name\\\":\\\"订单查询\\\"}"}}]},"finish_reason":"tool_calls"}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            var client = new ChatCompletionsClient(mapper);
            var config = config(server);
            var prepared = client.prepare(config, List.of(new ChatMessage("system", "系统提示"), new ChatMessage("user", "查订单")), true);
            var body = mapper.readTree(prepared.json());
            assertEquals("skill_load", body.path("tools").get(0).path("function").path("name").asText());
            assertEquals("auto", body.path("tool_choice").asText());
            var result = client.complete(config, prepared);
            assertEquals("tool_calls", result.finishReason());
            assertEquals("call_1", result.toolCalls().get(0).id());
            assertEquals("skill_load", result.toolCalls().get(0).name());
            assertEquals("订单查询", result.toolCalls().get(0).arguments().get("skill_name"));
            assertTrue(result.assistantToolCallsJson().contains("call_1"));
            var followUp = client.prepare(config, List.of(
                    new ChatMessage("assistant", null, null, null, null, result.assistantToolCallsJson()),
                    new ChatMessage("tool", "# 订单查询\n完整 Skill 文本", null, "call_1", "skill_load", null)), true);
            var followUpMessages = mapper.readTree(followUp.json()).path("messages");
            assertEquals("assistant", followUpMessages.get(0).path("role").asText());
            assertEquals("skill_load", followUpMessages.get(0).path("tool_calls").get(0).path("function").path("name").asText());
            assertEquals("tool", followUpMessages.get(1).path("role").asText());
            assertEquals("call_1", followUpMessages.get(1).path("tool_call_id").asText());
            assertEquals("skill_load", followUpMessages.get(1).path("name").asText());
            assertEquals("# 订单查询\n完整 Skill 文本", followUpMessages.get(1).path("content").asText());
            assertEquals("skill_load", mapper.readTree(requestBody.get()).path("tools").get(0).path("function").path("name").asText());
        } finally { server.stop(0); }
    }

    @Test
    void rejectsProviderErrorsAndMalformedResponsesWithoutExposingProviderBody() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var status = new java.util.concurrent.atomic.AtomicInteger(401);
        var response = new AtomicReference<>("private-provider-response test-secret");
        server.createContext("/v1/chat/completions", exchange -> {
            exchange.getRequestBody().readAllBytes();
            byte[] bytes = response.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status.get(), bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            var client = new ChatCompletionsClient(mapper);
            var messages = List.of(new ChatMessage("system", "system only"));
            var error = assertThrows(ChatCompletionsClient.ModelCallException.class,
                    () -> client.complete(config(server), client.prepare(config(server, "{}"), messages)));
            assertTrue(error.getMessage().contains("401"));
            assertFalse(error.getMessage().contains("test-secret"));
            status.set(200);
            response.set("{\"choices\":[]}");
            assertThrows(ChatCompletionsClient.ModelCallException.class, () -> client.complete(config(server), client.prepare(config(server, "{}"), messages)));
            response.set("{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":null}}]}");
            assertThrows(ChatCompletionsClient.ModelCallException.class, () -> client.complete(config(server), client.prepare(config(server, "{}"), messages)));
        } finally { server.stop(0); }
    }

    private ModelConfig config(HttpServer server, String parameters) {
        return new ModelConfig(1L, "1", "test", "openai-compatible", "configured-model",
                "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/chat/completions", "test-secret", parameters,
                "ACTIVE", null, null);
    }

    private ModelConfig config(HttpServer server) { return config(server, "{}"); }
}
