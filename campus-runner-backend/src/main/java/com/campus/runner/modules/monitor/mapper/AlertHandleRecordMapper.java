package com.campus.runner.modules.monitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.monitor.entity.AlertHandleRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 告警处理记录 Mapper。
 */
@Mapper
public interface AlertHandleRecordMapper extends BaseMapper<AlertHandleRecord> {
}