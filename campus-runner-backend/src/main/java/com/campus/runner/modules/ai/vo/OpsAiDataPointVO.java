package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsAiDataPointVO {

    /**
     * 可以是日期、分类名称、校区名称等安全维度值。
     */
    private Object x;

    private BigDecimal y;
}
