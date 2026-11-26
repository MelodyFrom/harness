package com.gp.harness.service;

import com.gp.harness.model.HttpTool;
import com.gp.harness.repository.HttpToolRepository;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

@Service
public class HttpToolService {
    private final HttpToolRepository repository;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
    public HttpToolService(HttpToolRepository repository, ObjectMapper mapper) { this.repository = repository; this.mapper = mapper; }
    public List<HttpTool> list(String tenant) { return repository.list(tenant(tenant)); }
    public HttpTool get(String tenant, long id) { return repository.get(tenant(tenant), id).orElseThrow(() -> new IllegalArgumentException("工具不存在")); }
    public HttpTool create(HttpTool.SaveRequest r) { return repository.create(normalize(r)); }
    public HttpTool update(String tenant, long id, HttpTool.SaveRequest r) {
        get(tenant, id);
        if (r == null || !tenant(tenant).equals(tenant(r.tenantId()))) throw new IllegalArgumentException("租户信息不一致");
        return repository.update(tenant(tenant), id, normalize(r));
    }
    public void delete(String tenant, long id) { if (repository.delete(tenant(tenant), id) == 0) throw new IllegalArgumentException("工具不存在"); }
    public List<Map<String, Object>> definitions(String tenant, long agentId) {
        return repository.assigned(tenant(tenant), agentId).stream().map(tool -> Map.<String, Object>of("type", "function", "function", Map.of("name", tool.name(), "description", tool.description(), "parameters", tool.config().parameters()))).toList();
    }
    public String executeAssigned(String tenant, long agentId, String name, Map<String, Object> arguments) {
        try {
            var tool = repository.assigned(tenant(tenant), agentId).stream().filter(t -> t.name().equals(name)).findFirst();
            if (tool.isEmpty()) return error("工具不存在、未启用或未绑定当前 Agent");
            return execute(tool.get(), arguments);
        } catch (RuntimeException e) { return error("读取 HTTP 工具配置失败，请检查工具配置"); }
    }
    public Map<String, Object> test(String tenant, long id, Map<String, Object> arguments) {
        long start = System.nanoTime();
        String result = execute(get(tenant, id), arguments);
        var parsed = mapper.readTree(result);
        return Map.of("success", parsed.path("success").asBoolean(), "content", result, "latencyMs", (System.nanoTime() - start) / 1_000_000);
    }
    public HttpTool.SaveRequest normalize(HttpTool.SaveRequest r) {
        if (r == null) throw new IllegalArgumentException("工具配置不能为空");
        String tenant = tenant(r.tenantId());
        if (r.name() == null || !r.name().matches("[a-zA-Z_][a-zA-Z0-9_-]{0,63}") || "skill_load".equals(r.name())) throw new IllegalArgumentException("工具名称需为 1～64 位英文、数字、下划线或短横线，不能使用 skill_load");
        if (r.description() == null || r.description().isBlank() || r.description().length() > 500) throw new IllegalArgumentException("请填写 1～500 字的工具用途，供模型判断何时调用");
        var config = r.config();
        if (config == null) throw new IllegalArgumentException("HTTP 配置不能为空");
        URI uri;
        try { uri = URI.create(config.url()); } catch (Exception e) { throw new IllegalArgumentException("接口 URL 无效"); }
        if (!Set.of("http", "https").contains(String.valueOf(uri.getScheme()).toLowerCase(Locale.ROOT)) || uri.getHost() == null || uri.getFragment() != null || uri.getUserInfo() != null) throw new IllegalArgumentException("请填写完整的 HTTP/HTTPS 接口 URL（不包含片段或用户信息）");
        String method = config.method() == null ? "GET" : config.method().toUpperCase(Locale.ROOT);
        if (!Set.of("GET", "POST", "PUT", "PATCH", "DELETE").contains(method)) throw new IllegalArgumentException("不支持的 HTTP 方法");
        String location = config.parameterLocation() == null ? "QUERY" : config.parameterLocation().toUpperCase(Locale.ROOT);
        if (!Set.of("QUERY", "BODY").contains(location) || ("GET".equals(method) && "BODY".equals(location))) throw new IllegalArgumentException("参数位置仅支持 QUERY 或 BODY，GET 仅支持 QUERY");
        int timeout = config.timeoutSeconds() == null ? 15 : config.timeoutSeconds();
        if (timeout < 1 || timeout > 60) throw new IllegalArgumentException("超时必须介于 1～60 秒");
        var headers = config.headers() == null ? Map.<String, String>of() : config.headers();
        headers.forEach((key, value) -> {
            if (key == null || !key.matches("[!#$%&'*+.^_`|~0-9a-zA-Z-]+") || value == null || value.contains("\r") || value.contains("\n") || Set.of("host", "content-length", "connection", "expect", "upgrade").contains(key.toLowerCase(Locale.ROOT))) throw new IllegalArgumentException("请求头配置无效");
        });
        Map<String, Object> schema = normalizeSchema(config.parameters());
        return new HttpTool.SaveRequest(tenant, r.name(), r.description().trim(), new HttpTool.Config(uri.toASCIIString(), method, headers, schema, location, timeout), status(r.status()));
    }
    @SuppressWarnings("unchecked")
    private Map<String, Object> normalizeSchema(Map<String, Object> schema) {
        if (schema == null) schema = Map.of("type", "object", "properties", Map.of());
        if (!"object".equals(schema.get("type")) || !(schema.get("properties") instanceof Map<?, ?> props)) throw new IllegalArgumentException("参数定义需为 type=object 且包含 properties");
        var properties = new LinkedHashMap<String, Object>();
        for (var entry : props.entrySet()) {
            if (!(entry.getKey() instanceof String key) || !key.matches("[a-zA-Z_][a-zA-Z0-9_-]{0,63}") || sensitive(key)) throw new IllegalArgumentException("参数名称无效，密钥请保存在 URL 或请求头中");
            if (!(entry.getValue() instanceof Map<?, ?> spec) || !Set.of("string", "number", "integer", "boolean").contains(String.valueOf(spec.get("type")))) throw new IllegalArgumentException("参数类型仅支持 string、number、integer、boolean");
            var item = new LinkedHashMap<String, Object>(); item.put("type", spec.get("type"));
            if (spec.get("description") instanceof String description) item.put("description", description);
            if (spec.containsKey("default")) { validateValue(key, item, spec.get("default")); item.put("default", spec.get("default")); }
            properties.put(key, item);
        }
        Object required = schema.getOrDefault("required", List.of());
        if (!(required instanceof List<?> list) || list.stream().anyMatch(k -> !properties.containsKey(k))) throw new IllegalArgumentException("required 必须为参数名称数组");
        return Map.of("type", "object", "properties", properties, "required", required, "additionalProperties", false);
    }
    private void validateValue(String key, Map<?, ?> spec, Object value) {
        boolean valid = switch (String.valueOf(spec.get("type"))) {
            case "string" -> value instanceof String;
            case "boolean" -> value instanceof Boolean;
            case "number" -> value instanceof Number;
            case "integer" -> value instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue());
            default -> false;
        };
        if (!valid) throw new IllegalArgumentException("参数 " + key + " 类型不正确");
    }
    @SuppressWarnings("unchecked")
    private Map<String, Object> arguments(HttpTool.Config config, Map<String, Object> input) {
        var props = (Map<String, Map<String, Object>>) config.parameters().get("properties");
        var result = new LinkedHashMap<String, Object>();
        props.forEach((k, v) -> { if (v.containsKey("default")) result.put(k, v.get("default")); });
        if (input != null) input.forEach((key, value) -> {
            if (!props.containsKey(key)) throw new IllegalArgumentException("包含未声明的工具参数");
            validateValue(key, props.get(key), value); result.put(key, value);
        });
        if (((List<String>) config.parameters().get("required")).stream().anyMatch(key -> !result.containsKey(key))) throw new IllegalArgumentException("缺少工具必填参数");
        return result;
    }
    public String execute(HttpTool tool, Map<String, Object> input) {
        var config = tool.config();
        try {
            var args = arguments(config, input);
            URI base = URI.create(config.url());
            var query = new LinkedHashMap<String, String>();
            if (base.getRawQuery() != null) for (String pair : base.getRawQuery().split("&")) {
                var kv = pair.split("=", 2); query.put(decode(kv[0]), kv.length == 2 ? decode(kv[1]) : "");
            }
            if ("QUERY".equals(config.parameterLocation())) args.forEach((k, v) -> query.put(k, String.valueOf(v)));
            String address = base.toASCIIString().split("\\?", 2)[0];
            if (!query.isEmpty()) address += "?" + query.entrySet().stream().map(e -> encode(e.getKey()) + "=" + encode(e.getValue())).collect(java.util.stream.Collectors.joining("&"));
            var request = HttpRequest.newBuilder(URI.create(address)).timeout(Duration.ofSeconds(config.timeoutSeconds()));
            config.headers().forEach(request::header);
            var body = "BODY".equals(config.parameterLocation()) ? HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(args)) : HttpRequest.BodyPublishers.noBody();
            if ("BODY".equals(config.parameterLocation()) && config.headers().keySet().stream().noneMatch(k -> k.equalsIgnoreCase("Content-Type"))) request.header("Content-Type", "application/json");
            var response = http.send(request.method(config.method(), body).build(), info -> new LimitedBodySubscriber());
            byte[] bytes = response.body();
            String content = scrub(new String(bytes, StandardCharsets.UTF_8), config);
            Object data;
            try { data = mapper.readTree(content); } catch (Exception e) { data = content; }
            return mapper.writeValueAsString(Map.of("success", response.statusCode() >= 200 && response.statusCode() < 300, "statusCode", response.statusCode(), "data", data));
        } catch (IllegalArgumentException e) { return error(e.getMessage()); }
        catch (HttpTimeoutException e) { return error("HTTP 工具请求超时"); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); return error("HTTP 工具请求已中断"); }
        catch (Exception e) {
            for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                if (cause instanceof ResponseTooLargeException) return error("HTTP 工具返回内容超过 128 KB，请调整接口响应");
            }
            return error("HTTP 工具调用失败，请检查地址、网络与认证配置");
        }
    }
    private static class ResponseTooLargeException extends java.io.IOException {}
    private static class LimitedBodySubscriber implements HttpResponse.BodySubscriber<byte[]> {
        private final java.util.concurrent.CompletableFuture<byte[]> body = new java.util.concurrent.CompletableFuture<>();
        private final java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        private java.util.concurrent.Flow.Subscription subscription;
        @Override public java.util.concurrent.CompletionStage<byte[]> getBody() { return body; }
        @Override public void onSubscribe(java.util.concurrent.Flow.Subscription s) { subscription = s; s.request(Long.MAX_VALUE); }
        @Override public void onNext(List<java.nio.ByteBuffer> items) {
            if (body.isDone()) return;
            for (var item : items) {
                if (bytes.size() + item.remaining() > 131072) {
                    subscription.cancel(); body.completeExceptionally(new ResponseTooLargeException()); return;
                }
                byte[] chunk = new byte[item.remaining()]; item.get(chunk); bytes.writeBytes(chunk);
            }
        }
        @Override public void onError(Throwable error) { body.completeExceptionally(error); }
        @Override public void onComplete() { body.complete(bytes.toByteArray()); }
    }

    private String scrub(String text, HttpTool.Config config) {
        var secrets = new ArrayList<String>();
        config.headers().forEach((k,v) -> { if (sensitive(k)) { secrets.add(v); if (v.startsWith("Bearer ")) secrets.add(v.substring(7)); } });
        String query = URI.create(config.url()).getRawQuery();
        if (query != null) for (String pair : query.split("&")) { String[] kv = pair.split("=", 2); if (kv.length == 2 && sensitive(decode(kv[0]))) secrets.add(decode(kv[1])); }
        for (String secret : secrets) if (!secret.isEmpty()) text = text.replace(secret, "[已隐藏]").replace(encode(secret), "[已隐藏]");
        return text;
    }
    private boolean sensitive(String key) { return key.toLowerCase(Locale.ROOT).matches(".*(key|token|authorization|secret|password|cookie).*"); }
    private String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private String decode(String value) { return URLDecoder.decode(value, StandardCharsets.UTF_8); }
    private String error(String error) { return mapper.writeValueAsString(Map.of("success", false, "error", error)); }
    private String tenant(String tenant) { if (tenant == null || tenant.isBlank()) throw new IllegalArgumentException("tenantId 不能为空"); return tenant.trim(); }
    private String status(String s) { String status = s == null ? "DRAFT" : s.toUpperCase(Locale.ROOT); if (!Set.of("DRAFT", "ACTIVE", "DISABLED", "ARCHIVED").contains(status)) throw new IllegalArgumentException("工具状态无效"); return status; }
}
