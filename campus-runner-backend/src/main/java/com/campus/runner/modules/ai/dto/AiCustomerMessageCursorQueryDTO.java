package com.campus.runner.modules.ai.dto;

import lombok.Data;

@Data
public class AiCustomerMessageCursorQueryDTO {

    private String cursor;
    private Long limit = 20L;
}
