package com.campus.runner.modules.systemconfig.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统配置详情 VO。
 */
@Data
public class SystemConfigDetailVO {

    private Long configId;

    private Long schoolId;

    private Long campusId;

    private String configKey;

    private String configValue;

    private Integer configType;

    private String configGroup;

    private String configName;

    private String description;

    private Integer configStatus;

    private Integer editableFlag;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}