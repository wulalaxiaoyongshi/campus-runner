package com.campus.runner.modules.aftersales.support;

import com.campus.runner.common.id.SnowflakeIdGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * P04 售后编号生成器。
 *
 * 说明：
 * 1. 售后案件编号：ASC + 雪花ID。
 * 2. 保持和订单、评价、信用流水编号风格一致。
 */
@Component
@RequiredArgsConstructor
public class AfterSalesNoGenerator {

    private static final String AFTER_SALES_CASE_PREFIX = "ASC";

    private final SnowflakeIdGenerator snowflakeIdGenerator;

    /**
     * 生成售后案件编号。
     */
    public String afterSalesCaseNo() {
        return AFTER_SALES_CASE_PREFIX + snowflakeIdGenerator.nextId();
    }
}