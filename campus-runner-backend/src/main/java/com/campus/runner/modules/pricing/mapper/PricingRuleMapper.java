package com.campus.runner.modules.pricing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.pricing.entity.PricingRule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 定价规则 Mapper。
 */
@Mapper
public interface PricingRuleMapper extends BaseMapper<PricingRule> {
}