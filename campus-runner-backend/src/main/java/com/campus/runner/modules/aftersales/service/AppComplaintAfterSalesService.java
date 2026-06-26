package com.campus.runner.modules.aftersales.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.aftersales.dto.AfterSalesCancelRequest;
import com.campus.runner.modules.aftersales.dto.ComplaintEvidenceAddRequest;
import com.campus.runner.modules.aftersales.dto.ComplaintPageQueryDTO;
import com.campus.runner.modules.aftersales.vo.AfterSalesOperationResultVO;
import com.campus.runner.modules.aftersales.vo.ComplaintDetailVO;
import com.campus.runner.modules.aftersales.vo.ComplaintPageVO;

/**
 * App 端投诉售后服务。
 *
 * P04 第四批接口：
 * 1. 我的投诉分页
 * 2. 投诉详情
 * 3. 补充投诉证据
 * 4. 撤回投诉
 */
public interface AppComplaintAfterSalesService {

    /**
     * 分页查询我的投诉。
     */
    PageResult<ComplaintPageVO> pageMyComplaints(
            ComplaintPageQueryDTO queryDTO
    );

    /**
     * 查询我的投诉详情。
     */
    ComplaintDetailVO getMyComplaintDetail(
            Long complaintId
    );

    /**
     * 补充投诉证据。
     */
    AfterSalesOperationResultVO addComplaintEvidences(
            Long complaintId,
            ComplaintEvidenceAddRequest request
    );

    /**
     * 撤回投诉。
     */
    AfterSalesOperationResultVO cancelComplaint(
            Long complaintId,
            AfterSalesCancelRequest request
    );
}