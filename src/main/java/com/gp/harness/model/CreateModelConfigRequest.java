package com.gp.harness.model;

import java.util.Map;

public record CreateModelConfigRequest(
		String tenantId,
		String name,
		String provider,
		String modelName,
		String endpoint,
		String apiKey,
		Map<String, Object> parameters,
		String status
) {}
