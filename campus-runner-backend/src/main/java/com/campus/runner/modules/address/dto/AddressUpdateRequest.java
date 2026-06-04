package com.campus.runner.modules.address.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改地址请求体。
 */
@Data
public class AddressUpdateRequest {

    /**
     * 联系人姓名。
     */
    @Size(max = 32, message = "联系人姓名长度不能超过32位")
    private String contactName;

    /**
     * 联系人手机号。
     */
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "联系人手机号格式不正确")
    private String contactPhone;

    /**
     * 校园地点 ID。
     */
    private Long locationId;

    /**
     * 详细地址。
     */
    @Size(max = 255, message = "详细地址长度不能超过255位")
    private String addressDetail;

    /**
     * 是否默认地址：0否，1是。
     */
    @Min(value = 0, message = "默认地址标识只能是0或1")
    @Max(value = 1, message = "默认地址标识只能是0或1")
    private Integer defaultFlag;
}