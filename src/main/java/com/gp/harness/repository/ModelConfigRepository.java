package com.gp.harness.repository;

import com.gp.harness.model.CreateModelConfigRequest;
import com.gp.harness.model.ModelConfig;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

@Repository
public class ModelConfigRepository {
	private final JdbcTemplate jdbc;

	public ModelConfigRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

	public ModelConfig create(CreateModelConfigRequest request, String parameters) {
		KeyHolder keys = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			PreparedStatement ps = connection.prepareStatement("""
				INSERT INTO model_config (tenant_id, name, provider, model_name, endpoint, api_key, parameters, status)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				""", Statement.RETURN_GENERATED_KEYS);
			ps.setString(1, request.tenantId()); ps.setString(2, request.name());
			ps.setString(3, request.provider()); ps.setString(4, request.modelName());
			ps.setString(5, request.endpoint()); ps.setString(6, request.apiKey());
			ps.setString(7, parameters); ps.setString(8, request.status() == null ? "DRAFT" : request.status());
			return ps;
		}, keys);
		return findById(request.tenantId(), keys.getKey().longValue()).orElseThrow();
	}

	public List<ModelConfig> findAll(String tenantId) {
		return jdbc.query("SELECT * FROM model_config WHERE tenant_id = ? ORDER BY updated_at DESC", mapper(), tenantId);
	}

	public Optional<ModelConfig> findById(String tenantId, long id) {
		return jdbc.query("SELECT * FROM model_config WHERE tenant_id = ? AND id = ?", mapper(), tenantId, id).stream().findFirst();
	}

	public Optional<ModelConfig> update(String tenantId, long id, CreateModelConfigRequest request, String parameters) {
		int count = jdbc.update("""
			UPDATE model_config SET name = ?, provider = ?, model_name = ?, endpoint = ?,
			api_key = COALESCE(?, api_key), parameters = ?, status = ?
			WHERE tenant_id = ? AND id = ?
			""", request.name(), request.provider(), request.modelName(), request.endpoint(), request.apiKey(), parameters,
			request.status() == null ? "DRAFT" : request.status(), tenantId, id);
		return count == 0 ? Optional.empty() : findById(tenantId, id);
	}

	public int delete(String tenantId, long id) {
		return jdbc.update("DELETE FROM model_config WHERE tenant_id = ? AND id = ?", tenantId, id);
	}

	private org.springframework.jdbc.core.RowMapper<ModelConfig> mapper() {
		return (rs, rowNum) -> new ModelConfig(rs.getLong("id"), rs.getString("tenant_id"), rs.getString("name"),
				rs.getString("provider"), rs.getString("model_name"), rs.getString("endpoint"), rs.getString("api_key"),
				rs.getString("parameters"), rs.getString("status"), rs.getString("created_at"), rs.getString("updated_at"));
	}
}
