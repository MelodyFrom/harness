package com.gp.harness.repository;

import com.gp.harness.model.Agent;
import com.gp.harness.model.ChatSession;
import com.gp.harness.model.ChatSession.ChatMessage;
import com.gp.harness.model.ModelConfig;
import com.gp.harness.service.ChatCompletionsClient.Completion;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;

@Repository
public class ChatSessionRepository {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public ChatSessionRepository(JdbcTemplate jdbc, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    public record StartedTurn(Long agentId, Long modelConfigId, int turnNo, int assistantSequence,
                              List<ChatMessage> messages) {}

    public void create(String id, Agent agent, ModelConfig model, String requestJson, List<ChatMessage> messages) {
        transactions.executeWithoutResult(tx -> {
            jdbc.update("""
                    INSERT INTO conversation_session
                    (id,tenant_id,agent_id,agent_name,prompt_id,model_config_id,model_name,status,request_json)
                    VALUES (?,?,?,?,?,?,?,'RUNNING',?)
                    """, id, agent.tenantId(), agent.id(), agent.name(), agent.activePromptId(), model.id(), model.modelName(), requestJson);
            for (int i = 0; i < messages.size(); i++) {
                ChatMessage message = messages.get(i);
                jdbc.update("INSERT INTO conversation_message(session_id,sequence_no,role,content) VALUES (?,?,?,?)",
                        id, i, message.role(), message.content());
            }
            jdbc.update("""
                    INSERT INTO conversation_model_call(session_id,turn_no,status,request_json)
                    VALUES (?,1,'RUNNING',?)
                    """, id, requestJson);
        });
    }

    public void recordRequest(String tenantId, String id, int turnNo, String requestJson) {
        transactions.executeWithoutResult(tx -> {
            int updated = jdbc.update("UPDATE conversation_model_call SET request_json=? WHERE session_id=? AND turn_no=? AND status='RUNNING'",
                    requestJson, id, turnNo);
            if (updated != 1) throw new IllegalStateException("模型调用状态已变更");
            jdbc.update("UPDATE conversation_session SET request_json=? WHERE tenant_id=? AND id=? AND status='RUNNING'",
                    requestJson, tenantId, id);
        });
    }

    public Optional<StartedTurn> beginTurn(String tenantId, String id, String userMessage) {
        return transactions.execute(tx -> {
            var session = jdbc.query("SELECT status,agent_id,model_config_id FROM conversation_session WHERE tenant_id=? AND id=? FOR UPDATE",
                    (rs, row) -> new Object[]{rs.getString("status"), rs.getLong("agent_id"), rs.getLong("model_config_id")}, tenantId, id)
                    .stream().findFirst();
            if (session.isEmpty()) return Optional.empty();
            Object[] row = session.get();
            if (!"COMPLETED".equals(row[0]) && !"FAILED".equals(row[0])) {
                throw new IllegalArgumentException("只有已完成的会话可以继续发送消息");
            }
            int turnNo = jdbc.queryForObject("SELECT COALESCE(MAX(turn_no),0)+1 FROM conversation_model_call WHERE session_id=?", Integer.class, id);
            int sequence = jdbc.queryForObject("SELECT COALESCE(MAX(sequence_no),-1)+1 FROM conversation_message WHERE session_id=?", Integer.class, id);
            List<ChatMessage> history = loadMessages(id, true);
            if (history.stream().noneMatch(message -> "system".equals(message.role()))) {
                throw new IllegalStateException("会话缺少 system 提示词上下文");
            }
            int updated = jdbc.update("UPDATE conversation_session SET status='RUNNING',error=NULL WHERE tenant_id=? AND id=? AND status IN ('COMPLETED','FAILED')", tenantId, id);
            if (updated != 1) throw new IllegalArgumentException("会话状态已变更，请刷新后重试");
            jdbc.update("INSERT INTO conversation_message(session_id,sequence_no,role,content) VALUES (?,?,'user',?)", id, sequence, userMessage);
            jdbc.update("INSERT INTO conversation_model_call(session_id,turn_no,status) VALUES (?,?,'RUNNING')", id, turnNo);
            var messages = new java.util.ArrayList<>(withTurnNumbers(history));
            messages.add(new ChatMessage("user", userMessage, turnNo));
            return Optional.of(new StartedTurn((Long) row[1], (Long) row[2], turnNo, sequence + 1, List.copyOf(messages)));
        });
    }

    public void complete(String tenantId, String id, int turnNo, int sequence, Completion result, long latencyMs) {
        completeWithTools(tenantId, id, turnNo, sequence, result, latencyMs, List.of());
    }

    public void completeWithTools(String tenantId, String id, int turnNo, int sequence, Completion result,
                                  long latencyMs, List<ChatMessage> intermediate) {
        transactions.executeWithoutResult(tx -> {
            int callUpdated = jdbc.update("""
                    UPDATE conversation_model_call SET status='COMPLETED',response_id=?,finish_reason=?,usage_json=?,latency_ms=?
                    WHERE session_id=? AND turn_no=? AND status='RUNNING'
                    """, result.responseId(), result.finishReason(), result.usageJson(), latencyMs, id, turnNo);
            if (callUpdated != 1) throw new IllegalStateException("模型调用状态已变更");
            int updated = jdbc.update("""
                    UPDATE conversation_session SET status='COMPLETED',response_id=?,finish_reason=?,usage_json=?,latency_ms=?
                    WHERE tenant_id=? AND id=? AND status='RUNNING'
                    """, result.responseId(), result.finishReason(), result.usageJson(), latencyMs, tenantId, id);
            if (updated != 1) throw new IllegalStateException("会话状态已变更");
            int nextSequence = sequence;
            for (ChatMessage message : intermediate) {
                jdbc.update("INSERT INTO conversation_message(session_id,sequence_no,role,content,tool_call_id,name,tool_calls_json) VALUES (?,?,?,?,?,?,?)",
                        id, nextSequence++, message.role(), message.content() == null ? "" : message.content(), message.toolCallId(), message.name(), message.toolCallsJson());
            }
            jdbc.update("INSERT INTO conversation_message(session_id,sequence_no,role,content) VALUES (?,?,'assistant',?)", id, nextSequence, result.content());
        });
    }

    public void fail(String tenantId, String id, int turnNo, String error, long latencyMs) {
        transactions.executeWithoutResult(tx -> {
            jdbc.update("UPDATE conversation_model_call SET status='FAILED',error=?,latency_ms=? WHERE session_id=? AND turn_no=? AND status='RUNNING'",
                    error, latencyMs, id, turnNo);
            jdbc.update("UPDATE conversation_session SET status='FAILED',error=?,latency_ms=? WHERE tenant_id=? AND id=? AND status='RUNNING'",
                    error, latencyMs, tenantId, id);
        });
    }

    public List<ChatSession> list(String tenantId) {
        return jdbc.query("SELECT * FROM conversation_session WHERE tenant_id=? ORDER BY created_at DESC LIMIT 100",
                (rs, row) -> mapSession(rs, null), tenantId);
    }

    public Optional<ChatSession> findById(String tenantId, String id) {
        return jdbc.query("SELECT * FROM conversation_session WHERE tenant_id=? AND id=?", (rs, row) -> mapSession(rs, null), tenantId, id)
                .stream().findFirst().map(session -> withMessages(session, loadMessages(id, false), null));
    }

    public Optional<ChatSession> findModelCall(String tenantId, String id, Integer requestedTurn) {
        return jdbc.query("SELECT * FROM conversation_session WHERE tenant_id=? AND id=?", mapper(), tenantId, id).stream().findFirst()
                .flatMap(session -> {
                    Integer turn = requestedTurn == null ? jdbc.queryForObject("SELECT MAX(turn_no) FROM conversation_model_call WHERE session_id=?", Integer.class, id) : requestedTurn;
                    if (turn == null) return Optional.empty();
                    return jdbc.query("SELECT * FROM conversation_model_call WHERE session_id=? AND turn_no=?", (rs, row) ->
                            new ChatSession(session.id(), session.tenantId(), session.agentId(), session.agentName(), session.promptId(),
                                    session.modelConfigId(), session.modelName(), rs.getString("status"), rs.getString("error"),
                                    rs.getString("response_id"), rs.getString("finish_reason"), rs.getString("usage_json"),
                                    rs.getObject("latency_ms", Long.class), rs.getString("request_json"), rs.getString("created_at"),
                                    rs.getString("created_at"), loadMessages(id, true).stream().filter(message -> "system".equals(message.role()) ||
                                            (message.turnNo() != null && message.turnNo() < turn) ||
                                            ("user".equals(message.role()) && message.turnNo() != null && message.turnNo() == turn)).toList()), id, turn).stream().findFirst();
                });
    }

    private ChatSession withMessages(ChatSession session, List<ChatMessage> messages, String requestJson) {
        return new ChatSession(session.id(), session.tenantId(), session.agentId(), session.agentName(), session.promptId(),
                session.modelConfigId(), session.modelName(), session.status(), session.error(), session.responseId(),
                session.finishReason(), session.usageJson(), session.latencyMs(), requestJson, session.createdAt(), session.updatedAt(), messages);
    }

    private List<ChatMessage> loadMessages(String id, boolean includeSystem) {
        var stored = jdbc.query("SELECT role,content,tool_call_id,name,tool_calls_json FROM conversation_message WHERE session_id=? ORDER BY sequence_no",
                (rs, row) -> new ChatMessage(rs.getString("role"), rs.getString("tool_calls_json") == null ? rs.getString("content") : null, null, rs.getString("tool_call_id"), rs.getString("name"), rs.getString("tool_calls_json")), id);
        var numbered = withTurnNumbers(stored);
        return includeSystem ? numbered : numbered.stream().filter(message -> "user".equals(message.role()) || ("assistant".equals(message.role()) && message.toolCallsJson() == null)).toList();
    }

    private List<ChatMessage> withTurnNumbers(List<ChatMessage> stored) {
        int turn = 0;
        var numbered = new java.util.ArrayList<ChatMessage>();
        for (ChatMessage message : stored) {
            if ("user".equals(message.role())) turn++;
            numbered.add(new ChatMessage(message.role(), message.content(), "system".equals(message.role()) ? null : turn, message.toolCallId(), message.name(), message.toolCallsJson()));
        }
        return numbered;
    }

    private RowMapper<ChatSession> mapper() {
        return (rs, row) -> mapSession(rs, rs.getString("request_json"));
    }

    private ChatSession mapSession(java.sql.ResultSet rs, String requestJson) throws java.sql.SQLException {
        return new ChatSession(rs.getString("id"), rs.getString("tenant_id"), rs.getLong("agent_id"),
                rs.getString("agent_name"), rs.getLong("prompt_id"), rs.getLong("model_config_id"),
                rs.getString("model_name"), rs.getString("status"), rs.getString("error"), rs.getString("response_id"),
                rs.getString("finish_reason"), rs.getString("usage_json"), rs.getObject("latency_ms", Long.class), requestJson,
                rs.getString("created_at"), rs.getString("updated_at"), List.of());
    }
}
