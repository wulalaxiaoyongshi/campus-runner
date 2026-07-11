-- =========================================================
-- P12 AI 知识库、RAG 与向量索引模块
-- =========================================================
--
-- 本脚本创建：
-- 1. ai_knowledge_document   知识文档主表
-- 2. ai_knowledge_version    知识文档版本表
-- 3. ai_knowledge_chunk      知识切片表
-- 4. ai_index_job            向量索引任务表
-- 5. ai_retrieval_log        知识库召回测试日志表
--
-- 设计原则：
-- 1. 文档主表只保存当前状态和当前版本指针。
-- 2. 文档内容写入版本表，不直接覆盖旧版本。
-- 3. 检索真正使用的是 chunk，不是整篇 document。
-- 4. 向量数据写入 Qdrant，MySQL 只保存 vector_point_id 映射。
-- 5. 发布和重建索引通过 ai_index_job + outbox_event + MQ 异步执行。
-- =========================================================


-- =========================================================
-- 1. 知识文档主表
-- =========================================================

CREATE TABLE IF NOT EXISTS `ai_knowledge_document` (
                                                       `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                       `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                       `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                       `document_no` varchar(64) NOT NULL COMMENT '知识文档编号',
                                                       `title` varchar(200) NOT NULL COMMENT '知识文档标题',
                                                       `category` varchar(64) NOT NULL COMMENT '知识分类，如 CUSTOMER_SERVICE、REFUND_RULE、COMPLAINT_RULE',

                                                       `source_type` varchar(32) NOT NULL COMMENT '来源类型：MANUAL手动录入，FILE文件，OCR OCR结果',
                                                       `source_file_id` bigint unsigned DEFAULT NULL COMMENT '来源文件ID，对应 file_resource.id',
                                                       `source_ocr_job_id` bigint unsigned DEFAULT NULL COMMENT '来源OCR任务ID，对应 ocr_job.id',

                                                       `content_type` varchar(32) NOT NULL DEFAULT 'PLAIN_TEXT' COMMENT '内容类型：PLAIN_TEXT、MARKDOWN、TXT、PDF、WORD、OCR_TEXT',

                                                       `document_status` tinyint NOT NULL DEFAULT 0 COMMENT '文档状态：0草稿，1索引中，2已发布，3已下线，4索引失败',

                                                       `active_version_id` bigint unsigned DEFAULT NULL COMMENT '当前线上生效版本ID',
                                                       `latest_version_id` bigint unsigned DEFAULT NULL COMMENT '最新版本ID',

                                                       `published_time` datetime(3) DEFAULT NULL COMMENT '发布时间',
                                                       `offline_time` datetime(3) DEFAULT NULL COMMENT '下线时间',

                                                       `chunk_count` int NOT NULL DEFAULT 0 COMMENT '当前版本切片数量',
                                                       `token_count` int NOT NULL DEFAULT 0 COMMENT '当前版本token估算数量',

                                                       `last_index_job_id` bigint unsigned DEFAULT NULL COMMENT '最近一次索引任务ID',

                                                       `scope_json` json DEFAULT NULL COMMENT '适用范围JSON，如适用端、场景、校区等',
                                                       `tags_json` json DEFAULT NULL COMMENT '标签JSON数组',

                                                       `remark` varchar(512) DEFAULT NULL COMMENT '备注',
                                                       `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                                                       `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                       `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                       `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人ID',
                                                       `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人ID',
                                                       `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，删除后写时间戳或ID',

                                                       PRIMARY KEY (`id`),
                                                       UNIQUE KEY `uk_ai_knowledge_document_no_deleted` (`document_no`, `deleted`),
                                                       KEY `idx_ai_knowledge_document_status` (`document_status`),
                                                       KEY `idx_ai_knowledge_document_category` (`category`),
                                                       KEY `idx_ai_knowledge_document_source_file` (`source_file_id`),
                                                       KEY `idx_ai_knowledge_document_source_ocr` (`source_ocr_job_id`),
                                                       KEY `idx_ai_knowledge_document_active_version` (`active_version_id`),
                                                       KEY `idx_ai_knowledge_document_latest_version` (`latest_version_id`),
                                                       KEY `idx_ai_knowledge_document_school_campus` (`school_id`, `campus_id`),
                                                       KEY `idx_ai_knowledge_document_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI知识文档主表';


-- =========================================================
-- 2. 知识文档版本表
-- =========================================================

CREATE TABLE IF NOT EXISTS `ai_knowledge_version` (
                                                      `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                      `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                      `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                      `document_id` bigint unsigned NOT NULL COMMENT '知识文档ID',
                                                      `version_no` int NOT NULL COMMENT '版本号，从1开始递增',

                                                      `version_status` tinyint NOT NULL DEFAULT 0 COMMENT '版本状态：0草稿，1索引中，2已索引，3已发布，4索引失败',

                                                      `title_snapshot` varchar(200) NOT NULL COMMENT '标题快照',
                                                      `content_text` longtext NOT NULL COMMENT '文档正文内容',
                                                      `content_hash` char(64) NOT NULL COMMENT '正文内容SHA-256摘要',

                                                      `source_file_id` bigint unsigned DEFAULT NULL COMMENT '来源文件ID快照',
                                                      `source_ocr_job_id` bigint unsigned DEFAULT NULL COMMENT '来源OCR任务ID快照',

                                                      `chunk_count` int NOT NULL DEFAULT 0 COMMENT '该版本切片数量',
                                                      `token_count` int NOT NULL DEFAULT 0 COMMENT '该版本token估算数量',

                                                      `index_job_id` bigint unsigned DEFAULT NULL COMMENT '最近索引任务ID',
                                                      `indexed_time` datetime(3) DEFAULT NULL COMMENT '索引完成时间',
                                                      `published_time` datetime(3) DEFAULT NULL COMMENT '版本发布时间',

                                                      `fail_reason` varchar(1024) DEFAULT NULL COMMENT '索引失败原因',

                                                      `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                      `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                      `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人ID',
                                                      `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人ID',
                                                      `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                                                      PRIMARY KEY (`id`),
                                                      UNIQUE KEY `uk_ai_knowledge_version_document_no_deleted` (`document_id`, `version_no`, `deleted`),
                                                      KEY `idx_ai_knowledge_version_document` (`document_id`),
                                                      KEY `idx_ai_knowledge_version_status` (`version_status`),
                                                      KEY `idx_ai_knowledge_version_content_hash` (`content_hash`),
                                                      KEY `idx_ai_knowledge_version_index_job` (`index_job_id`),
                                                      KEY `idx_ai_knowledge_version_school_campus` (`school_id`, `campus_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI知识文档版本表';


-- =========================================================
-- 3. 知识切片表
-- =========================================================

CREATE TABLE IF NOT EXISTS `ai_knowledge_chunk` (
                                                    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                    `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                    `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                    `document_id` bigint unsigned NOT NULL COMMENT '知识文档ID',
                                                    `version_id` bigint unsigned NOT NULL COMMENT '知识版本ID',

                                                    `chunk_no` int NOT NULL COMMENT '切片序号，从1开始',
                                                    `chunk_hash` char(64) NOT NULL COMMENT '切片内容SHA-256摘要',
                                                    `chunk_content` text NOT NULL COMMENT '切片内容',

                                                    `token_count` int NOT NULL DEFAULT 0 COMMENT '切片token估算数量',
                                                    `metadata_json` json DEFAULT NULL COMMENT '切片元数据JSON，例如标题、段落号、标签',

                                                    `embedding_model` varchar(128) DEFAULT NULL COMMENT 'Embedding模型名称',
                                                    `vector_collection` varchar(128) DEFAULT NULL COMMENT '向量集合名称',
                                                    `vector_point_id` varchar(128) DEFAULT NULL COMMENT '向量数据库Point ID',

                                                    `vector_status` tinyint NOT NULL DEFAULT 0 COMMENT '向量状态：0待索引，1已索引，2索引失败',
                                                    `indexed_time` datetime(3) DEFAULT NULL COMMENT '向量索引完成时间',
                                                    `error_message` varchar(1024) DEFAULT NULL COMMENT '向量索引失败原因',

                                                    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                    `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人ID',
                                                    `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人ID',
                                                    `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                                                    PRIMARY KEY (`id`),
                                                    UNIQUE KEY `uk_ai_chunk_version_no_deleted` (`version_id`, `chunk_no`, `deleted`),
                                                    UNIQUE KEY `uk_ai_chunk_point_deleted` (`vector_point_id`, `deleted`),
                                                    KEY `idx_ai_chunk_document` (`document_id`),
                                                    KEY `idx_ai_chunk_version` (`version_id`),
                                                    KEY `idx_ai_chunk_vector_status` (`vector_status`),
                                                    KEY `idx_ai_chunk_hash` (`chunk_hash`),
                                                    KEY `idx_ai_chunk_school_campus` (`school_id`, `campus_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI知识切片表';


-- =========================================================
-- 4. 向量索引任务表
-- =========================================================

CREATE TABLE IF NOT EXISTS `ai_index_job` (
                                              `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                              `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '学校ID',
                                              `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '校区ID',

                                              `job_no` varchar(64) NOT NULL COMMENT '索引任务编号',
                                              `request_id` varchar(64) DEFAULT NULL COMMENT '前端幂等请求ID',

                                              `document_id` bigint unsigned NOT NULL COMMENT '知识文档ID',
                                              `version_id` bigint unsigned NOT NULL COMMENT '知识版本ID',

                                              `job_type` varchar(32) NOT NULL COMMENT '任务类型：PUBLISH发布索引，REINDEX重建索引',
                                              `job_status` tinyint NOT NULL DEFAULT 0 COMMENT '任务状态：0待处理，1处理中，2成功，3失败，4已取消',

                                              `embedding_model` varchar(128) DEFAULT NULL COMMENT 'Embedding模型名称',
                                              `vector_collection` varchar(128) DEFAULT NULL COMMENT '向量集合名称',
                                              `chunk_strategy_json` json DEFAULT NULL COMMENT '切片策略JSON',

                                              `total_chunks` int NOT NULL DEFAULT 0 COMMENT '总切片数',
                                              `success_chunks` int NOT NULL DEFAULT 0 COMMENT '成功切片数',
                                              `failed_chunks` int NOT NULL DEFAULT 0 COMMENT '失败切片数',

                                              `retry_count` int NOT NULL DEFAULT 0 COMMENT '重试次数',
                                              `max_retry_count` int NOT NULL DEFAULT 3 COMMENT '最大重试次数',
                                              `next_retry_time` datetime(3) DEFAULT NULL COMMENT '下次重试时间',

                                              `start_time` datetime(3) DEFAULT NULL COMMENT '任务开始时间',
                                              `finish_time` datetime(3) DEFAULT NULL COMMENT '任务完成时间',

                                              `error_code` varchar(64) DEFAULT NULL COMMENT '错误码',
                                              `error_message` varchar(1024) DEFAULT NULL COMMENT '错误信息',

                                              `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                                              `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                              `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                              `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人ID',
                                              `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人ID',
                                              `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                                              PRIMARY KEY (`id`),
                                              UNIQUE KEY `uk_ai_index_job_no_deleted` (`job_no`, `deleted`),
                                              UNIQUE KEY `uk_ai_index_job_request_deleted` (`document_id`, `version_id`, `job_type`, `request_id`, `deleted`),
                                              KEY `idx_ai_index_job_document` (`document_id`),
                                              KEY `idx_ai_index_job_version` (`version_id`),
                                              KEY `idx_ai_index_job_status` (`job_status`),
                                              KEY `idx_ai_index_job_type_status` (`job_type`, `job_status`),
                                              KEY `idx_ai_index_job_school_campus` (`school_id`, `campus_id`),
                                              KEY `idx_ai_index_job_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI知识库索引任务表';


-- =========================================================
-- 5. 知识库召回测试日志表
-- =========================================================

CREATE TABLE IF NOT EXISTS `ai_retrieval_log` (
                                                  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                  `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                  `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                  `retrieval_no` varchar(64) NOT NULL COMMENT '召回日志编号',
                                                  `request_id` varchar(64) DEFAULT NULL COMMENT '前端请求ID',

                                                  `admin_id` bigint unsigned DEFAULT NULL COMMENT '后台管理员ID',
                                                  `scene` varchar(64) DEFAULT NULL COMMENT '检索场景',
                                                  `query_text_masked` varchar(1024) NOT NULL COMMENT '脱敏后的查询文本',
                                                  `query_hash` char(64) NOT NULL COMMENT '查询文本SHA-256摘要',

                                                  `top_k` int NOT NULL DEFAULT 5 COMMENT '召回数量',
                                                  `min_score` decimal(6,4) DEFAULT NULL COMMENT '最小相似度阈值',
                                                  `filters_json` json DEFAULT NULL COMMENT '过滤条件JSON',

                                                  `hit_count` int NOT NULL DEFAULT 0 COMMENT '实际命中数量',
                                                  `result_json` json DEFAULT NULL COMMENT '召回结果JSON，包含chunkId、score等脱敏信息',

                                                  `success` tinyint NOT NULL DEFAULT 1 COMMENT '是否成功：0失败，1成功',
                                                  `duration_ms` bigint DEFAULT NULL COMMENT '耗时毫秒',
                                                  `error_message` varchar(1024) DEFAULT NULL COMMENT '失败信息',
                                                  `trace_id` varchar(128) DEFAULT NULL COMMENT '链路追踪ID',

                                                  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                  `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人ID',
                                                  `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人ID',
                                                  `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                                                  PRIMARY KEY (`id`),
                                                  UNIQUE KEY `uk_ai_retrieval_no_deleted` (`retrieval_no`, `deleted`),
                                                  KEY `idx_ai_retrieval_admin_time` (`admin_id`, `create_time`),
                                                  KEY `idx_ai_retrieval_scene_time` (`scene`, `create_time`),
                                                  KEY `idx_ai_retrieval_query_hash` (`query_hash`),
                                                  KEY `idx_ai_retrieval_trace_id` (`trace_id`),
                                                  KEY `idx_ai_retrieval_school_campus` (`school_id`, `campus_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI知识库召回测试日志表';