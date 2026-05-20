package com.campus.runner.common.constants;

/**
 * 系统通用常量。
 *
 * 说明：
 * 1. 常量统一管理，避免魔法值散落在业务代码里。
 * 2. 后续订单状态、支付状态建议用枚举，不建议直接用常量。
 */
public final class CommonConstant {

    private CommonConstant() {
    }

    /**
     * 未删除。
     */
    public static final Integer NOT_DELETED = 0;

    /**
     * 已删除。
     */
    public static final Integer DELETED = 1;

    /**
     * 启用。
     */
    public static final Integer ENABLED = 1;

    /**
     * 禁用。
     */
    public static final Integer DISABLED = 0;

    /**
     * 默认页码。
     */
    public static final Integer DEFAULT_PAGE_NO = 1;

    /**
     * 默认每页条数。
     */
    public static final Integer DEFAULT_PAGE_SIZE = 10;

    /**
     * 最大每页条数，防止有人一次查太多拖垮数据库。
     */
    public static final Integer MAX_PAGE_SIZE = 100;
}
