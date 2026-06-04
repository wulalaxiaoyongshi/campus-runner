package com.campus.runner.modules.runner.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.runner.entity.RunnerApplication;
import org.apache.ibatis.annotations.Mapper;

/**
 * 跑腿员申请 Mapper。
 */
@Mapper
public interface RunnerApplicationMapper extends BaseMapper<RunnerApplication> {
}