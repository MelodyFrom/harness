package com.gp.harness.repository;

import com.gp.harness.model.Prompt;
import com.gp.harness.model.SavePromptRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

@Repository
public class PromptRepository {
	private final JdbcTemplate jdbc;
	public PromptRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

	public Prompt create(SavePromptRequest request, String tenantId) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			PreparedStatement ps = connection.prepareStatement("""
				INSERT INTO prompt (tenant_id, name, version, content, status)
				VALUES (?, ?, ?, ?, ?)
				""", Statement.RETURN_GENERATED_KEYS);
			ps.setString(1, tenantId); ps.setString(2, request.name()); ps.setInt(3, request.version());
			ps.setString(4, request.content()); ps.setString(5, request.status());
			return ps;
		}, keys);
		return findById(tenantId, keys.getKey().longValue()).orElseThrow();
	}

	public List<Prompt> findAll(String tenantId) {
		return jdbc.query("SELECT * FROM prompt WHERE tenant_id = ? ORDER BY updated_at DESC, name, version DESC", mapper(), tenantId);
	}

	public Optional<Prompt> findById(String tenantId, long id) {
		return jdbc.query("SELECT * FROM prompt WHERE tenant_id = ? AND id = ?", mapper(), tenantId, id).stream().findFirst();
	}

	public Optional<Prompt> update(String tenantId, long id, SavePromptRequest request) {
		int count = jdbc.update("""
			UPDATE prompt SET name = ?, version = ?, content = ?, status = ?
			WHERE tenant_id = ? AND id = ?
			""", request.name(), request.version(), request.content(), request.status(), tenantId, id);
		return count == 0 ? Optional.empty() : findById(tenantId, id);
	}

	public void deactivateActivePrompts(String tenantId, Long exceptId) {
		if (exceptId == null) jdbc.update("UPDATE prompt SET status = 'DISABLED' WHERE tenant_id = ? AND status = 'ACTIVE'", tenantId);
		else jdbc.update("UPDATE prompt SET status = 'DISABLED' WHERE tenant_id = ? AND status = 'ACTIVE' AND id <> ?", tenantId, exceptId);
	}

	public int delete(String tenantId, long id) {
		return jdbc.update("DELETE FROM prompt WHERE tenant_id = ? AND id = ?", tenantId, id);
	}

	private org.springframework.jdbc.core.RowMapper<Prompt> mapper() {
		return (rs, rowNum) -> new Prompt(rs.getLong("id"), rs.getString("tenant_id"), rs.getString("name"),
				rs.getInt("version"), rs.getString("content"), rs.getString("status"),
				rs.getString("created_at"), rs.getString("updated_at"));
	}
}
