package com.gp.harness.service;

import com.gp.harness.model.CreateSkillRequest;
import com.gp.harness.model.Skill;
import com.gp.harness.repository.SkillRepository;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class SkillService {
	private final SkillRepository repository;
	public SkillService(SkillRepository repository) { this.repository = repository; }

	public Skill create(CreateSkillRequest request) {
		validate(request);
		return repository.create(request, request.definition());
	}
	public List<Skill> list(String tenantId) { requireTenant(tenantId); return repository.findAll(tenantId); }
	public Skill get(String tenantId, long id) { requireTenant(tenantId); return repository.findById(tenantId, id).orElseThrow(() -> new IllegalArgumentException("Skill 不存在")); }
	public Skill update(String tenantId, long id, CreateSkillRequest request) {
		requireTenant(tenantId); validate(request);
		return repository.update(tenantId, id, request, request.definition()).orElseThrow(() -> new IllegalArgumentException("Skill 不存在"));
	}
	public void delete(String tenantId, long id) { requireTenant(tenantId); if (repository.delete(tenantId, id) == 0) throw new IllegalArgumentException("Skill 不存在"); }

	private void validate(CreateSkillRequest request) { if (request == null || blank(request.tenantId()) || blank(request.name())) throw new IllegalArgumentException("tenantId、name 不能为空"); }
	private void requireTenant(String tenantId) { if (blank(tenantId)) throw new IllegalArgumentException("tenantId 不能为空"); }
	private boolean blank(String value) { return value == null || value.isBlank(); }
}
