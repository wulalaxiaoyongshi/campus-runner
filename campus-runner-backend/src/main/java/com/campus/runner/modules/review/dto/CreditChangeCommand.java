package com.campus.runner.modules.review.dto;

import lombok.Data;

/**
 * 信用分变更命令。
 *
 * 注意：
 * 1. 这是内部命令对象，不是前端请求 DTO。
 * 2. 评价、申诉、管理员调整都统一构造这个命令。
 * 3. 任何业务都不应该绕过 CreditCoreService 直接修改 credit_account。
 */
@Data
public class CreditChangeCommand {

    private Long schoolId;

    private Long campusId;

    /**
     * 信用主体用户 ID。
     *
     * 例如：
     * 用户评价跑腿员时，这里传 runnerId 对应的 sys_user.id。
     */
    private Long userId;

    /**
     * 主体角色：
     * 1用户，2跑腿员。
     */
    private Integer subjectRole;

    /**
     * 触发规则编码。
     */
    private String ruleCode;

    /**
     * 变更类型：
     * 1评价加分，2评价扣分，3申诉修正，4管理员调整，5评价不变更。
     */
    private Integer changeType;

    /**
     * 信用分变化值，可正可负，也可以为 0。
     */
    private Integer changeScore;

    /**
     * 业务类型：
     * ORDER_REVIEW、REVIEW_APPEAL、ADMIN_ADJUST。
     */
    private String bizType;

    private Long bizId;

    private String bizNo;

    /**
     * 信用流水幂等键。
     *
     * 示例：
     * ORDER_REVIEW:123
     * REVIEW_APPEAL:456
     * ADMIN_ADJUST:adminId:requestId
     */
    private String idempotentKey;

    /**
     * 前端或后台请求 ID。
     */
    private String requestId;

    /**
     * 信用分变更原因。
     */
    private String reason;

    /**
     * 操作人类型：
     * 1用户，2跑腿员，3管理员，4系统。
     */
    private Integer operatorType;

    /**
     * 操作人 ID。
     */
    private Long operatorId;

    /**
     * 扩展信息。
     *
     * Service 内部会用 ObjectMapper 序列化成 JSON 字符串写入 extra_json。
     */
    private Object extra;

    /**
     * 是否增加收到评价总数。
     */
    private Boolean increaseTotalReviewCount;

    /**
     * 是否增加正向评价次数。
     */
    private Boolean increasePositiveCount;

    /**
     * 是否增加负向评价次数。
     */
    private Boolean increaseNegativeCount;

    /**
     * 是否增加申诉次数。
     */
    private Boolean increaseAppealCount;

    /**
     * 是否增加申诉成功次数。
     */
    private Boolean increaseAppealSuccessCount;

    /**
     * 是否增加人工调整次数。
     */
    private Boolean increaseManualAdjustCount;
}