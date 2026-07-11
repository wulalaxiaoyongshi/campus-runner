package com.campus.runner.modules.risk.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.risk.entity.RiskCaseLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * P09 风控案件日志 Mapper。
 */
@Mapper
public interface RiskCaseLogMapper
        extends BaseMapper<RiskCaseLog> {
}