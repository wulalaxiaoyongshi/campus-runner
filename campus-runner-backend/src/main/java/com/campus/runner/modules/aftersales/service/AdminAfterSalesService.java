package com.campus.runner.modules.aftersales.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.aftersales.dto.AfterSalesAssignRequest;
import com.campus.runner.modules.aftersales.dto.AfterSalesCasePageQueryDTO;
import com.campus.runner.modules.aftersales.dto.AfterSalesCloseRequest;
import com.campus.runner.modules.aftersales.dto.AfterSalesNoteRequest;
import com.campus.runner.modules.aftersales.vo.AfterSalesCaseDetailVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesCasePageVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesNoteVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesOperationResultVO;

/**
 * 后台统一售后管理服务。
 *
 * P04 第六批：
 * 1. 后台售后案件分页
 * 2. 后台售后案件详情
 * 3. 分派售后案件
 * 4. 添加售后备注
 * 5. 关闭售后案件
 */
public interface AdminAfterSalesService {

    /**
     * 后台分页查询售后案件。
     */
    PageResult<AfterSalesCasePageVO> pageAfterSalesCases(
            AfterSalesCasePageQueryDTO queryDTO
    );

    /**
     * 后台查询售后案件详情。
     */
    AfterSalesCaseDetailVO getAfterSalesCaseDetail(
            Long caseId
    );

    /**
     * 分派售后案件。
     */
    AfterSalesOperationResultVO assignAfterSalesCase(
            Long caseId,
            AfterSalesAssignRequest request
    );

    /**
     * 添加售后备注。
     */
    AfterSalesNoteVO addAfterSalesNote(
            Long caseId,
            AfterSalesNoteRequest request
    );

    /**
     * 关闭售后案件。
     */
    AfterSalesOperationResultVO closeAfterSalesCase(
            Long caseId,
            AfterSalesCloseRequest request
    );
}