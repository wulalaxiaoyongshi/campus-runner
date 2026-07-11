package com.campus.runner.modules.pricing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.pricing.entity.PriceQuote;
import org.apache.ibatis.annotations.Mapper;

/**
 * 价格报价 Mapper。
 */
@Mapper
public interface PriceQuoteMapper extends BaseMapper<PriceQuote> {
}