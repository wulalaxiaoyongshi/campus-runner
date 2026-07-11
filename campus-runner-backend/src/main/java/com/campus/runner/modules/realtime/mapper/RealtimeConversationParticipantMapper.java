package com.campus.runner.modules.realtime.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.realtime.entity.RealtimeConversationParticipant;
import org.apache.ibatis.annotations.Mapper;

/**
 * 会话参与人 Mapper。
 */
@Mapper
public interface RealtimeConversationParticipantMapper
        extends BaseMapper<RealtimeConversationParticipant> {
}