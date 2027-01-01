package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class OpsAiSessionCreateRequest {

    @Size(max = 100, message = "title长度不能超过100")
    private String title;

    @Positive(message = "defaultSchoolId必须大于0")
    private Long defaultSchoolId;

    @Positive(message = "defaultCampusId必须大于0")
    private Long defaultCampusId;
}
