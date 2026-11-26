package com.gp.harness.controller;

import com.gp.harness.model.CreateSkillRequest;
import com.gp.harness.model.Skill;
import com.gp.harness.service.SkillService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/skills")
public class SkillController {
	private final SkillService service;
	public SkillController(SkillService service) { this.service = service; }

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public Skill create(@RequestBody CreateSkillRequest request) { return service.create(request); }
	@GetMapping
	public List<Skill> list(@RequestParam String tenantId) { return service.list(tenantId); }
	@GetMapping("/{id}")
	public Skill get(@RequestParam String tenantId, @PathVariable long id) { return service.get(tenantId, id); }
	@PutMapping("/{id}")
	public Skill update(@RequestParam String tenantId, @PathVariable long id, @RequestBody CreateSkillRequest request) { return service.update(tenantId, id, request); }
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@RequestParam String tenantId, @PathVariable long id) { service.delete(tenantId, id); }
}
