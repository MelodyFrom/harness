-- MySQL 8.x; generated from live harness, 2026-11-26. Empty database only.
SET NAMES utf8mb4;

CREATE TABLE `model_config` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '租户 ID',
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '配置名称',
  `provider` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '模型提供商',
  `model_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '模型名称',
  `endpoint` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '模型服务地址',
  `api_key` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '模型 API Key 明文',
  `parameters` json DEFAULT NULL COMMENT '调用参数',
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/DISABLED/ARCHIVED',
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_model_config_tenant_name` (`tenant_id`,`name`),
  KEY `idx_model_config_tenant` (`tenant_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='租户模型配置';

CREATE TABLE `prompt` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '租户 ID',
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '主提示词名称',
  `version` int NOT NULL DEFAULT '1' COMMENT '版本号',
  `content` mediumtext COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '提示词内容',
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/DISABLED/ARCHIVED',
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  `active_tenant_id` char(36) COLLATE utf8mb4_unicode_ci GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'ACTIVE') then `tenant_id` else NULL end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_prompt_tenant_name_version` (`tenant_id`,`name`,`version`),
  UNIQUE KEY `uk_prompt_active_tenant` (`active_tenant_id`),
  KEY `idx_prompt_tenant` (`tenant_id`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='租户主提示词';

CREATE TABLE `skill` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '租户 ID',
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'Skill 名称',
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'Skill 描述',
  `definition` text COLLATE utf8mb4_unicode_ci COMMENT 'Skill 文本定义',
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/DISABLED/ARCHIVED',
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_skill_tenant_name` (`tenant_id`,`name`),
  KEY `idx_skill_tenant` (`tenant_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='租户 Skill 配置';

CREATE TABLE `tool` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '租户 ID',
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '工具名称',
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '工具描述',
  `type` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'CUSTOM' COMMENT '工具类型',
  `config` text COLLATE utf8mb4_unicode_ci COMMENT '工具配置',
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/DISABLED/ARCHIVED',
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tool_tenant_name` (`tenant_id`,`name`),
  KEY `idx_tool_tenant` (`tenant_id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='租户工具';

CREATE TABLE `agent` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '租户 ID',
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'Agent 名称',
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'Agent 描述',
  `active_prompt_id` bigint unsigned NOT NULL,
  `active_model_config_id` bigint unsigned NOT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ACTIVE/DISABLED/ARCHIVED',
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_agent_tenant_name` (`tenant_id`,`name`),
  KEY `idx_agent_tenant` (`tenant_id`),
  KEY `fk_agent_prompt` (`active_prompt_id`),
  KEY `fk_agent_model` (`active_model_config_id`),
  CONSTRAINT `fk_agent_model` FOREIGN KEY (`active_model_config_id`) REFERENCES `model_config` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_agent_prompt` FOREIGN KEY (`active_prompt_id`) REFERENCES `prompt` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='租户 Agent';

CREATE TABLE `agent_skill` (
  `agent_id` bigint unsigned NOT NULL,
  `skill_id` bigint unsigned NOT NULL,
  `sort_order` int NOT NULL DEFAULT '0',
  `enabled` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`agent_id`,`skill_id`),
  KEY `idx_agent_skill_skill` (`skill_id`),
  CONSTRAINT `fk_agent_skill_agent` FOREIGN KEY (`agent_id`) REFERENCES `agent` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_agent_skill_skill` FOREIGN KEY (`skill_id`) REFERENCES `skill` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Agent Skill 关联';

CREATE TABLE `agent_tool` (
  `agent_id` bigint unsigned NOT NULL,
  `tool_id` bigint unsigned NOT NULL,
  `enabled` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`agent_id`,`tool_id`),
  KEY `idx_agent_tool_tool` (`tool_id`),
  CONSTRAINT `fk_agent_tool_agent` FOREIGN KEY (`agent_id`) REFERENCES `agent` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_agent_tool_tool` FOREIGN KEY (`tool_id`) REFERENCES `tool` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Agent 工具关联';

CREATE TABLE `conversation_session` (
  `id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `tenant_id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `agent_id` bigint unsigned NOT NULL,
  `agent_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `prompt_id` bigint unsigned NOT NULL,
  `model_config_id` bigint unsigned NOT NULL,
  `model_name` varchar(200) COLLATE utf8mb4_unicode_ci NOT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'RUNNING',
  `error` text COLLATE utf8mb4_unicode_ci,
  `response_id` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `finish_reason` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `usage_json` text COLLATE utf8mb4_unicode_ci,
  `latency_ms` bigint DEFAULT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  `request_json` longtext COLLATE utf8mb4_unicode_ci,
  PRIMARY KEY (`id`),
  KEY `idx_session_tenant_created` (`tenant_id`,`created_at`),
  KEY `idx_session_agent` (`tenant_id`,`agent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `conversation_message` (
  `session_id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `sequence_no` int NOT NULL,
  `role` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL,
  `content` longtext COLLATE utf8mb4_unicode_ci NOT NULL,
  `tool_call_id` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `name` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `tool_calls_json` longtext COLLATE utf8mb4_unicode_ci,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`session_id`,`sequence_no`),
  CONSTRAINT `fk_conversation_message_session` FOREIGN KEY (`session_id`) REFERENCES `conversation_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `conversation_model_call` (
  `session_id` char(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `turn_no` int NOT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'RUNNING',
  `request_json` longtext COLLATE utf8mb4_unicode_ci,
  `response_id` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `finish_reason` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `usage_json` text COLLATE utf8mb4_unicode_ci,
  `latency_ms` bigint DEFAULT NULL,
  `error` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`session_id`,`turn_no`),
  CONSTRAINT `fk_conversation_model_call_session` FOREIGN KEY (`session_id`) REFERENCES `conversation_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
