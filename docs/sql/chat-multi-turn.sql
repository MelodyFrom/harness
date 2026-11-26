CREATE TABLE IF NOT EXISTS conversation_model_call (
  session_id CHAR(36) NOT NULL,
  turn_no INT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'RUNNING',
  request_json LONGTEXT NULL,
  response_id VARCHAR(255) NULL,
  finish_reason VARCHAR(50) NULL,
  usage_json TEXT NULL,
  latency_ms BIGINT NULL,
  error TEXT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (session_id, turn_no),
  CONSTRAINT fk_conversation_model_call_session FOREIGN KEY (session_id)
    REFERENCES conversation_session(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO conversation_model_call
  (session_id, turn_no, status, request_json, response_id, finish_reason, usage_json, latency_ms, error, created_at)
SELECT id, 1, status, request_json, response_id, finish_reason, usage_json, latency_ms, error, created_at
FROM conversation_session;
