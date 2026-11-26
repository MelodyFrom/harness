CREATE TABLE IF NOT EXISTS conversation_session (
  id CHAR(36) NOT NULL PRIMARY KEY,
  tenant_id CHAR(36) NOT NULL,
  agent_id BIGINT UNSIGNED NOT NULL,
  agent_name VARCHAR(100) NOT NULL,
  prompt_id BIGINT UNSIGNED NOT NULL,
  model_config_id BIGINT UNSIGNED NOT NULL,
  model_name VARCHAR(200) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'RUNNING',
  error TEXT NULL,
  request_json LONGTEXT NULL,
  response_id VARCHAR(255) NULL,
  finish_reason VARCHAR(50) NULL,
  usage_json TEXT NULL,
  latency_ms BIGINT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  KEY idx_session_tenant_created (tenant_id, created_at),
  KEY idx_session_agent (tenant_id, agent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS conversation_message (
  session_id CHAR(36) NOT NULL,
  sequence_no INT NOT NULL,
  role VARCHAR(20) NOT NULL,
  content LONGTEXT NOT NULL,
  tool_call_id VARCHAR(255) NULL,
  name VARCHAR(100) NULL,
  tool_calls_json LONGTEXT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (session_id, sequence_no),
  CONSTRAINT fk_conversation_message_session FOREIGN KEY (session_id)
    REFERENCES conversation_session(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
