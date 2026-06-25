package com.campus.runner.modules.review.service;

import com.campus.runner.modules.review.dto.CreditChangeCommand;
import com.campus.runner.modules.review.entity.CreditAccount;
import com.campus.runner.modules.review.entity.CreditRule;
import com.campus.runner.modules.review.vo.CreditChangeResultVO;

/**
 * 信用账户核心服务。
 *
 * 这是 P03 最核心的服务。
 *
 * 后续所有信用变化都必须走这里：
 * 1. 提交评价导致加分/扣分；
 * 2. 评价申诉通过后修正信用；
 * 3. 管理员人工调整信用分。
 *
 * 禁止其他业务直接 update credit_account。
 */
public interface CreditCoreService {

    /**
     * 查询或创建信用账户。
     *
     * 主要用于：
     * 1. App 查询我的信用档案；
     * 2. 用户首次产生信用行为前初始化账户。
     */
    CreditAccount getOrCreateAccount(
            Long userId,
            Long schoolId,
            Long campusId,
            Long operatorId
    );

    /**
     * 根据用户 ID 查询信用账户。
     *
     * 不存在时返回 null。
     */
    CreditAccount getAccount(
            Long userId
    );

    /**
     * 根据订单评价评分匹配启用的信用规则。
     */
    CreditRule resolveOrderReviewRule(
            Integer rating
    );

    /**
     * 应用一次信用分变更。
     *
     * 要求：
     * 1. 必须在外层业务事务内调用。
     * 2. 先写 credit_record。
     * 3. 再更新 credit_account。
     * 4. 通过 idempotentKey 防止重复信用流水。
     */
    CreditChangeResultVO applyCreditChange(
            CreditChangeCommand command
    );
}