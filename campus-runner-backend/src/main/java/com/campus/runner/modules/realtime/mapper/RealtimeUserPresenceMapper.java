package com.campus.runner.modules.realtime.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.realtime.entity.RealtimeUserPresence;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户在线状态 Mapper。
 */
@Mapper
public interface RealtimeUserPresenceMapper
        extends BaseMapper<RealtimeUserPresence> {
}