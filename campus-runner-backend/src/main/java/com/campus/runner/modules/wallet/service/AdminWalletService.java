package com.campus.runner.modules.wallet.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.wallet.dto.AdminWalletPageQueryDTO;
import com.campus.runner.modules.wallet.vo.AdminWalletPageVO;

/**
 * 后台钱包账户服务。
 */
public interface AdminWalletService {

    /**
     * 分页查询钱包账户。
     */
    PageResult<AdminWalletPageVO> pageWallets(
            AdminWalletPageQueryDTO queryDTO
    );
}