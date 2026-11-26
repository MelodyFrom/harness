ALTER TABLE conversation_message
  ADD COLUMN tool_call_id VARCHAR(255) NULL AFTER content,
  ADD COLUMN name VARCHAR(100) NULL AFTER tool_call_id,
  ADD COLUMN tool_calls_json LONGTEXT NULL AFTER name;
