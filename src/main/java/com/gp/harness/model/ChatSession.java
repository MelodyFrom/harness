package com.gp.harness.model;

import java.util.List;

public record ChatSession(String id, String tenantId, Long agentId, String agentName,
        Long promptId, Long modelConfigId, String modelName, String status,
        String error, String responseId, String finishReason, String usageJson,
        Long latencyMs, String requestJson, String createdAt, String updatedAt, List<ChatMessage> messages) {
    public record ChatMessage(String role, String content, Integer turnNo, String toolCallId, String name, String toolCallsJson) {
        public ChatMessage(String role, String content) { this(role, content, null, null, null, null); }
        public ChatMessage(String role, String content, Integer turnNo) { this(role, content, turnNo, null, null, null); }
    }
}
