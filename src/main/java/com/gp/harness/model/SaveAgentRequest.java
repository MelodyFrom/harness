package com.gp.harness.model;

import java.util.List;

public record SaveAgentRequest(
		String tenantId,
		String name,
		String description,
		Long activePromptId,
		Long activeModelConfigId,
		String status,
		List<Long> skillIds,
		List<Long> toolIds
) {}
