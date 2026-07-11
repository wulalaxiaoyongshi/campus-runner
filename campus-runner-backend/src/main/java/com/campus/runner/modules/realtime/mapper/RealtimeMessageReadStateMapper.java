package com.campus.runner.modules.realtime.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.realtime.entity.RealtimeMessageReadState;
import org.apache.ibatis.annotations.Mapper;

/**
 * 消息已读状态 Mapper。
 */
@Mapper
public interface RealtimeMessageReadStateMapper
        extends BaseMapper<RealtimeMessageReadState> {
}