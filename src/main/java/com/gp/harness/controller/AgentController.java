package com.gp.harness.controller;

import com.gp.harness.model.Agent;
import com.gp.harness.model.AgentResourceOption;
import com.gp.harness.model.SaveAgentRequest;
import com.gp.harness.service.AgentService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/agents")
public class AgentController {
	private final AgentService service;
	public AgentController(AgentService service){this.service=service;}
	@PostMapping @ResponseStatus(HttpStatus.CREATED) public Agent create(@RequestBody SaveAgentRequest r){return service.create(r);}
	@GetMapping public List<Agent> list(@RequestParam String tenantId){return service.list(tenantId);}
	@GetMapping("/{id}") public Agent get(@RequestParam String tenantId,@PathVariable long id){return service.get(tenantId,id);}
	@PutMapping("/{id}") public Agent update(@RequestParam String tenantId,@PathVariable long id,@RequestBody SaveAgentRequest r){return service.update(tenantId,id,r);}
	@DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@RequestParam String tenantId,@PathVariable long id){service.delete(tenantId,id);}
	@GetMapping("/resources/models") public List<AgentResourceOption> models(@RequestParam String tenantId){return service.models(tenantId);}
	@GetMapping("/resources/prompts") public List<AgentResourceOption> prompts(@RequestParam String tenantId){return service.prompts(tenantId);}
	@GetMapping("/resources/skills") public List<AgentResourceOption> skills(@RequestParam String tenantId){return service.skills(tenantId);}
	@GetMapping("/resources/tools") public List<AgentResourceOption> tools(@RequestParam String tenantId){return service.tools(tenantId);}
}
