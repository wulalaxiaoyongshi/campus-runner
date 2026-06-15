package com.campus.runner.modules.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.payment.entity.RefundRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 退款流水 Mapper。
 */
@Mapper
public interface RefundRecordMapper extends BaseMapper<RefundRecord> {
}