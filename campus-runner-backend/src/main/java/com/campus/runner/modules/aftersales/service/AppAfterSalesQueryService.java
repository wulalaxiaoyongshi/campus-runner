package com.campus.runner.modules.aftersales.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.aftersales.dto.AfterSalesCasePageQueryDTO;
import com.campus.runner.modules.aftersales.dto.CancelRequestPageQueryDTO;
import com.campus.runner.modules.aftersales.dto.RefundRecordPageQueryDTO;
import com.campus.runner.modules.aftersales.vo.AfterSalesCaseDetailVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesCasePageVO;
import com.campus.runner.modules.aftersales.vo.CancelRequestPageVO;
import com.campus.runner.modules.aftersales.vo.RefundRecordVO;

/**
 * App 端售后进度查询服务。
 *
 * P04 第五批：
 * 1. 我的订单取消申请
 * 2. 我的退款记录
 * 3. 我的统一售后案件
 */
public interface AppAfterSalesQueryService {

    PageResult<CancelRequestPageVO> pageMyCancelRequests(
            CancelRequestPageQueryDTO queryDTO
    );

    CancelRequestPageVO getMyCancelRequestDetail(
            Long requestId
    );

    PageResult<RefundRecordVO> pageMyRefunds(
            RefundRecordPageQueryDTO queryDTO
    );

    RefundRecordVO getMyRefundDetail(
            Long refundId
    );

    PageResult<AfterSalesCasePageVO> pageMyAfterSalesCases(
            AfterSalesCasePageQueryDTO queryDTO
    );

    AfterSalesCaseDetailVO getMyAfterSalesCaseDetail(
            Long caseId
    );
}