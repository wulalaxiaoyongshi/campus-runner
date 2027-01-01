-- Release generation locks left by terminal AI complaint analyses.
-- Older code used updateById with a null field, so MyBatis-Plus skipped the column.
UPDATE ai_complaint_analysis
SET active_generation_key = NULL,
    update_time = CURRENT_TIMESTAMP(3)
WHERE analysis_status IN ('SUCCESS', 'FAILED')
  AND active_generation_key IS NOT NULL
  AND deleted = 0;
