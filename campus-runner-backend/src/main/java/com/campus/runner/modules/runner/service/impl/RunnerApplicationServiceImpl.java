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
import com.campus.runner.modules.file.entity.FileResource;
import com.campus.runner.modules.file.mapper.FileResourceMapper;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.location.mapper.CampusLocationDictMapper;
import com.campus.runner.modules.log.service.AdminOperationLogService;
import com.campus.runner.modules.runner.dto.AdminRunnerApplicationApproveRequest;
import com.campus.runner.modules.runner.dto.AdminRunnerApplicationPageQueryDTO;
import com.campus.runner.modules.runner.dto.AdminRunnerApplicationRejectRequest;
import com.campus.runner.modules.runner.dto.AppRunnerApplicationSubmitRequest;
import com.campus.runner.modules.runner.entity.RunnerApplication;
import com.campus.runner.modules.runner.entity.RunnerProfile;
import com.campus.runner.modules.runner.enums.RunnerApplicationAuditStatusEnum;
import com.campus.runner.modules.runner.enums.RunnerStatusEnum;
import com.campus.runner.modules.runner.mapper.RunnerApplicationMapper;
import com.campus.runner.modules.runner.mapper.RunnerProfileMapper;
import com.campus.runner.modules.runner.service.RunnerApplicationService;
import com.campus.runner.modules.runner.vo.AdminRunnerApplicationDetailVO;
import com.campus.runner.modules.runner.vo.AdminRunnerApplicationPageVO;
import com.campus.runner.modules.runner.vo.AppRunnerApplicationStatusVO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 跑腿员申请业务实现。
 *
 * 技术点：
 * 1. Sa-Token 区分 app/admin 登录体系。
 * 2. MyBatis-Plus Wrapper 查询和更新。
 * 3. Spring 事务保证申请、用户状态、文件绑定一致。
 * 4. version 字段手动乐观锁防止重复审核。
 * 5. 管理端按 schoolId/campusId 做数据权限。
 */
@Service
@RequiredArgsConstructor
public class RunnerApplicationServiceImpl implements RunnerApplicationService {

    private static final Integer USER_STATUS_ENABLED = 1;
    private static final Integer SUPER_ADMIN_FLAG = 1;
    private static final Integer ADMIN_STATUS_ENABLED = 1;
    private static final Long NOT_DELETED = 0L;

    private static final Integer FILE_BIZ_TYPE_STUDENT_CARD = 1;
    private static final Integer FILE_UPLOADER_TYPE_APP_USER = 1;
    private static final Integer FILE_STATUS_NORMAL = 1;
    private static final Integer FILE_BIND_STATUS_UNBOUND = 0;
    private static final Integer FILE_BIND_STATUS_BOUND = 1;

    private static final Integer LOCATION_TYPE_DORM = 2;
    private static final Integer LOCATION_STATUS_ENABLED = 1;
    /**
     * runner_profile.runner_status：
     * 0禁用，1正常，2冻结，3拉黑。
     */
    private static final Integer RUNNER_PROFILE_STATUS_NORMAL = 1;

    /**
     * runner_profile.can_accept_order：
     * 0不允许，1允许。
     */
    private static final Integer RUNNER_CAN_ACCEPT = 1;

    private final RunnerApplicationMapper runnerApplicationMapper;
    private final SysUserMapper sysUserMapper;
    private final FileResourceMapper fileResourceMapper;
    private final CampusLocationDictMapper campusLocationDictMapper;
    private final AdminUserMapper adminUserMapper;
    private final AdminOperationLogService adminOperationLogService;
    private final RunnerProfileMapper runnerProfileMapper;
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AppRunnerApplicationStatusVO submitApplication(AppRunnerApplicationSubmitRequest request) {
        StpKit.APP.checkLogin();

        Long appUserId = getCurrentAppUserId();
        SysUser user = getEnabledAppUser(appUserId);

        validateSubmitAllowed(user);

        if (hasPendingApplication(appUserId)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "已有待审核申请，请勿重复提交");
        }

        CampusLocationDict dormLocation = getValidDormLocation(request.getDormLocationId(), user);
        FileResource studentCardFile = getValidStudentCardFile(request.getStudentCardFileId(), appUserId);

        LocalDateTime now = LocalDateTime.now();

        RunnerApplication application = new RunnerApplication();
        application.setSchoolId(user.getSchoolId());
        application.setCampusId(user.getCampusId());
        application.setApplicationNo(generateApplicationNo());
        application.setUserId(appUserId);
        application.setRealName(trimRequired(request.getRealName(), "真实姓名不能为空"));
        application.setPhone(trimRequired(request.getPhone(), "手机号不能为空"));
        application.setStudentNo(trimNullable(request.getStudentNo()));
        application.setCollege(trimNullable(request.getCollege()));
        application.setDormLocationId(dormLocation == null ? null : dormLocation.getId());
        application.setDormLocationName(dormLocation == null ? null : dormLocation.getLocationName());
        application.setStudentCardFileId(studentCardFile.getId());
        application.setAuditStatus(RunnerApplicationAuditStatusEnum.PENDING.getCode());
        application.setVersion(0);
        application.setCreateTime(now);
        application.setUpdateTime(now);
        application.setCreateUser(appUserId);
        application.setUpdateUser(appUserId);
        application.setDeleted(NOT_DELETED);

        int insertRows = runnerApplicationMapper.insert(application);
        if (insertRows != 1 || application.getId() == null) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "提交跑腿员申请失败");
        }

        updateUserToAuditing(user, request);

        bindStudentCardFile(studentCardFile.getId(), appUserId);

        return toAppStatusVO(user.getId(), RunnerStatusEnum.AUDITING.getCode(), application);
    }

    @Override
    public AppRunnerApplicationStatusVO getMyApplicationStatus() {
        StpKit.APP.checkLogin();

        Long appUserId = getCurrentAppUserId();
        SysUser user = getEnabledAppUser(appUserId);

        RunnerApplication latest = getLatestApplication(appUserId);

        return toAppStatusVO(user.getId(), user.getRunnerStatus(), latest);
    }

    @Override
    public PageResult<AdminRunnerApplicationPageVO> pageAdminApplications(AdminRunnerApplicationPageQueryDTO queryDTO) {
        AdminUser admin = getCurrentEnabledAdmin();

        if (queryDTO == null) {
            queryDTO = new AdminRunnerApplicationPageQueryDTO();
        }

        Long pageNo = normalizePageNo(queryDTO.getPageNo());
        Long pageSize = normalizePageSize(queryDTO.getPageSize(), 100L);

        LambdaQueryWrapper<RunnerApplication> queryWrapper = new LambdaQueryWrapper<>();
        applyApplicationDataScope(queryWrapper, admin, queryDTO.getSchoolId(), queryDTO.getCampusId());

        if (StringUtils.hasText(queryDTO.getApplicationNo())) {
            queryWrapper.like(RunnerApplication::getApplicationNo, queryDTO.getApplicationNo().trim());
        }

        if (queryDTO.getUserId() != null) {
            queryWrapper.eq(RunnerApplication::getUserId, queryDTO.getUserId());
        }

        if (StringUtils.hasText(queryDTO.getRealName())) {
            queryWrapper.like(RunnerApplication::getRealName, queryDTO.getRealName().trim());
        }

        if (StringUtils.hasText(queryDTO.getPhone())) {
            queryWrapper.like(RunnerApplication::getPhone, queryDTO.getPhone().trim());
        }

        if (StringUtils.hasText(queryDTO.getStudentNo())) {
            queryWrapper.like(RunnerApplication::getStudentNo, queryDTO.getStudentNo().trim());
        }

        if (queryDTO.getAuditStatus() != null) {
            validateAuditStatus(queryDTO.getAuditStatus());
            queryWrapper.eq(RunnerApplication::getAuditStatus, queryDTO.getAuditStatus());
        }

        if (queryDTO.getBeginTime() != null) {
            queryWrapper.ge(RunnerApplication::getCreateTime, queryDTO.getBeginTime());
        }

        if (queryDTO.getEndTime() != null) {
            queryWrapper.le(RunnerApplication::getCreateTime, queryDTO.getEndTime());
        }

        queryWrapper.orderByDesc(RunnerApplication::getCreateTime);
        queryWrapper.orderByDesc(RunnerApplication::getId);

        Page<RunnerApplication> page = runnerApplicationMapper.selectPage(new Page<>(pageNo, pageSize), queryWrapper);

        List<AdminRunnerApplicationPageVO> records = page.getRecords()
                .stream()
                .map(this::toAdminPageVO)
                .toList();

        return PageResult.of(records, page.getTotal(), pageNo, pageSize);
    }

    @Override
    public AdminRunnerApplicationDetailVO getAdminApplicationDetail(Long applicationId) {
        AdminUser admin = getCurrentEnabledAdmin();

        RunnerApplication application = getExistingApplication(applicationId);

        checkApplicationDataPermission(admin, application);

        return toAdminDetailVO(application);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean approveApplication(
            Long applicationId,
            AdminRunnerApplicationApproveRequest request) {

        AdminUser admin =
                getCurrentEnabledAdmin();

        RunnerApplication application =
                getExistingApplication(applicationId);

        checkApplicationDataPermission(
                admin,
                application
        );

        checkApplicationPending(application);

        LocalDateTime now =
                LocalDateTime.now();

        /*
         * 1. 使用申请表 version 防止两个管理员重复审核。
         */
        LambdaUpdateWrapper<RunnerApplication> updateWrapper =
                new LambdaUpdateWrapper<>();

        updateWrapper.eq(
                RunnerApplication::getId,
                applicationId
        );

        updateWrapper.eq(
                RunnerApplication::getAuditStatus,
                RunnerApplicationAuditStatusEnum
                        .PENDING
                        .getCode()
        );

        updateWrapper.eq(
                RunnerApplication::getVersion,
                application.getVersion()
        );

        updateWrapper.eq(
                RunnerApplication::getDeleted,
                NOT_DELETED
        );

        updateWrapper.set(
                RunnerApplication::getAuditStatus,
                RunnerApplicationAuditStatusEnum
                        .APPROVED
                        .getCode()
        );

        updateWrapper.set(
                RunnerApplication::getAuditUser,
                admin.getId()
        );

        updateWrapper.set(
                RunnerApplication::getAuditTime,
                now
        );

        updateWrapper.set(
                RunnerApplication::getRejectReason,
                null
        );

        updateWrapper.set(
                RunnerApplication::getVersion,
                application.getVersion() + 1
        );

        updateWrapper.set(
                RunnerApplication::getUpdateUser,
                admin.getId()
        );

        updateWrapper.set(
                RunnerApplication::getUpdateTime,
                now
        );

        int rows =
                runnerApplicationMapper.update(
                        null,
                        updateWrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "申请状态已变化，请刷新后重试"
            );
        }

        /*
         * 2. 创建正式跑腿员档案。
         */
        createRunnerProfile(
                application,
                admin.getId(),
                now
        );

        /*
         * 3. 更新用户认证状态。
         */
        updateUserRunnerStatus(
                application.getUserId(),
                RunnerStatusEnum.CERTIFIED.getCode(),
                admin.getId()
        );

        /*
         * 4. 写管理员操作日志。
         */
        adminOperationLogService.recordSuccess(
                admin,
                "跑腿员申请",
                "审核通过",
                application.getId(),
                application.getApplicationNo(),
                request == null
                        ? null
                        : request.getRemark(),
                "审核通过"
        );

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean rejectApplication(Long applicationId, AdminRunnerApplicationRejectRequest request) {
        if (request == null || !StringUtils.hasText(request.getRejectReason())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "拒绝原因不能为空");
        }

        AdminUser admin = getCurrentEnabledAdmin();

        RunnerApplication application = getExistingApplication(applicationId);

        checkApplicationDataPermission(admin, application);
        checkApplicationPending(application);

        LocalDateTime now = LocalDateTime.now();
        String rejectReason = request.getRejectReason().trim();

        LambdaUpdateWrapper<RunnerApplication> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(RunnerApplication::getId, applicationId);
        updateWrapper.eq(RunnerApplication::getAuditStatus, RunnerApplicationAuditStatusEnum.PENDING.getCode());
        updateWrapper.eq(RunnerApplication::getVersion, application.getVersion());
        updateWrapper.eq(RunnerApplication::getDeleted, NOT_DELETED);
        updateWrapper.set(RunnerApplication::getAuditStatus, RunnerApplicationAuditStatusEnum.REJECTED.getCode());
        updateWrapper.set(RunnerApplication::getAuditUser, admin.getId());
        updateWrapper.set(RunnerApplication::getAuditTime, now);
        updateWrapper.set(RunnerApplication::getRejectReason, rejectReason);
        updateWrapper.set(RunnerApplication::getVersion, application.getVersion() + 1);
        updateWrapper.set(RunnerApplication::getUpdateUser, admin.getId());
        updateWrapper.set(RunnerApplication::getUpdateTime, now);

        int rows = runnerApplicationMapper.update(null, updateWrapper);
        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "申请状态已变化，请刷新后重试");
        }

        updateUserRunnerStatus(application.getUserId(), RunnerStatusEnum.REJECTED.getCode(), admin.getId());

        adminOperationLogService.recordSuccess(
                admin,
                "跑腿员申请",
                "审核拒绝",
                application.getId(),
                application.getApplicationNo(),
                rejectReason,
                "审核拒绝"
        );

        return true;
    }

    private void validateSubmitAllowed(SysUser user) {
        if (!USER_STATUS_ENABLED.equals(user.getUserStatus())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_DISABLED, "用户已被禁用，不能申请跑腿员");
        }

        Integer runnerStatus = user.getRunnerStatus();

        if (RunnerStatusEnum.AUDITING.getCode().equals(runnerStatus)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "跑腿员申请正在审核中，请勿重复提交");
        }

        if (RunnerStatusEnum.CERTIFIED.getCode().equals(runnerStatus)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "你已是认证跑腿员，无需重复申请");
        }

        if (RunnerStatusEnum.FROZEN.getCode().equals(runnerStatus)) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "跑腿员账号已被冻结，不能重新申请");
        }

        if (!RunnerStatusEnum.NOT_APPLIED.getCode().equals(runnerStatus)
                && !RunnerStatusEnum.REJECTED.getCode().equals(runnerStatus)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "当前状态不允许提交跑腿员申请");
        }
    }

    private boolean hasPendingApplication(Long appUserId) {
        LambdaQueryWrapper<RunnerApplication> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RunnerApplication::getUserId, appUserId);
        queryWrapper.eq(RunnerApplication::getAuditStatus, RunnerApplicationAuditStatusEnum.PENDING.getCode());
        queryWrapper.last("LIMIT 1");

        return runnerApplicationMapper.selectOne(queryWrapper) != null;
    }

    private CampusLocationDict getValidDormLocation(Long dormLocationId, SysUser user) {
        if (dormLocationId == null) {
            return null;
        }

        CampusLocationDict location = campusLocationDictMapper.selectById(dormLocationId);

        if (location == null || isDeleted(location.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "宿舍楼不存在");
        }

        if (!LOCATION_STATUS_ENABLED.equals(location.getLocationStatus())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "宿舍楼已禁用");
        }

        if (!LOCATION_TYPE_DORM.equals(location.getLocationType())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请选择宿舍楼类型地点");
        }

        if (!user.getSchoolId().equals(location.getSchoolId())
                || !user.getCampusId().equals(location.getCampusId())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "宿舍楼不属于当前校区");
        }

        return location;
    }

    private FileResource getValidStudentCardFile(Long fileId, Long appUserId) {
        if (fileId == null || fileId <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "学生证照片文件ID不合法");
        }

        FileResource file = fileResourceMapper.selectById(fileId);

        if (file == null || isDeleted(file.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "学生证照片不存在");
        }

        if (!FILE_STATUS_NORMAL.equals(file.getFileStatus())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "学生证照片已被禁用");
        }

        if (!FILE_BIZ_TYPE_STUDENT_CARD.equals(file.getBizType())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "文件业务类型不是学生证照片");
        }

        if (!FILE_UPLOADER_TYPE_APP_USER.equals(file.getUploaderType())
                || !appUserId.equals(file.getUploaderId())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "无权限使用该学生证照片");
        }

        if (!FILE_BIND_STATUS_UNBOUND.equals(file.getBindStatus())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "学生证照片已被其他业务绑定，请重新上传");
        }

        if (file.getExpireTime() != null && file.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "学生证照片已过期，请重新上传");
        }

        return file;
    }

    private void updateUserToAuditing(SysUser user, AppRunnerApplicationSubmitRequest request) {
        LambdaUpdateWrapper<SysUser> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(SysUser::getId, user.getId());
        updateWrapper.eq(SysUser::getRunnerStatus, user.getRunnerStatus());
        updateWrapper.eq(SysUser::getDeleted, NOT_DELETED);
        updateWrapper.set(SysUser::getRunnerStatus, RunnerStatusEnum.AUDITING.getCode());
        updateWrapper.set(SysUser::getRealName, trimRequired(request.getRealName(), "真实姓名不能为空"));
        updateWrapper.set(SysUser::getPhone, trimRequired(request.getPhone(), "手机号不能为空"));
        updateWrapper.set(SysUser::getStudentNo, trimNullable(request.getStudentNo()));
        updateWrapper.set(SysUser::getCollege, trimNullable(request.getCollege()));
        updateWrapper.set(SysUser::getUpdateUser, user.getId());
        updateWrapper.set(SysUser::getUpdateTime, LocalDateTime.now());

        int rows = sysUserMapper.update(null, updateWrapper);

        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "用户跑腿员状态已变化，请刷新后重试");
        }
    }

    private void bindStudentCardFile(Long fileId, Long appUserId) {
        LambdaUpdateWrapper<FileResource> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(FileResource::getId, fileId);
        updateWrapper.eq(FileResource::getUploaderId, appUserId);
        updateWrapper.eq(FileResource::getUploaderType, FILE_UPLOADER_TYPE_APP_USER);
        updateWrapper.eq(FileResource::getBizType, FILE_BIZ_TYPE_STUDENT_CARD);
        updateWrapper.eq(FileResource::getBindStatus, FILE_BIND_STATUS_UNBOUND);
        updateWrapper.eq(FileResource::getFileStatus, FILE_STATUS_NORMAL);
        updateWrapper.eq(FileResource::getDeleted, NOT_DELETED);
        updateWrapper.set(FileResource::getBindStatus, FILE_BIND_STATUS_BOUND);
        updateWrapper.set(FileResource::getExpireTime, null);
        updateWrapper.set(FileResource::getUpdateUser, appUserId);
        updateWrapper.set(FileResource::getUpdateTime, LocalDateTime.now());

        int rows = fileResourceMapper.update(null, updateWrapper);

        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "绑定学生证照片失败，请重新上传");
        }
    }

    private void updateUserRunnerStatus(Long userId, Integer runnerStatus, Long adminId) {
        LambdaUpdateWrapper<SysUser> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(SysUser::getId, userId);
        updateWrapper.eq(SysUser::getDeleted, NOT_DELETED);
        updateWrapper.set(SysUser::getRunnerStatus, runnerStatus);
        updateWrapper.set(SysUser::getUpdateUser, adminId);
        updateWrapper.set(SysUser::getUpdateTime, LocalDateTime.now());

        int rows = sysUserMapper.update(null, updateWrapper);

        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "更新用户跑腿员状态失败");
        }
    }

    private RunnerApplication getLatestApplication(Long userId) {
        LambdaQueryWrapper<RunnerApplication> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RunnerApplication::getUserId, userId);
        queryWrapper.orderByDesc(RunnerApplication::getCreateTime);
        queryWrapper.orderByDesc(RunnerApplication::getId);
        queryWrapper.last("LIMIT 1");

        return runnerApplicationMapper.selectOne(queryWrapper);
    }

    private RunnerApplication getExistingApplication(Long applicationId) {
        if (applicationId == null || applicationId <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "申请ID不合法");
        }

        RunnerApplication application = runnerApplicationMapper.selectById(applicationId);

        if (application == null || isDeleted(application.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "跑腿员申请不存在");
        }

        return application;
    }

    private void checkApplicationPending(RunnerApplication application) {
        if (!RunnerApplicationAuditStatusEnum.PENDING.getCode().equals(application.getAuditStatus())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "该申请已处理，不能重复审核");
        }
    }

    private void applyApplicationDataScope(LambdaQueryWrapper<RunnerApplication> queryWrapper,
                                           AdminUser admin,
                                           Long requestSchoolId,
                                           Long requestCampusId) {
        if (isSuperAdmin(admin)) {
            if (requestSchoolId != null) {
                queryWrapper.eq(RunnerApplication::getSchoolId, requestSchoolId);
            }
            if (requestCampusId != null) {
                queryWrapper.eq(RunnerApplication::getCampusId, requestCampusId);
            }
            return;
        }

        checkAdminSchoolCampusBound(admin);
        queryWrapper.eq(RunnerApplication::getSchoolId, admin.getSchoolId());
        queryWrapper.eq(RunnerApplication::getCampusId, admin.getCampusId());
    }

    private void checkApplicationDataPermission(AdminUser admin, RunnerApplication application) {
        if (isSuperAdmin(admin)) {
            return;
        }

        checkAdminSchoolCampusBound(admin);

        if (!admin.getSchoolId().equals(application.getSchoolId())
                || !admin.getCampusId().equals(application.getCampusId())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "无权限操作该申请");
        }
    }

    private Long getCurrentAppUserId() {
        return Long.valueOf(StpKit.APP.getLoginId().toString());
    }

    private SysUser getEnabledAppUser(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);

        if (user == null || isDeleted(user.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_NOT_FOUND, "小程序用户不存在");
        }

        if (!USER_STATUS_ENABLED.equals(user.getUserStatus())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_DISABLED, "用户已被禁用");
        }

        return user;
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

    private void validateAuditStatus(Integer auditStatus) {
        if (!RunnerApplicationAuditStatusEnum.isValid(auditStatus)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "审核状态只能是0到3");
        }
    }

    private Long normalizePageNo(Long pageNo) {
        return pageNo == null || pageNo <= 0 ? 1L : pageNo;
    }

    private Long normalizePageSize(Long pageSize, Long maxPageSize) {
        if (pageSize == null || pageSize <= 0) {
            return 10L;
        }
        return Math.min(pageSize, maxPageSize);
    }

    private String generateApplicationNo() {
        String prefix = "RA" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int random = ThreadLocalRandom.current().nextInt(100000, 999999);
        return prefix + random;
    }

    private String trimRequired(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, message);
        }
        return value.trim();
    }

    private String trimNullable(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private AppRunnerApplicationStatusVO toAppStatusVO(Long userId, Integer runnerStatus, RunnerApplication application) {
        AppRunnerApplicationStatusVO vo = new AppRunnerApplicationStatusVO();
        vo.setRunnerStatus(runnerStatus);

        if (application == null) {
            return vo;
        }

        vo.setApplicationId(application.getId());
        vo.setApplicationNo(application.getApplicationNo());
        vo.setAuditStatus(application.getAuditStatus());
        vo.setRealName(application.getRealName());
        vo.setPhone(application.getPhone());
        vo.setStudentNo(application.getStudentNo());
        vo.setCollege(application.getCollege());
        vo.setDormLocationId(application.getDormLocationId());
        vo.setDormLocationName(application.getDormLocationName());
        vo.setStudentCardFileId(application.getStudentCardFileId());
        vo.setStudentCardPreviewUrl("/app-api/v1/files/" + application.getStudentCardFileId() + "/preview");
        vo.setAuditUser(application.getAuditUser());
        vo.setAuditTime(application.getAuditTime());
        vo.setRejectReason(application.getRejectReason());
        vo.setCreateTime(application.getCreateTime());
        return vo;
    }

    private AdminRunnerApplicationPageVO toAdminPageVO(RunnerApplication application) {
        AdminRunnerApplicationPageVO vo = new AdminRunnerApplicationPageVO();
        vo.setApplicationId(application.getId());
        vo.setSchoolId(application.getSchoolId());
        vo.setCampusId(application.getCampusId());
        vo.setApplicationNo(application.getApplicationNo());
        vo.setUserId(application.getUserId());
        vo.setRealName(application.getRealName());
        vo.setPhone(application.getPhone());
        vo.setStudentNo(application.getStudentNo());
        vo.setCollege(application.getCollege());
        vo.setDormLocationName(application.getDormLocationName());
        vo.setAuditStatus(application.getAuditStatus());
        vo.setAuditUser(application.getAuditUser());
        vo.setAuditTime(application.getAuditTime());
        vo.setRejectReason(application.getRejectReason());
        vo.setCreateTime(application.getCreateTime());
        return vo;
    }

    private AdminRunnerApplicationDetailVO toAdminDetailVO(RunnerApplication application) {
        AdminRunnerApplicationDetailVO vo = new AdminRunnerApplicationDetailVO();
        vo.setApplicationId(application.getId());
        vo.setSchoolId(application.getSchoolId());
        vo.setCampusId(application.getCampusId());
        vo.setApplicationNo(application.getApplicationNo());
        vo.setUserId(application.getUserId());
        vo.setRealName(application.getRealName());
        vo.setPhone(application.getPhone());
        vo.setStudentNo(application.getStudentNo());
        vo.setCollege(application.getCollege());
        vo.setDormLocationId(application.getDormLocationId());
        vo.setDormLocationName(application.getDormLocationName());
        vo.setStudentCardFileId(application.getStudentCardFileId());
        vo.setStudentCardPreviewUrl("/admin-api/v1/files/" + application.getStudentCardFileId() + "/preview");
        vo.setAuditStatus(application.getAuditStatus());
        vo.setAuditUser(application.getAuditUser());
        vo.setAuditTime(application.getAuditTime());
        vo.setRejectReason(application.getRejectReason());
        vo.setVersion(application.getVersion());
        vo.setCreateTime(application.getCreateTime());
        vo.setUpdateTime(application.getUpdateTime());
        return vo;
    }
    /**
     * 审核通过后创建正式跑腿员档案。
     */
    private RunnerProfile createRunnerProfile(
            RunnerApplication application,
            Long adminId,
            LocalDateTime approvedTime) {

        /*
         * 先检查当前用户是否已经存在有效跑腿员档案。
         */
        RunnerProfile existing =
                findRunnerProfileByUserId(
                        application.getUserId()
                );

        if (existing != null) {
            /*
             * 正常情况下，待审核申请不应该已经拥有跑腿员档案。
             *
             * 如果已经存在，说明历史数据或业务流程有异常，
             * 不应该再插入第二条，也不应该自动解除冻结或拉黑。
             */
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "用户已存在跑腿员档案，请检查历史数据"
            );
        }

        RunnerProfile profile =
                new RunnerProfile();

        profile.setSchoolId(
                application.getSchoolId()
        );

        profile.setCampusId(
                application.getCampusId()
        );

        profile.setRunnerNo(
                generateRunnerNo()
        );

        profile.setUserId(
                application.getUserId()
        );

        profile.setRealName(
                application.getRealName()
        );

        profile.setPhone(
                application.getPhone()
        );

        profile.setStudentNo(
                application.getStudentNo()
        );

        profile.setCollege(
                application.getCollege()
        );

        profile.setDormLocationId(
                application.getDormLocationId()
        );

        profile.setDormLocationName(
                application.getDormLocationName()
        );

        /*
         * 新审核通过的跑腿员默认正常并允许接单。
         */
        profile.setRunnerStatus(
                RUNNER_PROFILE_STATUS_NORMAL
        );

        profile.setCanAcceptOrder(
                RUNNER_CAN_ACCEPT
        );

        profile.setTotalOrders(0);
        profile.setCompletedOrders(0);
        profile.setCancelCount(0);
        profile.setComplaintCount(0);

        profile.setRating(
                new BigDecimal("5.00")
        );

        profile.setApprovedTime(
                approvedTime
        );

        profile.setFrozenReason(null);

        profile.setCreateTime(
                approvedTime
        );

        profile.setUpdateTime(
                approvedTime
        );

        profile.setCreateUser(
                adminId
        );

        profile.setUpdateUser(
                adminId
        );

        profile.setDeleted(
                NOT_DELETED
        );

        int insertRows =
                runnerProfileMapper.insert(
                        profile
                );

        if (insertRows != 1
                || profile.getId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "创建跑腿员档案失败"
            );
        }

        return profile;
    }

    private RunnerProfile findRunnerProfileByUserId(
            Long userId) {

        LambdaQueryWrapper<RunnerProfile> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RunnerProfile::getUserId,
                userId
        );

        wrapper.eq(
                RunnerProfile::getDeleted,
                NOT_DELETED
        );

        wrapper.last("LIMIT 1");

        return runnerProfileMapper.selectOne(
                wrapper
        );
    }
    private String generateRunnerNo() {
        String timePart =
                LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern(
                                "yyyyMMddHHmmssSSS"
                        )
                );

        int randomPart =
                ThreadLocalRandom.current()
                        .nextInt(100000, 1000000);

        return "RN" + timePart + randomPart;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && !NOT_DELETED.equals(deleted);
    }
}