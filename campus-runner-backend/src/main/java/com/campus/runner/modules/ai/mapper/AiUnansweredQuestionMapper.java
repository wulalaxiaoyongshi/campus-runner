package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiUnansweredQuestion;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AiUnansweredQuestionMapper
        extends BaseMapper<AiUnansweredQuestion> {
}
