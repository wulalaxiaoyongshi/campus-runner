package com.campus.runner.modules.ai.dto;

import lombok.Data;

@Data
public class AiCustomerSessionPageQueryDTO {

    private Long pageNo = 1L;
    private Long pageSize = 10L;
    private String status;
}
