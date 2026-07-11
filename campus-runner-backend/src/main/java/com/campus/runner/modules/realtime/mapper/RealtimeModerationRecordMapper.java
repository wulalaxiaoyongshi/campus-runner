package com.campus.runner.modules.realtime.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.realtime.entity.RealtimeModerationRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 实时会话后台处置记录 Mapper。
 */
@Mapper
public interface RealtimeModerationRecordMapper
        extends BaseMapper<RealtimeModerationRecord> {
}