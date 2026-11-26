package com.gp.harness.model;

import java.util.Map;

public record HttpTool(Long id, String tenantId, String name, String description, String type,
                       Config config, String status, String createdAt, String updatedAt) {
    public record Config(String url, String method, Map<String, String> headers,
                         Map<String, Object> parameters, String parameterLocation, Integer timeoutSeconds) {}
    public record SaveRequest(String tenantId, String name, String description, Config config, String status) {}
}
