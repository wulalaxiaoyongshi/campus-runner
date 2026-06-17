package com.campus.runner.modules.withdraw.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.withdraw.dto.AdminWithdrawPageQueryDTO;
import com.campus.runner.modules.withdraw.dto.WithdrawApproveDTO;
import com.campus.runner.modules.withdraw.dto.WithdrawRejectDTO;
import com.campus.runner.modules.withdraw.vo.AdminWithdrawDetailVO;
import com.campus.runner.modules.withdraw.vo.AdminWithdrawOperationVO;
import com.campus.runner.modules.withdraw.vo.AdminWithdrawPageVO;

/**
 * 管理端提现服务。
 */
public interface AdminWithdrawService {

    PageResult<AdminWithdrawPageVO> pageWithdraws(
            AdminWithdrawPageQueryDTO queryDTO
    );

    AdminWithdrawDetailVO getWithdrawDetail(
            Long withdrawId
    );

    AdminWithdrawOperationVO approveWithdraw(
            Long withdrawId,
            WithdrawApproveDTO approveDTO
    );

    AdminWithdrawOperationVO rejectWithdraw(
            Long withdrawId,
            WithdrawRejectDTO rejectDTO
    );
}