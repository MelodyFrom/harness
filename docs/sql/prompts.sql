CREATE TABLE IF NOT EXISTS prompt (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  tenant_id CHAR(36) NOT NULL COMMENT '租户 ID',
  name VARCHAR(100) NOT NULL COMMENT '主提示词名称',
  version INT NOT NULL DEFAULT 1 COMMENT '版本号',
  content MEDIUMTEXT NOT NULL COMMENT '提示词内容',
  status VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/DISABLED/ARCHIVED',
  active_tenant_id CHAR(36) GENERATED ALWAYS AS (
    CASE WHEN status = 'ACTIVE' THEN tenant_id ELSE NULL END
  ) STORED,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY idx_prompt_tenant (tenant_id),
  UNIQUE KEY uk_prompt_tenant_name_version (tenant_id, name, version),
  UNIQUE KEY uk_prompt_active_tenant (active_tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='租户主提示词';
