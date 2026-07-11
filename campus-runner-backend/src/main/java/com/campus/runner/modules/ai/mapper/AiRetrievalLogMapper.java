package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiRetrievalLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P12 AI 知识库召回日志 Mapper。
 */
@Mapper
public interface AiRetrievalLogMapper
        extends BaseMapper<AiRetrievalLog> {

    @Select("""
        SELECT *
        FROM ai_retrieval_log
        WHERE retrieval_no = #{retrievalNo}
          AND deleted = 0
        LIMIT 1
        """)
    AiRetrievalLog selectByRetrievalNo(
            @Param("retrievalNo") String retrievalNo
    );
}