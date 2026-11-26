package com.gp.harness;

import com.gp.harness.model.Skill;
import com.gp.harness.repository.AgentResourceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AgentResourceRepositoryTests {
    @Test
    void skillLoadBindsAgentTenantAndRequestedName() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        var skill = new Skill(2L, "1", "emotion-detection", "情绪评估", "# SKILL.md", "ACTIVE", null, null);
        when(jdbc.query(contains("AND s.name=?"), any(RowMapper.class), eq(2L), eq("1"), eq("emotion-detection")))
                .thenReturn(List.of(skill));
        var repository = new AgentResourceRepository(jdbc);
        assertEquals(skill, repository.findActiveAssignedSkill("1", 2L, "emotion-detection").orElseThrow());
        verify(jdbc).query(contains("AND s.name=?"), any(RowMapper.class), eq(2L), eq("1"), eq("emotion-detection"));
    }
}
