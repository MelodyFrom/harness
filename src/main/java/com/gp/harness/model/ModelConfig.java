package com.gp.harness.model;

public record ModelConfig(
		Long id,
		String tenantId,
		String name,
		String provider,
		String modelName,
		String endpoint,
		String apiKey,
		String parameters,
		String status,
		String createdAt,
		String updatedAt
) {}
