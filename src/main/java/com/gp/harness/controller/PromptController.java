package com.gp.harness.controller;

import com.gp.harness.model.Prompt;
import com.gp.harness.model.SavePromptRequest;
import com.gp.harness.service.PromptService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/prompts")
public class PromptController {
	private final PromptService service;
	public PromptController(PromptService service) { this.service = service; }

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public Prompt create(@RequestBody SavePromptRequest request) { return service.create(request); }
	@GetMapping
	public List<Prompt> list(@RequestParam String tenantId) { return service.list(tenantId); }
	@GetMapping("/{id}")
	public Prompt get(@RequestParam String tenantId, @PathVariable long id) { return service.get(tenantId, id); }
	@PutMapping("/{id}")
	public Prompt update(@RequestParam String tenantId, @PathVariable long id, @RequestBody SavePromptRequest request) { return service.update(tenantId, id, request); }
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@RequestParam String tenantId, @PathVariable long id) { service.delete(tenantId, id); }
}
