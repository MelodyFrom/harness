package com.gp.harness.model;

import java.util.List;

public record Agent(
		Long id,
		String tenantId,
		String name,
		String description,
		Long activePromptId,
		Long activeModelConfigId,
		String status,
		String createdAt,
		String updatedAt,
		List<Long> skillIds,
		List<Long> toolIds
) {}
