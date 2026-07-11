package com.campus.runner.modules.dispatch.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 智能派单配置 VO。
 */
@Data
public class DispatchConfigVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private Integer enabled;

    private String enabledName;

    private Integer autoDispatchEnabled;

    private String autoDispatchEnabledName;

    private Integer recommendEnabled;

    private String recommendEnabledName;

    private Integer maxCandidateCount;

    private Integer maxDispatchDistanceMeters;

    private Integer dispatchTimeoutSeconds;

    private Integer recommendCacheSeconds;

    private BigDecimal distanceWeight;

    private BigDecimal ratingWeight;

    private BigDecimal creditWeight;

    private BigDecimal activityWeight;

    private String modelMode;

    private String modelModeName;

    private String activeModelVersion;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}