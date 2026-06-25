package com.campus.runner.modules.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改信用规则请求。
 *
 * 对应接口：
 * PUT /admin-api/v1/credit/rules/{ruleCode}
 */
@Data
public class CreditRuleUpdateRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @Size(max = 128, message = "规则名称长度不能超过128位")
    private String ruleName;

    /**
     * 作用对象角色：
     * 0不限，1用户，2跑腿员。
     */
    @NotNull(message = "作用对象角色不能为空")
    private Integer subjectRole;

    @Min(value = 1, message = "最低评分不能小于1")
    @Max(value = 5, message = "最低评分不能大于5")
    private Integer minRating;

    @Min(value = 1, message = "最高评分不能小于1")
    @Max(value = 5, message = "最高评分不能大于5")
    private Integer maxRating;

    @NotNull(message = "信用分变化值不能为空")
    @Min(value = -100, message = "信用分变化值不能小于-100")
    @Max(value = 100, message = "信用分变化值不能大于100")
    private Integer changeScore;

    @Min(value = 0, message = "单日限制不能小于0")
    @Max(value = 999, message = "单日限制不能超过999")
    private Integer dailyLimit;

    /**
     * 规则状态：0禁用，1启用。
     */
    @NotNull(message = "规则状态不能为空")
    private Integer ruleStatus;

    @Size(max = 255, message = "备注长度不能超过255位")
    private String remark;
}