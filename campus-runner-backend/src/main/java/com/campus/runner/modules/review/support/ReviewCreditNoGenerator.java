package com.campus.runner.modules.review.support;

import com.campus.runner.common.id.SnowflakeIdGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * P03 评价与信用体系编号生成器。
 *
 * 说明：
 * 1. 底层复用项目已有 SnowflakeIdGenerator。
 * 2. 不直接把纯雪花 ID 暴露给业务编号。
 */
@Component
@RequiredArgsConstructor
public class ReviewCreditNoGenerator {

    private static final String CREDIT_RECORD_PREFIX =
            "CRD";

    private static final String REVIEW_PREFIX =
            "REV";

    private static final String REVIEW_APPEAL_PREFIX =
            "RAP";

    private final SnowflakeIdGenerator snowflakeIdGenerator;

    /**
     * 信用流水编号。
     */
    public String creditRecordNo() {
        return CREDIT_RECORD_PREFIX
                + snowflakeIdGenerator.nextId();
    }

    /**
     * 评价编号。
     *
     * 后续 P03 第五批提交评价会用。
     */
    public String reviewNo() {
        return REVIEW_PREFIX
                + snowflakeIdGenerator.nextId();
    }

    /**
     * 评价申诉编号。
     *
     * 后续 P03 第五批评价申诉会用。
     */
    public String reviewAppealNo() {
        return REVIEW_APPEAL_PREFIX
                + snowflakeIdGenerator.nextId();
    }
}