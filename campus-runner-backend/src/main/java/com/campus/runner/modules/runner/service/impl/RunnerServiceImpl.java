package com.campus.runner.modules.runner.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.log.service.AdminOperationLogService;
import com.campus.runner.modules.runner.dto.AdminRunnerPageQueryDTO;
import com.campus.runner.modules.runner.dto.AdminRunnerStatusUpdateRequest;
import com.campus.runner.modules.runner.enums.RunnerStatusEnum;
import com.campus.runner.modules.runner.service.RunnerService;
import com.campus.runner.modules.runner.vo.AdminRunnerPageVO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 后台跑腿员管理业务实现。
 */
@Service
@RequiredArgsConstructor
public class RunnerServiceImpl implements RunnerService {

    private static final Integer SUPER_ADMIN_FLAG = 1;
    private static final Integer ADMIN_STATUS_ENABLED = 1;
    private static final Long NOT_DELETED = 0L;

    private final SysUserMapper sysUserMapper;
    private final AdminUserMapper adminUserMapper;
    private final AdminOperationLogService adminOperationLogService;

    @Override
    public PageResult<AdminRunnerPageVO> pageAdminRunners(AdminRunnerPageQueryDTO queryDTO) {
        AdminUser admin = getCurrentEnabledAdmin();

        if (queryDTO == null) {
            queryDTO = new AdminRunnerPageQueryDTO();
        }

        Long pageNo = queryDTO.getPageNo() == null || queryDTO.getPageNo() <= 0 ? 1L : queryDTO.getPageNo();
        Long pageSize = queryDTO.getPageSize() == null || queryDTO.getPageSize() <= 0 ? 10L : Math.min(queryDTO.getPageSize(), 100L);

        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();

        applyRunnerDataScope(queryWrapper, admin, queryDTO.getSchoolId(), queryDTO.getCampusId());

        if (queryDTO.getRunnerStatus() != null) {
            if (!RunnerStatusEnum.isRunnerManageStatus(queryDTO.getRunnerStatus())) {
                throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "跑腿员状态只能是2已认证或4已冻结");
            }
            queryWrapper.eq(SysUser::getRunnerStatus, queryDTO.getRunnerStatus());
        } else {
            queryWrapper.in(SysUser::getRunnerStatus,
                    RunnerStatusEnum.CERTIFIED.getCode(),
                    RunnerStatusEnum.FROZEN.getCode());
        }

        if (StringUtils.hasText(queryDTO.getRealName())) {
            queryWrapper.like(SysUser::getRealName, queryDTO.getRealName().trim());
        }

        if (StringUtils.hasText(queryDTO.getPhone())) {
            queryWrapper.like(SysUser::getPhone, queryDTO.getPhone().trim());
        }

        if (StringUtils.hasText(queryDTO.getStudentNo())) {
            queryWrapper.like(SysUser::getStudentNo, queryDTO.getStudentNo().trim());
        }

        if (StringUtils.hasText(queryDTO.getCollege())) {
            queryWrapper.like(SysUser::getCollege, queryDTO.getCollege().trim());
        }

        if (queryDTO.getBeginTime() != null) {
            queryWrapper.ge(SysUser::getCreateTime, queryDTO.getBeginTime());
        }

        if (queryDTO.getEndTime() != null) {
            queryWrapper.le(SysUser::getCreateTime, queryDTO.getEndTime());
        }

        queryWrapper.orderByDesc(SysUser::getCreateTime);
        queryWrapper.orderByDesc(SysUser::getId);

        Page<SysUser> page = sysUserMapper.selectPage(new Page<>(pageNo, pageSize), queryWrapper);

        List<AdminRunnerPageVO> records = page.getRecords()
                .stream()
                .map(this::toRunnerPageVO)
                .toList();

        return PageResult.of(records, page.getTotal(), pageNo, pageSize);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateRunnerStatus(Long runnerId, AdminRunnerStatusUpdateRequest request) {
        if (runnerId == null || runnerId <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "跑腿员ID不合法");
        }

        if (request == null || request.getRunnerStatus() == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "跑腿员状态不能为空");
        }

        if (!RunnerStatusEnum.isRunnerManageStatus(request.getRunnerStatus())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "跑腿员状态只能是2已认证或4已冻结");
        }

        AdminUser admin = getCurrentEnabledAdmin();

        SysUser runner = sysUserMapper.selectById(runnerId);

        if (runner == null || isDeleted(runner.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "跑腿员不存在");
        }

        checkRunnerDataPermission(admin, runner);

        if (!RunnerStatusEnum.isRunnerManageStatus(runner.getRunnerStatus())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "该用户不是可管理的跑腿员");
        }

        if (request.getRunnerStatus().equals(runner.getRunnerStatus())) {
            return true;
        }

        LambdaUpdateWrapper<SysUser> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(SysUser::getId, runnerId);
        updateWrapper.eq(SysUser::getDeleted, NOT_DELETED);
        updateWrapper.in(SysUser::getRunnerStatus,
                RunnerStatusEnum.CERTIFIED.getCode(),
                RunnerStatusEnum.FROZEN.getCode());
        updateWrapper.set(SysUser::getRunnerStatus, request.getRunnerStatus());
        updateWrapper.set(SysUser::getRemark, trimNullable(request.getRemark()));
        updateWrapper.set(SysUser::getUpdateUser, admin.getId());
        updateWrapper.set(SysUser::getUpdateTime, LocalDateTime.now());

        int rows = sysUserMapper.update(null, updateWrapper);

        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "跑腿员状态已变化，请刷新后重试");
        }

        String operationType = RunnerStatusEnum.FROZEN.getCode().equals(request.getRunnerStatus())
                ? "冻结跑腿员"
                : "解冻跑腿员";

        adminOperationLogService.recordSuccess(
                admin,
                "跑腿员管理",
                operationType,
                runnerId,
                null,
                trimNullable(request.getRemark()),
                operationType + "成功"
        );

        return true;
    }

    private void applyRunnerDataScope(LambdaQueryWrapper<SysUser> queryWrapper,
                                      AdminUser admin,
                                      Long requestSchoolId,
                                      Long requestCampusId) {
        if (isSuperAdmin(admin)) {
            if (requestSchoolId != null) {
                queryWrapper.eq(SysUser::getSchoolId, requestSchoolId);
            }
            if (requestCampusId != null) {
                queryWrapper.eq(SysUser::getCampusId, requestCampusId);
            }
            return;
        }

        checkAdminSchoolCampusBound(admin);
        queryWrapper.eq(SysUser::getSchoolId, admin.getSchoolId());
        queryWrapper.eq(SysUser::getCampusId, admin.getCampusId());
    }

    private void checkRunnerDataPermission(AdminUser admin, SysUser runner) {
        if (isSuperAdmin(admin)) {
            return;
        }

        checkAdminSchoolCampusBound(admin);

        if (!admin.getSchoolId().equals(runner.getSchoolId())
                || !admin.getCampusId().equals(runner.getCampusId())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "无权限操作该跑腿员");
        }
    }

    private AdminUser getCurrentEnabledAdmin() {
        StpKit.ADMIN.checkLogin();

        Long adminId = Long.valueOf(StpKit.ADMIN.getLoginId().toString());

        AdminUser admin = adminUserMapper.selectById(adminId);

        if (admin == null || isDeleted(admin.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员不存在");
        }

        if (!ADMIN_STATUS_ENABLED.equals(admin.getAdminStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员账号已禁用");
        }

        return admin;
    }

    private void checkAdminSchoolCampusBound(AdminUser admin) {
        if (admin.getSchoolId() == null || admin.getSchoolId() <= 0) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员未绑定学校");
        }

        if (admin.getCampusId() == null || admin.getCampusId() <= 0) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员未绑定校区");
        }
    }

    private boolean isSuperAdmin(AdminUser admin) {
        return admin != null && SUPER_ADMIN_FLAG.equals(admin.getSuperAdminFlag());
    }

    private AdminRunnerPageVO toRunnerPageVO(SysUser user) {
        AdminRunnerPageVO vo = new AdminRunnerPageVO();
        vo.setRunnerId(user.getId());
        vo.setSchoolId(user.getSchoolId());
        vo.setCampusId(user.getCampusId());
        vo.setNickname(user.getNickname());
        vo.setAvatarUrl(user.getAvatarUrl());
        vo.setPhone(user.getPhone());
        vo.setRealName(user.getRealName());
        vo.setStudentNo(user.getStudentNo());
        vo.setCollege(user.getCollege());
        vo.setGender(user.getGender());
        vo.setUserStatus(user.getUserStatus());
        vo.setRunnerStatus(user.getRunnerStatus());
        vo.setLastLoginTime(user.getLastLoginTime());
        vo.setLastLoginIp(user.getLastLoginIp());
        vo.setCreateTime(user.getCreateTime());
        return vo;
    }

    private String trimNullable(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && !NOT_DELETED.equals(deleted);
    }
}