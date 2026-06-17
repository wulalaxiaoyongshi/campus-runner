package com.campus.runner.modules.wallet.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.wallet.dto.AdminWalletFlowPageQueryDTO;
import com.campus.runner.modules.wallet.vo.AdminWalletFlowPageVO;

/**
 * 后台钱包流水服务。
 */
public interface AdminWalletFlowService {

    /**
     * 分页查询钱包流水。
     */
    PageResult<AdminWalletFlowPageVO> pageWalletFlows(
            AdminWalletFlowPageQueryDTO queryDTO
    );
}