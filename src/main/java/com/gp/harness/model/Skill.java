package com.gp.harness.model;

public record Skill(
		Long id,
		String tenantId,
		String name,
		String description,
		String definition,
		String status,
		String createdAt,
		String updatedAt
) {}
