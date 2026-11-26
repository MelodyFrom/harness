package com.gp.harness.service;

import com.gp.harness.model.CreateModelConfigRequest;
import com.gp.harness.model.ModelConfig;
import com.gp.harness.model.TestModelRequest;
import com.gp.harness.repository.ModelConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
public class ModelConfigService {
	private final ModelConfigRepository repository;
	private final tools.jackson.databind.ObjectMapper objectMapper;

	public ModelConfigService(ModelConfigRepository repository, tools.jackson.databind.ObjectMapper objectMapper) {
		this.repository = repository; this.objectMapper = objectMapper;
	}

	public ModelConfig create(CreateModelConfigRequest request) {
		if (blank(request.tenantId()) || blank(request.name()) || blank(request.provider()) || blank(request.modelName())) {
			throw new IllegalArgumentException("tenantId、name、provider、modelName 不能为空");
		}
		try { return repository.create(request, objectMapper.writeValueAsString(request.parameters() == null ? Map.of() : request.parameters())); }
		catch (Exception e) { throw new IllegalArgumentException("模型参数格式不正确", e); }
	}

	public ModelConfig update(String tenantId, long id, CreateModelConfigRequest request) {
		requireTenant(tenantId);
		if (blank(request.name()) || blank(request.provider()) || blank(request.modelName())) {
			throw new IllegalArgumentException("name、provider、modelName 不能为空");
		}
		try {
			String parameters = objectMapper.writeValueAsString(request.parameters() == null ? Map.of() : request.parameters());
			return repository.update(tenantId, id, request, parameters).orElseThrow(() -> new IllegalArgumentException("模型配置不存在"));
		} catch (IllegalArgumentException e) { throw e; }
		catch (Exception e) { throw new IllegalArgumentException("模型参数格式不正确", e); }
	}

	public List<ModelConfig> list(String tenantId) { requireTenant(tenantId); return repository.findAll(tenantId); }
	public ModelConfig get(String tenantId, long id) { requireTenant(tenantId); return repository.findById(tenantId, id).orElseThrow(() -> new IllegalArgumentException("模型配置不存在")); }
	public void delete(String tenantId, long id) { requireTenant(tenantId); if (repository.delete(tenantId, id) == 0) throw new IllegalArgumentException("模型配置不存在"); }

	@SuppressWarnings("unchecked")
	public Map<String, Object> test(String tenantId, long id, TestModelRequest request) {
		ModelConfig config = get(tenantId, id);
		if (blank(config.endpoint())) throw new IllegalArgumentException("模型服务地址不能为空");
		if (request == null || blank(request.prompt())) throw new IllegalArgumentException("prompt 不能为空");
		long start = System.currentTimeMillis();
		try {
			RestClient.RequestHeadersSpec<?> call = RestClient.builder().build().post().uri(config.endpoint())
				.header("Content-Type", "application/json")
				.header("Authorization", blank(request.apiKey()) ? (blank(config.apiKey()) ? "" : "Bearer " + config.apiKey()) : "Bearer " + request.apiKey())
				.body(Map.of("model", config.modelName(), "messages", List.of(Map.of("role", "user", "content", request.prompt()))));
			Map<String, Object> response = call.retrieve().body(Map.class);
			String content = extractContent(response);
			return Map.of("success", true, "content", content, "latencyMs", System.currentTimeMillis() - start);
		} catch (Exception e) {
			return Map.of("success", false, "error", e.getMessage() == null ? "模型调用失败" : e.getMessage(), "latencyMs", System.currentTimeMillis() - start);
		}
	}

	@SuppressWarnings("unchecked")
	private String extractContent(Map<String, Object> response) {
		if (response == null) return "";
		Object choices = response.get("choices");
		if (choices instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map<?, ?> choice) {
			Object message = choice.get("message");
			if (message instanceof Map<?, ?> map && map.get("content") != null) return String.valueOf(map.get("content"));
			if (choice.get("text") != null) return String.valueOf(choice.get("text"));
		}
		return String.valueOf(response.getOrDefault("content", response));
	}

	private void requireTenant(String tenantId) { if (blank(tenantId)) throw new IllegalArgumentException("tenantId 不能为空"); }
	private boolean blank(String value) { return value == null || value.isBlank(); }
}
