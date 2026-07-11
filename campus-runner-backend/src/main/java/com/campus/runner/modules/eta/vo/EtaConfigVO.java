package com.campus.runner.modules.eta.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ETA 配置返回对象。
 */
@Data
public class EtaConfigVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 是否启用：0禁用，1启用。
     */
    private Integer enabled;

    private String enabledName;

    /**
     * ETA 重新计算间隔秒数。
     */
    private Integer recalculateIntervalSeconds;

    /**
     * 触发重新计算的位置变化阈值，单位米。
     */
    private Integer locationChangeThresholdMeters;

    /**
     * 兜底取件预计分钟数。
     */
    private Integer fallbackPickupMinutes;

    /**
     * 兜底每公里配送分钟数。
     */
    private BigDecimal fallbackDeliveryMinutesPerKm;

    /**
     * 模型模式。
     */
    private String modelMode;

    private String modelModeName;

    /**
     * 当前启用模型版本。
     */
    private String activeModelVersion;

    /**
     * 乐观锁版本号。
     */
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}