package com.campus.runner.modules.address.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小程序地址簿 VO。
 */
@Data
public class AddressVO {

    private Long addressId;

    private Long schoolId;

    private Long campusId;

    private Long userId;

    private String contactName;

    private String contactPhone;

    private Long locationId;

    private String locationName;

    private String addressDetail;

    private Integer defaultFlag;

    private Integer addressStatus;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}