package com.campus.runner.modules.wallet.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.wallet.dto.AppWalletFlowPageQueryDTO;
import com.campus.runner.modules.wallet.vo.AppWalletFlowVO;
import com.campus.runner.modules.wallet.vo.AppWalletVO;

/**
 * 小程序钱包服务。
 */
public interface AppWalletService {

    /**
     * 查询当前登录用户的钱包账户。
     */
    AppWalletVO getMyWallet();

    /**
     * 分页查询当前登录用户的钱包流水。
     */
    PageResult<AppWalletFlowVO> pageMyWalletFlows(
            AppWalletFlowPageQueryDTO queryDTO
    );
}