package com.gp.harness.model;

public record SavePromptRequest(
		String tenantId,
		String name,
		Integer version,
		String content,
		String status
) {}
