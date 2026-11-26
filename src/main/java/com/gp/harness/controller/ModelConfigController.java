package com.gp.harness.controller;

import com.gp.harness.model.CreateModelConfigRequest;
import com.gp.harness.model.ModelConfig;
import com.gp.harness.model.TestModelRequest;
import com.gp.harness.service.ModelConfigService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/model-configs")
public class ModelConfigController {
	private final ModelConfigService service;
	public ModelConfigController(ModelConfigService service) { this.service = service; }

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ModelConfig create(@RequestBody CreateModelConfigRequest request) { return service.create(request); }

	@GetMapping
	public List<ModelConfig> list(@RequestParam String tenantId) { return service.list(tenantId); }

	@GetMapping("/{id}")
	public ModelConfig get(@RequestParam String tenantId, @PathVariable long id) { return service.get(tenantId, id); }

	@PutMapping("/{id}")
	public ModelConfig update(@RequestParam String tenantId, @PathVariable long id, @RequestBody CreateModelConfigRequest request) {
		return service.update(tenantId, id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@RequestParam String tenantId, @PathVariable long id) { service.delete(tenantId, id); }

	@PostMapping("/{id}/test")
	public Map<String, Object> test(@RequestParam String tenantId, @PathVariable long id, @RequestBody TestModelRequest request) {
		return service.test(tenantId, id, request);
	}
}
