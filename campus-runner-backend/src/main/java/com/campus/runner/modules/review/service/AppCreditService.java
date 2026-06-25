package com.campus.runner.modules.review.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.review.dto.CreditRecordPageQueryDTO;
import com.campus.runner.modules.review.vo.CreditProfileVO;
import com.campus.runner.modules.review.vo.CreditRecordVO;

/**
 * App 端信用档案服务。
 *
 * 对应小程序端接口：
 * 1. GET /app-api/v1/credit/me
 * 2. GET /app-api/v1/credit/me/records
 */
public interface AppCreditService {

    /**
     * 查询我的信用档案。
     */
    CreditProfileVO getMyCreditProfile();

    /**
     * 分页查询我的信用流水。
     */
    PageResult<CreditRecordVO> pageMyCreditRecords(
            CreditRecordPageQueryDTO queryDTO
    );
}