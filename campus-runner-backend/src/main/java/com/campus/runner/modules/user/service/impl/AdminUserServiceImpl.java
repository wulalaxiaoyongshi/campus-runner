package com.campus.runner.modules.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.runner.entity.RunnerApplication;
import com.campus.runner.modules.runner.mapper.RunnerApplicationMapper;
import com.campus.runner.modules.user.dto.AdminUserPageQueryDTO;
import com.campus.runner.modules.user.dto.AdminUserStatusUpdateDTO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.campus.runner.modules.user.service.AdminUserService;
import com.campus.runner.modules.user.vo.AdminUserDetailVO;
import com.campus.runner.modules.user.vo.AdminUserPageVO;
import com.campus.runner.modules.wallet.entity.WalletAccount;
import com.campus.runner.modules.wallet.mapper.WalletAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 后台用户管理服务实现。
 *
 * 企业级要点：
 * 1. 后台查询用户只读，不加事务。
 * 2. 修改状态必须加事务。
 * 3. 用户状态只能是 0 或 1。
 * 4. 后台只能修改 user_status，不能直接修改 runner_status。
 * 5. 跑腿员最新申请使用 MyBatis-Plus Wrapper 查询，不依赖自定义 Mapper 方法。
 */
@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    private final SysUserMapper sysUserMapper;
    private final RunnerApplicationMapper runnerApplicationMapper;
    private final WalletAccountMapper walletAccountMapper;

    /**
     * 分页查询小程序用户。
     *
     * @param queryDTO 查询参数
     * @return 用户分页数据
     */
    @Override
    public PageResult<AdminUserPageVO> pageUsers(AdminUserPageQueryDTO queryDTO) {
        normalizePageQuery(queryDTO);

        Long total = sysUserMapper.countAdminUserPage(queryDTO);

        if (total == null || total == 0) {
            return PageResult.of(List.of(), 0L, queryDTO.getPageNo(), queryDTO.getPageSize());
        }

        List<AdminUserPageVO> records = sysUserMapper.selectAdminUserPage(queryDTO);

        return PageResult.of(records, total, queryDTO.getPageNo(), queryDTO.getPageSize());
    }

    /**
     * 查询用户详情。
     *
     * @param userId 用户 ID
     * @return 用户详情
     */
    @Override
    public AdminUserDetailVO getUserDetail(Long userId) {
        validateUserId(userId);

        SysUser user = getExistingUser(userId);

        /*
         * 原来的写法：
         * runnerApplicationMapper.selectLatestByUserId(userId)
         *
         * 现在 RunnerApplicationMapper 按我之前给你的写法只继承 BaseMapper，
         * 所以这里改成 MyBatis-Plus LambdaQueryWrapper 查询最新一条申请。
         *
         * 业务逻辑不变：
         * 仍然是查询该用户最新的一条跑腿员申请。
         */
        RunnerApplication latestApplication = getLatestRunnerApplication(userId);

        WalletAccount walletAccount = walletAccountMapper.selectByUserId(userId);

        return buildDetailVO(user, latestApplication, walletAccount);
    }

    /**
     * 修改用户状态。
     *
     * @param userId    用户 ID
     * @param updateDTO 修改参数
     * @return 修改后的用户详情
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminUserDetailVO updateUserStatus(Long userId, AdminUserStatusUpdateDTO updateDTO) {
        validateUserId(userId);

        if (updateDTO == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求参数不能为空");
        }

        validateUserStatus(updateDTO.getUserStatus());

        SysUser user = getExistingUser(userId);

        /*
         * 接口幂等性设计：
         * 状态没变，直接返回现有数据，不执行 UPDATE。
         */
        if (updateDTO.getUserStatus().equals(user.getUserStatus())) {
            return getUserDetail(userId);
        }

        Long currentAdminId = Long.valueOf(StpKit.ADMIN.getLoginId().toString());

        String remark = StringUtils.hasText(updateDTO.getRemark())
                ? updateDTO.getRemark().trim()
                : null;

        int affectedRows = sysUserMapper.updateUserStatusById(
                userId,
                updateDTO.getUserStatus(),
                remark,
                currentAdminId
        );

        if (affectedRows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "修改用户状态失败");
        }

        return getUserDetail(userId);
    }

    /**
     * 查询用户最新一条跑腿员申请。
     *
     * 作用：
     * 1. 替代旧的 runnerApplicationMapper.selectLatestByUserId(userId)。
     * 2. 不需要 XML。
     * 3. 不需要在 RunnerApplicationMapper 里额外声明方法。
     *
     * 排序规则：
     * 1. create_time 倒序。
     * 2. id 倒序兜底。
     *
     * @param userId 用户 ID
     * @return 最新跑腿员申请，没有则返回 null
     */
    private RunnerApplication getLatestRunnerApplication(Long userId) {
        LambdaQueryWrapper<RunnerApplication> queryWrapper = new LambdaQueryWrapper<>();

        queryWrapper.eq(RunnerApplication::getUserId, userId);
        queryWrapper.orderByDesc(RunnerApplication::getCreateTime);
        queryWrapper.orderByDesc(RunnerApplication::getId);
        queryWrapper.last("LIMIT 1");

        return runnerApplicationMapper.selectOne(queryWrapper);
    }

    /**
     * 标准化分页查询参数。
     */
    private void normalizePageQuery(AdminUserPageQueryDTO queryDTO) {
        if (queryDTO == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "查询参数不能为空");
        }

        queryDTO.setNickname(trimToNull(queryDTO.getNickname()));
        queryDTO.setPhone(trimToNull(queryDTO.getPhone()));
        queryDTO.setRealName(trimToNull(queryDTO.getRealName()));
        queryDTO.setStudentNo(trimToNull(queryDTO.getStudentNo()));

        if (queryDTO.getPageNo() == null || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(10L);
        }

        if (queryDTO.getPageSize() > 100) {
            queryDTO.setPageSize(100L);
        }
    }

    /**
     * 校验用户 ID。
     */
    private void validateUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "用户ID不合法");
        }
    }

    /**
     * 校验用户状态。
     */
    private void validateUserStatus(Integer userStatus) {
        if (userStatus == null || !(userStatus == 0 || userStatus == 1)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "用户状态只能是0或1");
        }
    }

    /**
     * 查询用户，不存在则抛异常。
     */
    private SysUser getExistingUser(Long userId) {
        SysUser user = sysUserMapper.selectAdminUserById(userId);

        if (user == null) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_NOT_FOUND, "用户不存在");
        }

        return user;
    }

    /**
     * 构建用户详情 VO。
     */
    private AdminUserDetailVO buildDetailVO(SysUser user,
                                            RunnerApplication runnerApplication,
                                            WalletAccount walletAccount) {
        return AdminUserDetailVO.builder()
                .userInfo(buildUserInfo(user))
                .runnerApplication(buildRunnerApplicationInfo(runnerApplication))
                .wallet(buildWalletInfo(walletAccount))
                .build();
    }

    /**
     * 构建用户基础信息。
     */
    private AdminUserDetailVO.UserInfo buildUserInfo(SysUser user) {
        return AdminUserDetailVO.UserInfo.builder()
                .userId(user.getId())
                .schoolId(user.getSchoolId())
                .campusId(user.getCampusId())
                .nickname(user.getNickname())
                .avatarUrl(user.getAvatarUrl())
                .phone(user.getPhone())
                .realName(user.getRealName())
                .studentNo(user.getStudentNo())
                .college(user.getCollege())
                .gender(user.getGender())
                .userStatus(user.getUserStatus())
                .runnerStatus(user.getRunnerStatus())
                .lastLoginTime(user.getLastLoginTime())
                .lastLoginIp(user.getLastLoginIp())
                .remark(user.getRemark())
                .createTime(user.getCreateTime())
                .updateTime(user.getUpdateTime())
                .build();
    }

    /**
     * 构建跑腿员申请信息。
     */
    private AdminUserDetailVO.RunnerApplicationInfo buildRunnerApplicationInfo(RunnerApplication application) {
        if (application == null) {
            return null;
        }

        return AdminUserDetailVO.RunnerApplicationInfo.builder()
                .applicationId(application.getId())
                .applicationNo(application.getApplicationNo())
                .userId(application.getUserId())
                .realName(application.getRealName())
                .phone(application.getPhone())
                .studentNo(application.getStudentNo())
                .college(application.getCollege())
                .dormLocationId(application.getDormLocationId())
                .dormLocationName(application.getDormLocationName())
                .studentCardFileId(application.getStudentCardFileId())
                .auditStatus(application.getAuditStatus())
                .auditUser(application.getAuditUser())
                .auditTime(application.getAuditTime())
                .rejectReason(application.getRejectReason())
                .createTime(application.getCreateTime())
                .build();
    }

    /**
     * 构建钱包信息。
     */
    private AdminUserDetailVO.WalletInfo buildWalletInfo(WalletAccount walletAccount) {
        if (walletAccount == null) {
            return null;
        }

        return AdminUserDetailVO.WalletInfo.builder()
                .walletId(walletAccount.getId())
                .accountNo(walletAccount.getAccountNo())
                .userId(walletAccount.getUserId())
                .availableBalance(walletAccount.getAvailableBalance())
                .frozenBalance(walletAccount.getFrozenBalance())
                .totalIncome(walletAccount.getTotalIncome())
                .totalWithdraw(walletAccount.getTotalWithdraw())
                .accountStatus(walletAccount.getAccountStatus())
                .createTime(walletAccount.getCreateTime())
                .build();
    }

    /**
     * 字符串去空格。
     */
    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }
}