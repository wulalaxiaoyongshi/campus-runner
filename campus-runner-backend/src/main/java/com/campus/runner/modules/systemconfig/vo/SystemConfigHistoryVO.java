package com.campus.runner.modules.systemconfig.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统配置历史 VO。
 */
@Data
public class SystemConfigHistoryVO {

    private Long historyId;

    private Long schoolId;

    private Long campusId;

    private Long configId;

    private String configKey;

    private String oldValue;

    private String newValue;

    private String changeReason;

    private Long operatorId;

    private String operatorName;

    private LocalDateTime createTime;
}