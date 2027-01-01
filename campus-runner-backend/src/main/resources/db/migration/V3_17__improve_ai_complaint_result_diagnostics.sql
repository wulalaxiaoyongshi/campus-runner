-- Store a masked and truncated model response when complaint result parsing fails.
ALTER TABLE ai_complaint_analysis
    ADD COLUMN raw_response_excerpt varchar(4000) DEFAULT NULL
        COMMENT 'Masked model response excerpt retained only for failed diagnostics'
        AFTER fail_reason;

-- Align the untouched P11 seed profile with the provider implemented by P14.
UPDATE ai_model_config
SET provider = 'DEEPSEEK',
    chat_model = 'deepseek-chat',
    embedding_model = NULL,
    enabled = 1,
    secret_ref = 'DEEPSEEK_API_KEY',
    remark = 'P14 投诉助手 DeepSeek 配置',
    version = version + 1,
    update_time = CURRENT_TIMESTAMP(3)
WHERE profile_code = 'complaint_analysis'
  AND provider = 'OPENAI'
  AND chat_model = 'gpt-4o-mini'
  AND enabled = 0
  AND deleted = 0;
