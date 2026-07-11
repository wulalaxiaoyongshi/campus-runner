package com.campus.runner.modules.dispatch.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.dispatch.dto.DispatchAutoStartDTO;
import com.campus.runner.modules.dispatch.dto.DispatchCandidateQueryDTO;
import com.campus.runner.modules.dispatch.dto.DispatchConfigUpdateDTO;
import com.campus.runner.modules.dispatch.dto.DispatchManualAssignDTO;
import com.campus.runner.modules.dispatch.dto.DispatchTaskPageQueryDTO;
import com.campus.runner.modules.dispatch.dto.DispatchTaskRetryDTO;
import com.campus.runner.modules.dispatch.vo.DispatchCandidateListVO;
import com.campus.runner.modules.dispatch.vo.DispatchConfigVO;
import com.campus.runner.modules.dispatch.vo.DispatchOperationVO;
import com.campus.runner.modules.dispatch.vo.DispatchTaskDetailVO;
import com.campus.runner.modules.dispatch.vo.DispatchTaskVO;

/**
 * 后台智能派单 Service。
 *
 * 覆盖 AdminDispatch 8 个接口。
 */
public interface AdminDispatchService {

    /**
     * 查询智能派单配置。
     */
    DispatchConfigVO getConfig();

    /**
     * 修改智能派单配置。
     */
    DispatchConfigVO updateConfig(
            DispatchConfigUpdateDTO updateDTO
    );

    /**
     * 启动订单自动派单。
     */
    DispatchOperationVO startAutoDispatch(
            Long orderId,
            DispatchAutoStartDTO startDTO
    );

    /**
     * 计算订单候选跑腿员。
     */
    DispatchCandidateListVO calculateCandidates(
            Long orderId,
            DispatchCandidateQueryDTO queryDTO
    );

    /**
     * 人工分派订单给跑腿员。
     */
    DispatchOperationVO manualAssign(
            Long orderId,
            DispatchManualAssignDTO assignDTO
    );

    /**
     * 分页查询派单任务。
     */
    PageResult<DispatchTaskVO> pageTasks(
            DispatchTaskPageQueryDTO queryDTO
    );

    /**
     * 查询派单任务详情。
     */
    DispatchTaskDetailVO getTaskDetail(
            Long taskId
    );

    /**
     * 重试失败派单任务。
     */
    DispatchOperationVO retryTask(
            Long taskId,
            DispatchTaskRetryDTO retryDTO
    );
}