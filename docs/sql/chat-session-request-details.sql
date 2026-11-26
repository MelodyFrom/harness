-- Apply once to a database that already has conversation_session.
ALTER TABLE conversation_session ADD COLUMN request_json LONGTEXT NULL;
