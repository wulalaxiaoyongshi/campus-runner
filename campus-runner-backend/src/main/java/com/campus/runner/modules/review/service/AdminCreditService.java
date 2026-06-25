package com.campus.runner.modules.review.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.review.dto.CreditAdjustmentRequest;
import com.campus.runner.modules.review.dto.CreditRecordPageQueryDTO;
import com.campus.runner.modules.review.dto.CreditRuleUpdateRequest;
import com.campus.runner.modules.review.vo.CreditAdjustmentResultVO;
import com.campus.runner.modules.review.vo.CreditRecordVO;
import com.campus.runner.modules.review.vo.CreditRuleVO;

import java.util.List;

/**
 * 后台信用管理服务。
 *
 * P03 第六批接口：
 * 1. 查询信用规则
 * 2. 修改信用规则
 * 3. 分页查询信用流水
 * 4. 管理员人工调整信用分
 */
public interface AdminCreditService {

    /**
     * 查询信用规则列表。
     */
    List<CreditRuleVO> listCreditRules();

    /**
     * 修改信用规则。
     */
    CreditRuleVO updateCreditRule(
            String ruleCode,
            CreditRuleUpdateRequest request
    );

    /**
     * 分页查询信用流水。
     */
    PageResult<CreditRecordVO> pageCreditRecords(
            CreditRecordPageQueryDTO queryDTO
    );

    /**
     * 管理员人工调整信用分。
     */
    CreditAdjustmentResultVO adjustCredit(
            CreditAdjustmentRequest request
    );
}