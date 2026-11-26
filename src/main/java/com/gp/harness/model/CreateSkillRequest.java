package com.gp.harness.model;

public record CreateSkillRequest(
		String tenantId,
		String name,
		String description,
		String definition,
		String status
) {}
