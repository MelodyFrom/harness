package com.gp.harness.service;

import com.gp.harness.model.Prompt;
import com.gp.harness.model.SavePromptRequest;
import com.gp.harness.repository.PromptRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class PromptService {
	private static final Set<String> STATUSES = Set.of("DRAFT", "ACTIVE", "DISABLED", "ARCHIVED");
	private final PromptRepository repository;
	public PromptService(PromptRepository repository) { this.repository = repository; }

	@Transactional
	public Prompt create(SavePromptRequest request) {
		validate(request);
		String tenantId = request.tenantId().trim();
		String status = normalizeStatus(request.status());
		if ("ACTIVE".equals(status)) repository.deactivateActivePrompts(tenantId, null);
		return repository.create(normalize(request, status), tenantId);
	}

	public List<Prompt> list(String tenantId) { requireTenant(tenantId); return repository.findAll(tenantId.trim()); }
	public Prompt get(String tenantId, long id) { requireTenant(tenantId); return repository.findById(tenantId.trim(), id).orElseThrow(() -> new IllegalArgumentException("主提示词不存在")); }

	@Transactional
	public Prompt update(String tenantId, long id, SavePromptRequest request) {
		requireTenant(tenantId); validate(request);
		String normalizedTenant = tenantId.trim();
		repository.findById(normalizedTenant, id).orElseThrow(() -> new IllegalArgumentException("主提示词不存在"));
		String status = normalizeStatus(request.status());
		if ("ACTIVE".equals(status)) repository.deactivateActivePrompts(normalizedTenant, id);
		return repository.update(normalizedTenant, id, normalize(request, status)).orElseThrow(() -> new IllegalArgumentException("主提示词不存在"));
	}

	public void delete(String tenantId, long id) { requireTenant(tenantId); if (repository.delete(tenantId.trim(), id) == 0) throw new IllegalArgumentException("主提示词不存在"); }

	private SavePromptRequest normalize(SavePromptRequest request, String status) {
		return new SavePromptRequest(request.tenantId(), request.name().trim(), request.version() == null ? 1 : request.version(), request.content(), status);
	}
	private void validate(SavePromptRequest request) {
		if (request == null || blank(request.tenantId()) || blank(request.name()) || blank(request.content())) throw new IllegalArgumentException("tenantId、name、content 不能为空");
		if (request.version() != null && request.version() < 1) throw new IllegalArgumentException("version 必须大于 0");
	}
	private String normalizeStatus(String status) {
		String value = blank(status) ? "DRAFT" : status.trim().toUpperCase(Locale.ROOT);
		if (!STATUSES.contains(value)) throw new IllegalArgumentException("status 只允许 DRAFT、ACTIVE、DISABLED、ARCHIVED");
		return value;
	}
	private void requireTenant(String tenantId) { if (blank(tenantId)) throw new IllegalArgumentException("tenantId 不能为空"); }
	private boolean blank(String value) { return value == null || value.isBlank(); }
}
