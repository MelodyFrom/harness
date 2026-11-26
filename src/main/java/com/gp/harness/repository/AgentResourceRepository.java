package com.gp.harness.repository;

import com.gp.harness.model.AgentResourceOption;
import com.gp.harness.model.Skill;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class AgentResourceRepository {
	private final JdbcTemplate jdbc;
	public AgentResourceRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
	public List<AgentResourceOption> activeModels(String tenantId) { return jdbc.query("SELECT id,name,model_name,provider FROM model_config WHERE tenant_id=? AND status='ACTIVE' ORDER BY name", (r,n)->new AgentResourceOption(r.getLong("id"),r.getString("name"),r.getString("model_name"),r.getString("provider"),null), tenantId); }
	public List<AgentResourceOption> activePrompts(String tenantId) { return jdbc.query("SELECT id,name,content,version,status FROM prompt WHERE tenant_id=? AND status='ACTIVE' ORDER BY name,version DESC", (r,n)->new AgentResourceOption(r.getLong("id"),r.getString("name"),r.getString("content"),String.valueOf(r.getInt("version")),r.getString("status")), tenantId); }
	public List<AgentResourceOption> activeSkills(String tenantId) { return jdbc.query("SELECT id,name,description,status FROM skill WHERE tenant_id=? AND status='ACTIVE' ORDER BY name", (r,n)->new AgentResourceOption(r.getLong("id"),r.getString("name"),r.getString("description"),null,r.getString("status")), tenantId); }
	public List<Skill> activeAssignedSkills(String tenantId, long agentId) { return jdbc.query("SELECT s.* FROM skill s JOIN agent_skill a ON a.skill_id=s.id WHERE a.agent_id=? AND a.enabled=1 AND s.tenant_id=? AND s.status='ACTIVE' ORDER BY a.sort_order,s.name", skillMapper(), agentId, tenantId); }
	public Optional<Skill> findActiveAssignedSkill(String tenantId, long agentId, String name) { return jdbc.query("SELECT s.* FROM skill s JOIN agent_skill a ON a.skill_id=s.id WHERE a.agent_id=? AND a.enabled=1 AND s.tenant_id=? AND s.status='ACTIVE' AND s.name=?", skillMapper(), agentId, tenantId, name).stream().findFirst(); }
	public List<AgentResourceOption> activeTools(String tenantId) { return jdbc.query("SELECT id,name,description,type,status FROM tool WHERE tenant_id=? AND status='ACTIVE' AND type='HTTP' ORDER BY name", (r,n)->new AgentResourceOption(r.getLong("id"),r.getString("name"),r.getString("description"),r.getString("type"),r.getString("status")), tenantId); }
	private org.springframework.jdbc.core.RowMapper<Skill> skillMapper() { return (r,n)->new Skill(r.getLong("id"),r.getString("tenant_id"),r.getString("name"),r.getString("description"),r.getString("definition"),r.getString("status"),r.getString("created_at"),r.getString("updated_at")); }
}
