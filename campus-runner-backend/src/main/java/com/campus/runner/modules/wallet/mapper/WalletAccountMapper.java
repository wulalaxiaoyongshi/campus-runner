package com.campus.runner.modules.wallet.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.wallet.entity.WalletAccount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 钱包账户 Mapper。
 */
@Mapper
public interface WalletAccountMapper extends BaseMapper<WalletAccount> {

    /**
     * 根据用户 ID 查询钱包账户。
     *
     * @param userId 用户 ID
     * @return 钱包账户
     */
    WalletAccount selectByUserId(@Param("userId") Long userId);

    /**
     * 修复历史钱包缺失的学校和校区。
     *
     * @param walletId 钱包 ID
     * @param schoolId 学校 ID
     * @param campusId 校区 ID
     * @return 影响行数
     */
    int updateSchoolCampusIfMissing(@Param("walletId") Long walletId,
                                    @Param("schoolId") Long schoolId,
                                    @Param("campusId") Long campusId);
}