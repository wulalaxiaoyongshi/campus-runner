package com.campus.runner.modules.auth.service.impl;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.utils.IpUtils;
import com.campus.runner.config.AppDefaultProperties;
import com.campus.runner.infrastructure.wechat.WxLoginClient;
import com.campus.runner.infrastructure.wechat.WxSessionDTO;
import com.campus.runner.modules.auth.dto.WxLoginDTO;
import com.campus.runner.modules.auth.service.AppAuthService;
import com.campus.runner.modules.auth.vo.AppLoginVO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.GenderEnum;
import com.campus.runner.modules.user.enums.RunnerStatusEnum;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.campus.runner.modules.wallet.entity.WalletAccount;
import com.campus.runner.modules.wallet.enums.WalletAccountStatusEnum;
import com.campus.runner.modules.wallet.mapper.WalletAccountMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 小程序认证服务实现。
 */
@Service
@RequiredArgsConstructor
public class AppAuthServiceImpl implements AppAuthService {

    private final WxLoginClient wxLoginClient;
    private final SysUserMapper sysUserMapper;
    private final WalletAccountMapper walletAccountMapper;
    private final TransactionTemplate transactionTemplate;
    private final AppDefaultProperties appDefaultProperties;

    /**
     * 微信小程序登录。
     *
     * 业务流程：
     * 1. 使用 code 换取 openid。
     * 2. 根据 openid 查询用户。
     * 3. 首次登录创建 sys_user，并写入 school_id、campus_id。
     * 4. 首次登录创建 wallet_account，并写入 school_id、campus_id、account_no。
     * 5. 更新最近登录时间和最近登录 IP。
     * 6. 校验用户状态。
     * 7. 使用 StpKit.APP 生成 app 端 token。
     */
    @Override
    public AppLoginVO wxLogin(WxLoginDTO loginDTO, HttpServletRequest request) {
        String clientIp = IpUtils.getClientIp(request);

        /*
         * 外部 HTTP 调用不放在数据库事务里。
         */
        WxSessionDTO wxSession = wxLoginClient.code2Session(loginDTO.getCode());

        if (wxSession == null || !StringUtils.hasText(wxSession.getOpenid())) {
            throw new BusinessException(ErrorCodeEnum.WECHAT_OPENID_EMPTY);
        }

        /*
         * 本地数据库操作放在事务里。
         */
        LoginDbResult dbResult = transactionTemplate.execute(status -> {
            SysUser user = getOrCreateUser(wxSession, loginDTO);
            WalletAccount walletAccount = getOrCreateWallet(user);
            sysUserMapper.updateLastLoginInfo(user.getId(), LocalDateTime.now(), clientIp);

            SysUser refreshedUser = sysUserMapper.selectById(user.getId());
            WalletAccount refreshedWallet = walletAccountMapper.selectByUserId(user.getId());

            return new LoginDbResult(refreshedUser, refreshedWallet);
        });

        if (dbResult == null || dbResult.user() == null) {
            throw new BusinessException(ErrorCodeEnum.WECHAT_LOGIN_FAILED, "用户登录数据创建失败");
        }

        SysUser user = dbResult.user();
        WalletAccount walletAccount = dbResult.walletAccount();

        if (UserStatusEnum.DISABLED.getCode().equals(user.getUserStatus())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_DISABLED);
        }

        /*
         * 注意：
         * runner_status = 4 已冻结，只代表不能作为跑腿员接单。
         * 不代表普通用户不能登录，所以这里不拦截。
         */
        StpKit.APP.login(user.getId());
        String token = StpKit.APP.getTokenValue();

        return AppLoginVO.builder()
                .token(token)
                .userId(user.getId())
                .schoolId(user.getSchoolId())
                .campusId(user.getCampusId())
                .nickname(user.getNickname())
                .avatarUrl(user.getAvatarUrl())
                .gender(user.getGender())
                .userStatus(user.getUserStatus())
                .runnerStatus(user.getRunnerStatus())
                .walletId(walletAccount == null ? null : walletAccount.getId())
                .walletAccountNo(walletAccount == null ? null : walletAccount.getAccountNo())
                .build();
    }

    /**
     * 小程序退出登录。
     *
     * 业务含义：
     * 1. 清理当前 app token。
     * 2. token 立即失效。
     */
    @Override
    public void logout() {
        if (StpKit.APP.isLogin()) {
            StpKit.APP.logout();
        }
    }

    /**
     * 获取或创建小程序用户。
     *
     * 并发安全说明：
     * 1. sys_user.openid 必须有唯一索引。
     * 2. 如果并发插入导致 DuplicateKeyException，重新查询即可。
     */
    private SysUser getOrCreateUser(WxSessionDTO wxSession, WxLoginDTO loginDTO) {
        SysUser existingUser = sysUserMapper.selectByOpenid(wxSession.getOpenid());
        if (existingUser != null) {
            repairUserSchoolCampusIfNecessary(existingUser);
            updateUserProfileIfNecessary(existingUser, loginDTO);
            return sysUserMapper.selectById(existingUser.getId());
        }

        SysUser newUser = new SysUser();
        newUser.setSchoolId(appDefaultProperties.getSchoolId());
        newUser.setCampusId(appDefaultProperties.getCampusId());
        newUser.setOpenid(wxSession.getOpenid());
        newUser.setUnionid(wxSession.getUnionid());
        newUser.setNickname(StringUtils.hasText(loginDTO.getNickname()) ? loginDTO.getNickname() : "微信用户");
        newUser.setAvatarUrl(loginDTO.getAvatarUrl());
        newUser.setGender(GenderEnum.UNKNOWN.getCode());
        newUser.setUserStatus(UserStatusEnum.ENABLED.getCode());
        newUser.setRunnerStatus(RunnerStatusEnum.NOT_APPLIED.getCode());
        newUser.setLastLoginTime(LocalDateTime.now());
        newUser.setRemark(null);

        try {
            sysUserMapper.insert(newUser);
            return newUser;
        } catch (DuplicateKeyException duplicateKeyException) {
            SysUser userAfterConcurrentInsert = sysUserMapper.selectByOpenid(wxSession.getOpenid());
            if (userAfterConcurrentInsert == null) {
                throw duplicateKeyException;
            }
            repairUserSchoolCampusIfNecessary(userAfterConcurrentInsert);
            return sysUserMapper.selectById(userAfterConcurrentInsert.getId());
        }
    }

    /**
     * 必要时更新用户昵称和头像。
     *
     * 业务含义：
     * 1. 用户再次登录时，如果前端传来了新的昵称或头像，就更新。
     * 2. 如果前端没传，就保留原值。
     */
    private void updateUserProfileIfNecessary(SysUser user, WxLoginDTO loginDTO) {
        String nickname = StringUtils.hasText(loginDTO.getNickname()) ? loginDTO.getNickname() : user.getNickname();
        String avatarUrl = StringUtils.hasText(loginDTO.getAvatarUrl()) ? loginDTO.getAvatarUrl() : user.getAvatarUrl();

        if (!equalsNullable(user.getNickname(), nickname) || !equalsNullable(user.getAvatarUrl(), avatarUrl)) {
            sysUserMapper.updateProfile(user.getId(), nickname, avatarUrl);
        }
    }

    /**
     * 修复历史用户缺失的 school_id 和 campus_id。
     *
     * 业务含义：
     * 如果之前测试时创建了没有 school_id/campus_id 的用户，
     * 再次登录时自动补齐。
     */
    private void repairUserSchoolCampusIfNecessary(SysUser user) {
        if (user.getSchoolId() == null || user.getCampusId() == null) {
            sysUserMapper.updateSchoolCampusIfMissing(
                    user.getId(),
                    appDefaultProperties.getSchoolId(),
                    appDefaultProperties.getCampusId()
            );
        }
    }

    /**
     * 获取或创建用户钱包。
     *
     * 并发安全说明：
     * 1. wallet_account.user_id 建议有唯一索引。
     * 2. 并发插入时捕获 DuplicateKeyException，然后重新查询。
     */
    private WalletAccount getOrCreateWallet(SysUser user) {
        WalletAccount existingWallet = walletAccountMapper.selectByUserId(user.getId());
        if (existingWallet != null) {
            repairWalletSchoolCampusIfNecessary(existingWallet);
            return walletAccountMapper.selectByUserId(user.getId());
        }

        WalletAccount newWallet = new WalletAccount();
        newWallet.setSchoolId(user.getSchoolId());
        newWallet.setCampusId(user.getCampusId());
        newWallet.setAccountNo(generateWalletAccountNo());
        newWallet.setUserId(user.getId());
        newWallet.setAvailableBalance(BigDecimal.ZERO);
        newWallet.setFrozenBalance(BigDecimal.ZERO);
        newWallet.setTotalIncome(BigDecimal.ZERO);
        newWallet.setTotalWithdraw(BigDecimal.ZERO);
        newWallet.setAccountStatus(WalletAccountStatusEnum.NORMAL.getCode());
        newWallet.setVersion(0);

        try {
            walletAccountMapper.insert(newWallet);
            return newWallet;
        } catch (DuplicateKeyException duplicateKeyException) {
            WalletAccount walletAfterConcurrentInsert = walletAccountMapper.selectByUserId(user.getId());
            if (walletAfterConcurrentInsert == null) {
                throw duplicateKeyException;
            }
            repairWalletSchoolCampusIfNecessary(walletAfterConcurrentInsert);
            return walletAccountMapper.selectByUserId(user.getId());
        }
    }

    /**
     * 修复历史钱包缺失的 school_id 和 campus_id。
     */
    private void repairWalletSchoolCampusIfNecessary(WalletAccount walletAccount) {
        if (walletAccount.getSchoolId() == null || walletAccount.getCampusId() == null) {
            walletAccountMapper.updateSchoolCampusIfMissing(
                    walletAccount.getId(),
                    appDefaultProperties.getSchoolId(),
                    appDefaultProperties.getCampusId()
            );
        }
    }

    /**
     * 生成钱包账户编号。
     *
     * 规则：
     * 1. WA 表示 Wallet Account。
     * 2. 后面拼接 UUID，无横线。
     * 3. 长度小于 account_no varchar(64)。
     */
    private String generateWalletAccountNo() {
        return "WA" + UUID.randomUUID().toString().replace("-", "");
    }

    private boolean equalsNullable(String source, String target) {
        if (source == null) {
            return target == null;
        }
        return source.equals(target);
    }

    /**
     * 事务内登录数据结果。
     */
    private record LoginDbResult(SysUser user, WalletAccount walletAccount) {
    }
}