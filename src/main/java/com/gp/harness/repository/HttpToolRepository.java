package com.gp.harness.repository;

import com.gp.harness.model.HttpTool;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import java.sql.Statement;
import java.util.List;
import java.util.Optional;

@Repository
public class HttpToolRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    public HttpToolRepository(JdbcTemplate jdbc, ObjectMapper mapper) { this.jdbc = jdbc; this.mapper = mapper; }
    public List<HttpTool> list(String tenant) { return jdbc.query("SELECT * FROM tool WHERE tenant_id=? AND type='HTTP' ORDER BY updated_at DESC,id DESC", rowMapper(), tenant); }
    public Optional<HttpTool> get(String tenant, long id) { return jdbc.query("SELECT * FROM tool WHERE tenant_id=? AND id=? AND type='HTTP'", rowMapper(), tenant, id).stream().findFirst(); }
    public HttpTool create(HttpTool.SaveRequest r) {
        var keys = new GeneratedKeyHolder();
        String config = mapper.writeValueAsString(r.config());
        jdbc.update(c -> {
            var ps = c.prepareStatement("INSERT INTO tool(tenant_id,name,description,type,config,status) VALUES (?,?,?,'HTTP',?,?)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, r.tenantId()); ps.setString(2, r.name()); ps.setString(3, r.description()); ps.setString(4, config); ps.setString(5, r.status()); return ps;
        }, keys);
        return get(r.tenantId(), keys.getKey().longValue()).orElseThrow();
    }
    public HttpTool update(String tenant, long id, HttpTool.SaveRequest r) {
        if (jdbc.update("UPDATE tool SET name=?,description=?,config=?,status=? WHERE tenant_id=? AND id=? AND type='HTTP'", r.name(), r.description(), mapper.writeValueAsString(r.config()), r.status(), tenant, id) == 0)
            throw new IllegalArgumentException("工具不存在");
        return get(tenant, id).orElseThrow();
    }
    public int delete(String tenant, long id) { return jdbc.update("DELETE FROM tool WHERE tenant_id=? AND id=? AND type='HTTP'", tenant, id); }
    public List<HttpTool> assigned(String tenant, long agentId) {
        return jdbc.query("SELECT t.* FROM tool t JOIN agent_tool a ON a.tool_id=t.id JOIN agent g ON g.id=a.agent_id WHERE g.tenant_id=? AND t.tenant_id=? AND a.agent_id=? AND a.enabled=1 AND t.status='ACTIVE' AND t.type='HTTP' ORDER BY t.id", rowMapper(), tenant, tenant, agentId);
    }
    private RowMapper<HttpTool> rowMapper() { return (r, n) -> new HttpTool(r.getLong("id"), r.getString("tenant_id"), r.getString("name"), r.getString("description"), r.getString("type"), mapper.readValue(r.getString("config"), HttpTool.Config.class), r.getString("status"), r.getString("created_at"), r.getString("updated_at")); }
}
