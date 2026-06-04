package com.campus.runner.modules.runner.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.runner.dto.AdminRunnerPageQueryDTO;
import com.campus.runner.modules.runner.dto.AdminRunnerStatusUpdateRequest;
import com.campus.runner.modules.runner.vo.AdminRunnerPageVO;

/**
 * 跑腿员管理业务接口。
 */
public interface RunnerService {

    PageResult<AdminRunnerPageVO> pageAdminRunners(AdminRunnerPageQueryDTO queryDTO);

    Boolean updateRunnerStatus(Long runnerId, AdminRunnerStatusUpdateRequest request);
}