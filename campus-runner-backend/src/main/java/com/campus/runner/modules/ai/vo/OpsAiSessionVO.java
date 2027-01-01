package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsAiSessionVO {

    private Long sessionId;
    private String title;
    private Long adminId;
    private String status;
    private Long defaultSchoolId;
    private Long defaultCampusId;
    private LocalDateTime lastQueryTime;
    private LocalDateTime createTime;
}
