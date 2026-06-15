package com.campus.runner.modules.runner.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.runner.entity.RunnerProfile;
import org.apache.ibatis.annotations.Mapper;

/**
 * 跑腿员档案 Mapper。
 */
@Mapper
public interface RunnerProfileMapper extends BaseMapper<RunnerProfile> {
}