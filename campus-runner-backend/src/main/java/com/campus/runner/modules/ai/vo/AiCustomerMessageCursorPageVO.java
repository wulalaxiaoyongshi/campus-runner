package com.campus.runner.modules.ai.vo;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiCustomerMessageCursorPageVO {

    private List<AiCustomerMessageVO> records;
    private Long total;
    private String nextCursor;
    private Boolean hasMore;
}
