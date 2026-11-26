package com.gp.harness.service;

import com.gp.harness.model.Agent;
import com.gp.harness.model.AgentResourceOption;
import com.gp.harness.model.SaveAgentRequest;
import com.gp.harness.repository.AgentRepository;
import com.gp.harness.repository.AgentResourceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AgentService {
	private static final Set<String> STATUSES = Set.of("DRAFT", "ACTIVE", "DISABLED", "ARCHIVED");
	private final AgentRepository repository; private final AgentResourceRepository resources;
	public AgentService(AgentRepository repository, AgentResourceRepository resources) { this.repository=repository; this.resources=resources; }
	@Transactional public Agent create(SaveAgentRequest request) { validate(request); validateResources(request); return repository.create(normalize(request), request.tenantId().trim()); }
	public List<Agent> list(String tenantId) { requireTenant(tenantId); return repository.findAll(tenantId.trim()); }
	public Agent get(String tenantId,long id) { requireTenant(tenantId); return repository.findById(tenantId.trim(),id).orElseThrow(()->new IllegalArgumentException("Agent 不存在")); }
	@Transactional public Agent update(String tenantId,long id,SaveAgentRequest request) { requireTenant(tenantId); validate(request); if(!tenantId.trim().equals(request.tenantId().trim())) throw new IllegalArgumentException("租户信息不一致"); validateResources(request); return repository.update(tenantId.trim(),id,normalize(request)).orElseThrow(()->new IllegalArgumentException("Agent 不存在")); }
	public void delete(String tenantId,long id) { requireTenant(tenantId); if(repository.delete(tenantId.trim(),id)==0) throw new IllegalArgumentException("Agent 不存在"); }
	public List<AgentResourceOption> models(String tenantId){requireTenant(tenantId);return resources.activeModels(tenantId.trim());}
	public List<AgentResourceOption> prompts(String tenantId){requireTenant(tenantId);return resources.activePrompts(tenantId.trim());}
	public List<AgentResourceOption> skills(String tenantId){requireTenant(tenantId);return resources.activeSkills(tenantId.trim());}
	public List<AgentResourceOption> tools(String tenantId){requireTenant(tenantId);return resources.activeTools(tenantId.trim());}
	private SaveAgentRequest normalize(SaveAgentRequest r){return new SaveAgentRequest(r.tenantId(),r.name().trim(),r.description(),r.activePromptId(),r.activeModelConfigId(),normalizeStatus(r.status()),r.skillIds()==null?List.of():r.skillIds().stream().distinct().toList(),r.toolIds()==null?List.of():r.toolIds().stream().distinct().toList());}
	private void validate(SaveAgentRequest r){
		if(r==null||blank(r.tenantId())||blank(r.name()))throw new IllegalArgumentException("tenantId、name 不能为空");
		if(r.activePromptId()==null)throw new IllegalArgumentException("请选择一份已激活的主提示词");
		if(r.activeModelConfigId()==null)throw new IllegalArgumentException("请选择一个已激活的模型配置");
	}
	private void validateResources(SaveAgentRequest r){
		String tenantId=r.tenantId().trim();
		Set<Long> promptIds=resources.activePrompts(tenantId).stream().map(x->x.id()).collect(java.util.stream.Collectors.toSet());
		Set<Long> modelIds=resources.activeModels(tenantId).stream().map(x->x.id()).collect(java.util.stream.Collectors.toSet());
		Set<Long> skillIds=resources.activeSkills(tenantId).stream().map(x->x.id()).collect(java.util.stream.Collectors.toSet());
		Set<Long> toolIds=resources.activeTools(tenantId).stream().map(x->x.id()).collect(java.util.stream.Collectors.toSet());
		if(!promptIds.contains(r.activePromptId()))throw new IllegalArgumentException("只能选择当前租户已激活的主提示词");
		if(!modelIds.contains(r.activeModelConfigId()))throw new IllegalArgumentException("只能选择当前租户已激活的模型");
		if(r.skillIds()!=null&&r.skillIds().stream().anyMatch(id->!skillIds.contains(id)))throw new IllegalArgumentException("只能选择当前租户已激活的 Skill");
		if(r.toolIds()!=null&&r.toolIds().stream().anyMatch(id->!toolIds.contains(id)))throw new IllegalArgumentException("只能选择当前租户已激活的工具");
	}
	private String normalizeStatus(String s){String v=blank(s)?"DRAFT":s.trim().toUpperCase(Locale.ROOT);if(!STATUSES.contains(v))throw new IllegalArgumentException("status 只允许 DRAFT、ACTIVE、DISABLED、ARCHIVED");return v;}
	private void requireTenant(String t){if(blank(t))throw new IllegalArgumentException("tenantId 不能为空");} private boolean blank(String x){return x==null||x.isBlank();}
}
