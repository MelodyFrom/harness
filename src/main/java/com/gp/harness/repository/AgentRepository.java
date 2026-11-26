package com.gp.harness.repository;

import com.gp.harness.model.Agent;
import com.gp.harness.model.SaveAgentRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class AgentRepository {
	private final JdbcTemplate jdbc;
	public AgentRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

	public Agent create(SaveAgentRequest request, String tenantId) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			PreparedStatement ps = connection.prepareStatement("INSERT INTO agent (tenant_id,name,description,active_prompt_id,active_model_config_id,status) VALUES (?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS);
			ps.setString(1, tenantId); ps.setString(2, request.name()); ps.setString(3, request.description());
			if (request.activePromptId() == null) ps.setNull(4, java.sql.Types.BIGINT); else ps.setLong(4, request.activePromptId());
			if (request.activeModelConfigId() == null) ps.setNull(5, java.sql.Types.BIGINT); else ps.setLong(5, request.activeModelConfigId());
			ps.setString(6, request.status()); return ps;
		}, keys);
		long id = keys.getKey().longValue(); replaceRelations(id, request.skillIds(), request.toolIds());
		return findById(tenantId, id).orElseThrow();
	}

	public List<Agent> findAll(String tenantId) { return jdbc.query("SELECT * FROM agent WHERE tenant_id=? ORDER BY updated_at DESC", mapper(tenantId), tenantId); }
	public Optional<Agent> findById(String tenantId, long id) { return jdbc.query("SELECT * FROM agent WHERE tenant_id=? AND id=?", mapper(tenantId), tenantId, id).stream().findFirst(); }

	public Optional<Agent> update(String tenantId, long id, SaveAgentRequest request) {
		int count = jdbc.update("UPDATE agent SET name=?,description=?,active_prompt_id=?,active_model_config_id=?,status=? WHERE tenant_id=? AND id=?", request.name(), request.description(), request.activePromptId(), request.activeModelConfigId(), request.status(), tenantId, id);
		if (count == 0) return Optional.empty(); replaceRelations(id, request.skillIds(), request.toolIds()); return findById(tenantId, id);
	}
	public int delete(String tenantId, long id) { return jdbc.update("DELETE FROM agent WHERE tenant_id=? AND id=?", tenantId, id); }

	private void replaceRelations(long agentId, List<Long> skillIds, List<Long> toolIds) {
		jdbc.update("DELETE FROM agent_skill WHERE agent_id=?", agentId); jdbc.update("DELETE FROM agent_tool WHERE agent_id=?", agentId);
		if (skillIds != null) for (int i=0;i<skillIds.size();i++) jdbc.update("INSERT INTO agent_skill(agent_id,skill_id,sort_order) VALUES(?,?,?)", agentId, skillIds.get(i), i);
		if (toolIds != null) for (Long toolId : toolIds) jdbc.update("INSERT INTO agent_tool(agent_id,tool_id) VALUES(?,?)", agentId, toolId);
	}

	private org.springframework.jdbc.core.RowMapper<Agent> mapper(String tenantId) {
		return (rs, rowNum) -> new Agent(rs.getLong("id"), rs.getString("tenant_id"), rs.getString("name"), rs.getString("description"),
				(rs.getObject("active_prompt_id") == null ? null : rs.getLong("active_prompt_id")), (rs.getObject("active_model_config_id") == null ? null : rs.getLong("active_model_config_id")),
				rs.getString("status"), rs.getString("created_at"), rs.getString("updated_at"),
				jdbc.queryForList("SELECT skill_id FROM agent_skill WHERE agent_id=? ORDER BY sort_order", Long.class, rs.getLong("id")),
				jdbc.queryForList("SELECT tool_id FROM agent_tool WHERE agent_id=?", Long.class, rs.getLong("id")));
	}
}
