package com.campus.runner.modules.order.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.order.dto.AdminComplaintHandleDTO;
import com.campus.runner.modules.order.dto.AdminComplaintPageQueryDTO;
import com.campus.runner.modules.order.vo.AdminComplaintDetailVO;
import com.campus.runner.modules.order.vo.AdminComplaintHandleVO;
import com.campus.runner.modules.order.vo.AdminComplaintPageVO;

/**
 * 管理员投诉服务。
 */
public interface AdminComplaintService {

    PageResult<AdminComplaintPageVO> pageComplaints(
            AdminComplaintPageQueryDTO queryDTO
    );

    AdminComplaintDetailVO getComplaintDetail(
            Long complaintId
    );

    AdminComplaintHandleVO handleComplaint(
            Long complaintId,
            AdminComplaintHandleDTO handleDTO
    );
}