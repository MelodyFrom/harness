package com.gp.harness;

import com.gp.harness.model.HttpTool;
import com.gp.harness.repository.HttpToolRepository;
import com.gp.harness.service.HttpToolService;
import com.gp.harness.service.ChatCompletionsClient;
import com.gp.harness.model.ChatSession.ChatMessage;
import com.gp.harness.model.ModelConfig;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HttpToolServiceTests {
    final ObjectMapper mapper = new ObjectMapper();
    final HttpToolRepository repository = mock(HttpToolRepository.class);
    final HttpToolService service = new HttpToolService(repository, mapper);
    Map<String, Object> schema() { return Map.of("type", "object", "properties", Map.of("location", Map.of("type", "string", "description", "城市", "default", "beijing")), "required", List.of("location")); }
    HttpTool tool(String url, String method, String location) {
        var saved = service.normalize(new HttpTool.SaveRequest("1", "weather_now", "查询城市天气", new HttpTool.Config(url, method, Map.of("X-API-Key", "private-header-value"), schema(), location, 1), "ACTIVE"));
        return new HttpTool(8L,"1",saved.name(),saved.description(),"HTTP", saved.config(),"ACTIVE",null,null);
    }
    @Test void getUsesConfiguredCredentialsAndEncodesModelArgumentsWithoutExposingSecrets() throws Exception {
        var query = new AtomicReference<String>(); var header = new AtomicReference<String>();
        var hits = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/weather", e -> {
            hits.incrementAndGet(); query.set(e.getRequestURI().getRawQuery()); header.set(e.getRequestHeaders().getFirst("X-API-Key"));
            byte[] bytes = "{\"weather\":\"sunny\",\"echoKey\":\"private-url-value\",\"header\":\"private-header-value\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            e.sendResponseHeaders(200, bytes.length); e.getResponseBody().write(bytes); e.close();
        }); server.start();
        try {
            var tool = tool("http://127.0.0.1:" + server.getAddress().getPort() + "/weather?key=private-url-value&location=beijing&unit=c", "GET", "QUERY");
            when(repository.assigned("1", 9)).thenReturn(List.of(tool));
            var result = mapper.readTree(service.executeAssigned("1", 9, "weather_now", Map.of("location", "上海 &x=1")));
            assertTrue(result.path("success").asBoolean());
            assertTrue(query.get().contains("key=private-url-value"));
            assertTrue(query.get().contains("unit=c"));
            assertTrue(query.get().contains("%26x%3D1"));
            assertEquals("private-header-value", header.get());
            assertFalse(result.toString().contains("private-url-value"));
            assertFalse(result.toString().contains("private-header-value"));
            var definitions = service.definitions("1", 9);
            assertFalse(mapper.writeValueAsString(definitions).contains("private-"));
            var client = new ChatCompletionsClient(mapper);
            var model = new ModelConfig(1L,"1","test","compatible","model","http://localhost/model",null,"{}","ACTIVE",null,null);
            var request = mapper.readTree(client.prepare(model, List.of(new ChatMessage("user","天气")), true, definitions).json());
            assertEquals(2, request.path("tools").size());
            assertEquals("weather_now", request.path("tools").get(0).path("function").path("name").asText());
            assertEquals("skill_load", request.path("tools").get(1).path("function").path("name").asText());
            assertFalse(request.toString().contains("private-"));
            assertFalse(mapper.readTree(service.executeAssigned("1", 9, "weather_now", Map.of("key", "override"))).path("success").asBoolean());
            assertFalse(mapper.readTree(service.executeAssigned("1", 9, "weather_now", Map.of("location", 42))).path("success").asBoolean());
            assertFalse(mapper.readTree(service.executeAssigned("2", 9, "weather_now", Map.of())).path("success").asBoolean());
            assertFalse(mapper.readTree(service.executeAssigned("1", 10, "weather_now", Map.of())).path("success").asBoolean());
            assertFalse(mapper.readTree(service.executeAssigned("1", 9, "unknown", Map.of())).path("success").asBoolean());
            assertEquals(1, hits.get());
        } finally { server.stop(0); }
    }
    @Test void postSendsJsonAndReturnsHttpFailureToModel() throws Exception {
        var body = new AtomicReference<String>(); var contentType = new AtomicReference<String>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/weather", e -> {
            body.set(new String(e.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)); contentType.set(e.getRequestHeaders().getFirst("Content-Type"));
            byte[] bytes = "{\"error\":\"quota exceeded\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            e.sendResponseHeaders(429, bytes.length); e.getResponseBody().write(bytes); e.close();
        }); server.start();
        try {
            var tool = tool("http://127.0.0.1:" + server.getAddress().getPort() + "/weather", "POST", "BODY");
            var result = mapper.readTree(service.execute(tool, Map.of()));
            assertEquals("beijing", mapper.readTree(body.get()).path("location").asText());
            assertEquals("application/json", contentType.get());
            assertFalse(result.path("success").asBoolean()); assertEquals(429, result.path("statusCode").asInt());
        } finally { server.stop(0); }
    }
    @Test void handlesOversizedResponsesAndTimeouts() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/large", e -> {
            byte[] bytes = new byte[131073];
            e.sendResponseHeaders(200, bytes.length);
            try { e.getResponseBody().write(bytes); } finally { e.close(); }
        });
        server.createContext("/slow", e -> {
            try { Thread.sleep(2000); e.sendResponseHeaders(200, 0); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); } finally { e.close(); }
        });
        server.start();
        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            var large = mapper.readTree(service.execute(tool(base + "/large", "GET", "QUERY"), Map.of()));
            assertFalse(large.path("success").asBoolean());
            assertTrue(large.path("error").asText().contains("128 KB"));
            var slow = mapper.readTree(service.execute(tool(base + "/slow", "GET", "QUERY"), Map.of()));
            assertFalse(slow.path("success").asBoolean());
            assertTrue(slow.path("error").asText().contains("超时"));
        } finally { server.stop(0); }
    }

    @Test void validatesReservedToolNamesAndSchemas() {
        assertThrows(IllegalArgumentException.class, () -> service.normalize(new HttpTool.SaveRequest("1","skill_load","用途",new HttpTool.Config("https://example.com","GET",Map.of(),schema(),"QUERY",5),"ACTIVE")));
        assertThrows(IllegalArgumentException.class, () -> service.normalize(new HttpTool.SaveRequest("1","weather","用途",new HttpTool.Config("file:///tmp/key","GET",Map.of(),schema(),"QUERY",5),"ACTIVE")));
        var badSchema = Map.<String,Object>of("type","object","properties",Map.of("key",Map.of("type","string")));
        assertThrows(IllegalArgumentException.class, () -> service.normalize(new HttpTool.SaveRequest("1","weather","用途",new HttpTool.Config("https://example.com","GET",Map.of(),badSchema,"QUERY",5),"ACTIVE")));
    }
}
