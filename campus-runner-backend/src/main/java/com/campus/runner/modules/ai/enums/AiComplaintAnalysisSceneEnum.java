package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum AiComplaintAnalysisSceneEnum {
    DRAFT("DRAFT"),
    ADMIN("ADMIN"),
    REGENERATE("REGENERATE");

    private final String code;
}
