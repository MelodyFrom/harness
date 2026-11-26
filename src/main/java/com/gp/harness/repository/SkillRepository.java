package com.gp.harness.repository;

import com.gp.harness.model.CreateSkillRequest;
import com.gp.harness.model.Skill;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

@Repository
public class SkillRepository {
	private final JdbcTemplate jdbc;
	public SkillRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

	public Skill create(CreateSkillRequest request, String definition) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			PreparedStatement ps = connection.prepareStatement("""
				INSERT INTO skill (tenant_id, name, description, definition, status)
				VALUES (?, ?, ?, ?, ?)
				""", Statement.RETURN_GENERATED_KEYS);
			ps.setString(1, request.tenantId()); ps.setString(2, request.name());
			ps.setString(3, request.description()); ps.setString(4, definition);
			ps.setString(5, request.status() == null ? "DRAFT" : request.status());
			return ps;
		}, keys);
		return findById(request.tenantId(), keys.getKey().longValue()).orElseThrow();
	}

	public List<Skill> findAll(String tenantId) {
		return jdbc.query("SELECT * FROM skill WHERE tenant_id = ? ORDER BY updated_at DESC", mapper(), tenantId);
	}

	public Optional<Skill> findById(String tenantId, long id) {
		return jdbc.query("SELECT * FROM skill WHERE tenant_id = ? AND id = ?", mapper(), tenantId, id).stream().findFirst();
	}

	public Optional<Skill> update(String tenantId, long id, CreateSkillRequest request, String definition) {
		int count = jdbc.update("""
			UPDATE skill SET name = ?, description = ?, definition = ?, status = ?
			WHERE tenant_id = ? AND id = ?
			""", request.name(), request.description(), definition, request.status() == null ? "DRAFT" : request.status(), tenantId, id);
		return count == 0 ? Optional.empty() : findById(tenantId, id);
	}

	public int delete(String tenantId, long id) {
		return jdbc.update("DELETE FROM skill WHERE tenant_id = ? AND id = ?", tenantId, id);
	}

	private org.springframework.jdbc.core.RowMapper<Skill> mapper() {
		return (rs, rowNum) -> new Skill(rs.getLong("id"), rs.getString("tenant_id"), rs.getString("name"),
				rs.getString("description"), rs.getString("definition"), rs.getString("status"),
			rs.getString("created_at"), rs.getString("updated_at"));
	}
}
