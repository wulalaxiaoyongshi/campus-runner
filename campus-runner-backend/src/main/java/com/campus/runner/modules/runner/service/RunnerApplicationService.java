package com.campus.runner.modules.runner.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.runner.dto.*;
import com.campus.runner.modules.runner.vo.*;

/**
 * 跑腿员申请业务接口。
 */
public interface RunnerApplicationService {

    AppRunnerApplicationStatusVO submitApplication(AppRunnerApplicationSubmitRequest request);

    AppRunnerApplicationStatusVO getMyApplicationStatus();

    PageResult<AdminRunnerApplicationPageVO> pageAdminApplications(AdminRunnerApplicationPageQueryDTO queryDTO);

    AdminRunnerApplicationDetailVO getAdminApplicationDetail(Long applicationId);

    Boolean approveApplication(Long applicationId, AdminRunnerApplicationApproveRequest request);

    Boolean rejectApplication(Long applicationId, AdminRunnerApplicationRejectRequest request);
}