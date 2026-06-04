package com.campus.runner.modules.notice.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.notice.dto.AdminNoticeCreateRequest;
import com.campus.runner.modules.notice.dto.AdminNoticePageQueryDTO;
import com.campus.runner.modules.notice.dto.AdminNoticeUpdateRequest;
import com.campus.runner.modules.notice.dto.AppNoticePageQueryDTO;
import com.campus.runner.modules.notice.entity.Notice;
import com.campus.runner.modules.notice.enums.NoticeStatusEnum;
import com.campus.runner.modules.notice.enums.NoticeTopFlagEnum;
import com.campus.runner.modules.notice.enums.NoticeTypeEnum;
import com.campus.runner.modules.notice.mapper.NoticeMapper;
import com.campus.runner.modules.notice.service.NoticeService;
import com.campus.runner.modules.notice.vo.AdminNoticeDetailVO;
import com.campus.runner.modules.notice.vo.AdminNoticePageVO;
import com.campus.runner.modules.notice.vo.AppNoticeDetailVO;
import com.campus.runner.modules.notice.vo.AppNoticePageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 公告业务实现。
 *
 * 技术点：
 * 1. MyBatis-Plus Page 分页查询。
 * 2. MyBatis-Plus LambdaQueryWrapper 类型安全查询。
 * 3. MyBatis-Plus LambdaUpdateWrapper 精准更新。
 * 4. Sa-Token 获取当前后台管理员。
 * 5. Spring @Transactional 保证写操作事务一致性。
 * 6. 数据权限：普通管理员只能操作自己学校、校区的数据。
 */
@Service
@RequiredArgsConstructor
public class NoticeServiceImpl implements NoticeService {

    private static final Integer SUPER_ADMIN_FLAG = 1;
    private static final Integer ADMIN_STATUS_ENABLED = 1;
    private static final Long NOT_DELETED = 0L;

    /**
     * 第一版小程序端公告默认学校和校区。
     *
     * 后续如果小程序支持多校区选择，可以从当前用户、请求参数或上下文中取 schoolId/campusId。
     */
    private static final Long DEFAULT_SCHOOL_ID = 1L;
    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private final NoticeMapper noticeMapper;
    private final AdminUserMapper adminUserMapper;

    /**
     * 后台分页查询公告。
     */
    @Override
    public PageResult<AdminNoticePageVO> pageAdminNotices(AdminNoticePageQueryDTO queryDTO) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();

        if (queryDTO == null) {
            queryDTO = new AdminNoticePageQueryDTO();
        }

        Long pageNo = normalizePageNo(queryDTO.getPageNo());
        Long pageSize = normalizePageSize(queryDTO.getPageSize(), 100L);

        LambdaQueryWrapper<Notice> queryWrapper = new LambdaQueryWrapper<>();

        applyAdminDataScope(queryWrapper, currentAdmin, queryDTO.getSchoolId(), queryDTO.getCampusId());

        if (StringUtils.hasText(queryDTO.getNoticeTitle())) {
            queryWrapper.like(Notice::getNoticeTitle, queryDTO.getNoticeTitle().trim());
        }

        if (queryDTO.getNoticeType() != null) {
            validateNoticeType(queryDTO.getNoticeType());
            queryWrapper.eq(Notice::getNoticeType, queryDTO.getNoticeType());
        }

        if (queryDTO.getNoticeStatus() != null) {
            validateNoticeStatus(queryDTO.getNoticeStatus());
            queryWrapper.eq(Notice::getNoticeStatus, queryDTO.getNoticeStatus());
        }

        if (queryDTO.getTopFlag() != null) {
            validateTopFlag(queryDTO.getTopFlag());
            queryWrapper.eq(Notice::getTopFlag, queryDTO.getTopFlag());
        }

        if (queryDTO.getBeginTime() != null) {
            queryWrapper.ge(Notice::getCreateTime, queryDTO.getBeginTime());
        }

        if (queryDTO.getEndTime() != null) {
            queryWrapper.le(Notice::getCreateTime, queryDTO.getEndTime());
        }

        queryWrapper.orderByDesc(Notice::getTopFlag);
        queryWrapper.orderByDesc(Notice::getPublishTime);
        queryWrapper.orderByDesc(Notice::getCreateTime);
        queryWrapper.orderByDesc(Notice::getId);

        Page<Notice> page = noticeMapper.selectPage(new Page<>(pageNo, pageSize), queryWrapper);

        List<AdminNoticePageVO> records = page.getRecords()
                .stream()
                .map(this::toAdminNoticePageVO)
                .toList();

        return PageResult.of(records, page.getTotal(), pageNo, pageSize);
    }

    /**
     * 后台新增公告。
     *
     * 新增后的公告默认是草稿。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminNoticeDetailVO createNotice(AdminNoticeCreateRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        AdminUser currentAdmin = getCurrentEnabledAdmin();

        Long schoolId;
        Long campusId;

        if (isSuperAdmin(currentAdmin)) {
            schoolId = request.getSchoolId() != null ? request.getSchoolId() : DEFAULT_SCHOOL_ID;
            campusId = request.getCampusId() != null ? request.getCampusId() : DEFAULT_CAMPUS_ID;
        } else {
            checkAdminSchoolCampusBound(currentAdmin);
            schoolId = currentAdmin.getSchoolId();
            campusId = currentAdmin.getCampusId();
        }

        validateId(schoolId, "学校ID不合法");
        validateId(campusId, "校区ID不合法");
        validateNoticeType(request.getNoticeType());
        validateTopFlag(request.getTopFlag());

        LocalDateTime now = LocalDateTime.now();

        Notice notice = new Notice();
        notice.setSchoolId(schoolId);
        notice.setCampusId(campusId);
        notice.setNoticeTitle(trimRequiredText(request.getNoticeTitle(), "公告标题不能为空"));
        notice.setNoticeContent(trimRequiredText(request.getNoticeContent(), "公告内容不能为空"));
        notice.setNoticeType(request.getNoticeType());
        notice.setNoticeStatus(NoticeStatusEnum.DRAFT.getCode());
        notice.setTopFlag(request.getTopFlag());
        notice.setPublishTime(null);
        notice.setOfflineTime(null);
        notice.setCreateTime(now);
        notice.setUpdateTime(now);
        notice.setCreateUser(currentAdmin.getId());
        notice.setUpdateUser(currentAdmin.getId());
        notice.setDeleted(NOT_DELETED);

        int rows = noticeMapper.insert(notice);

        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "新增公告失败");
        }

        return toAdminNoticeDetailVO(notice);
    }

    /**
     * 后台修改公告。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminNoticeDetailVO updateNotice(Long noticeId, AdminNoticeUpdateRequest request) {
        validateId(noticeId, "公告ID不合法");

        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        validateUpdateRequestNotEmpty(request);

        AdminUser currentAdmin = getCurrentEnabledAdmin();
        Notice existing = getExistingNotice(noticeId);

        checkNoticeDataPermission(currentAdmin, existing);

        if (request.getNoticeType() != null) {
            validateNoticeType(request.getNoticeType());
        }

        if (request.getTopFlag() != null) {
            validateTopFlag(request.getTopFlag());
        }

        LambdaUpdateWrapper<Notice> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Notice::getId, noticeId);
        updateWrapper.eq(Notice::getDeleted, NOT_DELETED);

        if (request.getNoticeTitle() != null) {
            updateWrapper.set(Notice::getNoticeTitle,
                    trimRequiredText(request.getNoticeTitle(), "公告标题不能为空"));
        }

        if (request.getNoticeContent() != null) {
            updateWrapper.set(Notice::getNoticeContent,
                    trimRequiredText(request.getNoticeContent(), "公告内容不能为空"));
        }

        if (request.getNoticeType() != null) {
            updateWrapper.set(Notice::getNoticeType, request.getNoticeType());
        }

        if (request.getTopFlag() != null) {
            updateWrapper.set(Notice::getTopFlag, request.getTopFlag());
        }

        updateWrapper.set(Notice::getUpdateUser, currentAdmin.getId());
        updateWrapper.set(Notice::getUpdateTime, LocalDateTime.now());

        int rows = noticeMapper.update(null, updateWrapper);

        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "修改公告失败");
        }

        return toAdminNoticeDetailVO(getExistingNotice(noticeId));
    }

    /**
     * 后台删除公告。
     *
     * 企业级规则：
     * 已发布公告不允许直接删除，需要先下线。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteNotice(Long noticeId) {
        validateId(noticeId, "公告ID不合法");

        AdminUser currentAdmin = getCurrentEnabledAdmin();
        Notice existing = getExistingNotice(noticeId);

        checkNoticeDataPermission(currentAdmin, existing);

        if (NoticeStatusEnum.PUBLISHED.getCode().equals(existing.getNoticeStatus())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "已发布公告不能直接删除，请先下线");
        }

        Notice updateEntity = new Notice();
        updateEntity.setId(noticeId);
        updateEntity.setUpdateUser(currentAdmin.getId());
        updateEntity.setUpdateTime(LocalDateTime.now());
        noticeMapper.updateById(updateEntity);

        return noticeMapper.deleteById(noticeId) == 1;
    }

    /**
     * 后台发布公告。
     *
     * 规则：
     * 1. 草稿或已下线公告可以发布。
     * 2. 已发布公告重复发布直接返回成功。
     * 3. 发布时写 publishTime，并清空 offlineTime。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean publishNotice(Long noticeId) {
        validateId(noticeId, "公告ID不合法");

        AdminUser currentAdmin = getCurrentEnabledAdmin();
        Notice existing = getExistingNotice(noticeId);

        checkNoticeDataPermission(currentAdmin, existing);

        if (NoticeStatusEnum.PUBLISHED.getCode().equals(existing.getNoticeStatus())) {
            return true;
        }

        if (!StringUtils.hasText(existing.getNoticeTitle())
                || !StringUtils.hasText(existing.getNoticeContent())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "公告标题和内容不能为空，不能发布");
        }

        LocalDateTime now = LocalDateTime.now();

        LambdaUpdateWrapper<Notice> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Notice::getId, noticeId);
        updateWrapper.eq(Notice::getDeleted, NOT_DELETED);
        updateWrapper.set(Notice::getNoticeStatus, NoticeStatusEnum.PUBLISHED.getCode());
        updateWrapper.set(Notice::getPublishTime, now);
        updateWrapper.set(Notice::getOfflineTime, null);
        updateWrapper.set(Notice::getUpdateUser, currentAdmin.getId());
        updateWrapper.set(Notice::getUpdateTime, now);

        int rows = noticeMapper.update(null, updateWrapper);

        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "发布公告失败");
        }

        return true;
    }

    /**
     * 后台下线公告。
     *
     * 规则：
     * 1. 只有已发布公告允许下线。
     * 2. 草稿不需要下线。
     * 3. 已下线公告重复下线直接返回成功。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean offlineNotice(Long noticeId) {
        validateId(noticeId, "公告ID不合法");

        AdminUser currentAdmin = getCurrentEnabledAdmin();
        Notice existing = getExistingNotice(noticeId);

        checkNoticeDataPermission(currentAdmin, existing);

        if (NoticeStatusEnum.OFFLINE.getCode().equals(existing.getNoticeStatus())) {
            return true;
        }

        if (NoticeStatusEnum.DRAFT.getCode().equals(existing.getNoticeStatus())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "草稿公告不能下线");
        }

        LocalDateTime now = LocalDateTime.now();

        LambdaUpdateWrapper<Notice> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Notice::getId, noticeId);
        updateWrapper.eq(Notice::getDeleted, NOT_DELETED);
        updateWrapper.set(Notice::getNoticeStatus, NoticeStatusEnum.OFFLINE.getCode());
        updateWrapper.set(Notice::getOfflineTime, now);
        updateWrapper.set(Notice::getUpdateUser, currentAdmin.getId());
        updateWrapper.set(Notice::getUpdateTime, now);

        int rows = noticeMapper.update(null, updateWrapper);

        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "下线公告失败");
        }

        return true;
    }

    /**
     * 小程序分页查询已发布公告。
     *
     * 规则：
     * 1. 只返回已发布公告。
     * 2. 按置顶、发布时间倒序。
     * 3. 第一版默认 schoolId=1、campusId=1。
     */
    @Override
    public PageResult<AppNoticePageVO> pageAppNotices(AppNoticePageQueryDTO queryDTO) {
        if (queryDTO == null) {
            queryDTO = new AppNoticePageQueryDTO();
        }

        Long pageNo = normalizePageNo(queryDTO.getPageNo());
        Long pageSize = normalizePageSize(queryDTO.getPageSize(), 50L);

        LambdaQueryWrapper<Notice> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Notice::getSchoolId, DEFAULT_SCHOOL_ID);
        queryWrapper.eq(Notice::getCampusId, DEFAULT_CAMPUS_ID);
        queryWrapper.eq(Notice::getNoticeStatus, NoticeStatusEnum.PUBLISHED.getCode());

        if (queryDTO.getNoticeType() != null) {
            validateNoticeType(queryDTO.getNoticeType());
            queryWrapper.eq(Notice::getNoticeType, queryDTO.getNoticeType());
        }

        queryWrapper.orderByDesc(Notice::getTopFlag);
        queryWrapper.orderByDesc(Notice::getPublishTime);
        queryWrapper.orderByDesc(Notice::getId);

        Page<Notice> page = noticeMapper.selectPage(new Page<>(pageNo, pageSize), queryWrapper);

        List<AppNoticePageVO> records = page.getRecords()
                .stream()
                .map(this::toAppNoticePageVO)
                .toList();

        return PageResult.of(records, page.getTotal(), pageNo, pageSize);
    }

    /**
     * 小程序查询公告详情。
     */
    @Override
    public AppNoticeDetailVO getAppNoticeDetail(Long noticeId) {
        validateId(noticeId, "公告ID不合法");

        LambdaQueryWrapper<Notice> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Notice::getId, noticeId);
        queryWrapper.eq(Notice::getSchoolId, DEFAULT_SCHOOL_ID);
        queryWrapper.eq(Notice::getCampusId, DEFAULT_CAMPUS_ID);
        queryWrapper.eq(Notice::getNoticeStatus, NoticeStatusEnum.PUBLISHED.getCode());
        queryWrapper.last("LIMIT 1");

        Notice notice = noticeMapper.selectOne(queryWrapper);

        if (notice == null) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "公告不存在或已下线");
        }

        return toAppNoticeDetailVO(notice);
    }

    private Notice getExistingNotice(Long noticeId) {
        Notice notice = noticeMapper.selectById(noticeId);

        if (notice == null || isDeleted(notice.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "公告不存在");
        }

        return notice;
    }

    private void applyAdminDataScope(LambdaQueryWrapper<Notice> queryWrapper,
                                     AdminUser currentAdmin,
                                     Long requestSchoolId,
                                     Long requestCampusId) {
        if (isSuperAdmin(currentAdmin)) {
            if (requestSchoolId != null) {
                queryWrapper.eq(Notice::getSchoolId, requestSchoolId);
            }

            if (requestCampusId != null) {
                queryWrapper.eq(Notice::getCampusId, requestCampusId);
            }

            return;
        }

        checkAdminSchoolCampusBound(currentAdmin);

        queryWrapper.eq(Notice::getSchoolId, currentAdmin.getSchoolId());
        queryWrapper.eq(Notice::getCampusId, currentAdmin.getCampusId());
    }

    private void checkNoticeDataPermission(AdminUser currentAdmin, Notice notice) {
        if (isSuperAdmin(currentAdmin)) {
            return;
        }

        checkAdminSchoolCampusBound(currentAdmin);

        if (!currentAdmin.getSchoolId().equals(notice.getSchoolId())
                || !currentAdmin.getCampusId().equals(notice.getCampusId())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "无权限操作该公告");
        }
    }

    private AdminUser getCurrentEnabledAdmin() {
        Object loginId = StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(ErrorCodeEnum.UNAUTHORIZED, "未登录或登录已失效");
        }

        Long adminId = Long.valueOf(loginId.toString());

        AdminUser adminUser = adminUserMapper.selectById(adminId);

        if (adminUser == null || isDeleted(adminUser.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员不存在");
        }

        if (!ADMIN_STATUS_ENABLED.equals(adminUser.getAdminStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员账号已禁用");
        }

        return adminUser;
    }

    private void checkAdminSchoolCampusBound(AdminUser adminUser) {
        if (adminUser.getSchoolId() == null || adminUser.getSchoolId() <= 0) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员未绑定学校");
        }

        if (adminUser.getCampusId() == null || adminUser.getCampusId() <= 0) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员未绑定校区");
        }
    }

    private boolean isSuperAdmin(AdminUser adminUser) {
        return adminUser != null && SUPER_ADMIN_FLAG.equals(adminUser.getSuperAdminFlag());
    }

    private void validateNoticeType(Integer noticeType) {
        if (!NoticeTypeEnum.isValid(noticeType)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "公告类型只能是1到4");
        }
    }

    private void validateNoticeStatus(Integer noticeStatus) {
        if (!NoticeStatusEnum.isValid(noticeStatus)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "公告状态只能是0到2");
        }
    }

    private void validateTopFlag(Integer topFlag) {
        if (!NoticeTopFlagEnum.isValid(topFlag)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "置顶标识只能是0或1");
        }
    }

    private void validateUpdateRequestNotEmpty(AdminNoticeUpdateRequest request) {
        if (request.getNoticeTitle() == null
                && request.getNoticeContent() == null
                && request.getNoticeType() == null
                && request.getTopFlag() == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "至少传入一个需要修改的字段");
        }
    }

    private void validateId(Long id, String message) {
        if (id == null || id <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, message);
        }
    }

    private Long normalizePageNo(Long pageNo) {
        if (pageNo == null || pageNo <= 0) {
            return 1L;
        }

        return pageNo;
    }

    private Long normalizePageSize(Long pageSize, Long maxPageSize) {
        if (pageSize == null || pageSize <= 0) {
            return 10L;
        }

        return Math.min(pageSize, maxPageSize);
    }

    private String trimRequiredText(String value, String emptyMessage) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, emptyMessage);
        }

        return value.trim();
    }

    private AdminNoticePageVO toAdminNoticePageVO(Notice notice) {
        AdminNoticePageVO vo = new AdminNoticePageVO();
        vo.setNoticeId(notice.getId());
        vo.setSchoolId(notice.getSchoolId());
        vo.setCampusId(notice.getCampusId());
        vo.setNoticeTitle(notice.getNoticeTitle());
        vo.setNoticeType(notice.getNoticeType());
        vo.setNoticeStatus(notice.getNoticeStatus());
        vo.setTopFlag(notice.getTopFlag());
        vo.setPublishTime(notice.getPublishTime());
        vo.setOfflineTime(notice.getOfflineTime());
        vo.setCreateTime(notice.getCreateTime());
        vo.setUpdateTime(notice.getUpdateTime());
        vo.setNoticeContent(notice.getNoticeContent());
        return vo;
    }

    private AdminNoticeDetailVO toAdminNoticeDetailVO(Notice notice) {
        AdminNoticeDetailVO vo = new AdminNoticeDetailVO();
        vo.setNoticeId(notice.getId());
        vo.setSchoolId(notice.getSchoolId());
        vo.setCampusId(notice.getCampusId());
        vo.setNoticeTitle(notice.getNoticeTitle());
        vo.setNoticeContent(notice.getNoticeContent());
        vo.setNoticeType(notice.getNoticeType());
        vo.setNoticeStatus(notice.getNoticeStatus());
        vo.setTopFlag(notice.getTopFlag());
        vo.setPublishTime(notice.getPublishTime());
        vo.setOfflineTime(notice.getOfflineTime());
        vo.setCreateTime(notice.getCreateTime());
        vo.setUpdateTime(notice.getUpdateTime());
        return vo;
    }

    private AppNoticePageVO toAppNoticePageVO(Notice notice) {
        AppNoticePageVO vo = new AppNoticePageVO();
        vo.setNoticeId(notice.getId());
        vo.setNoticeTitle(notice.getNoticeTitle());
        vo.setNoticeType(notice.getNoticeType());
        vo.setTopFlag(notice.getTopFlag());
        vo.setPublishTime(notice.getPublishTime());
        return vo;
    }

    private AppNoticeDetailVO toAppNoticeDetailVO(Notice notice) {
        AppNoticeDetailVO vo = new AppNoticeDetailVO();
        vo.setNoticeId(notice.getId());
        vo.setNoticeTitle(notice.getNoticeTitle());
        vo.setNoticeContent(notice.getNoticeContent());
        vo.setNoticeType(notice.getNoticeType());
        vo.setTopFlag(notice.getTopFlag());
        vo.setPublishTime(notice.getPublishTime());
        return vo;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && !NOT_DELETED.equals(deleted);
    }
}