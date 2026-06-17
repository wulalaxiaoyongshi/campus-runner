package com.campus.runner.modules.withdraw.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.withdraw.dto.AppWithdrawPageQueryDTO;
import com.campus.runner.modules.withdraw.dto.WithdrawApplyDTO;
import com.campus.runner.modules.withdraw.vo.AppWithdrawVO;

/**
 * 小程序提现服务。
 */
public interface AppWithdrawService {

    /**
     * 分页查询当前用户的提现记录。
     */
    PageResult<AppWithdrawVO> pageMyWithdraws(
            AppWithdrawPageQueryDTO queryDTO
    );

    /**
     * 提交提现申请。
     */
    AppWithdrawVO applyWithdraw(
            WithdrawApplyDTO applyDTO
    );
}