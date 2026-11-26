package com.gp.harness.model;

public record Prompt(
		Long id,
		String tenantId,
		String name,
		Integer version,
		String content,
		String status,
		String createdAt,
		String updatedAt
) {}
