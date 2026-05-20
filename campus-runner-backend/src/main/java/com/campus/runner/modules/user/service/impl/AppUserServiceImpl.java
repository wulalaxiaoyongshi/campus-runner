package com.campus.runner.modules.user.service.impl;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.user.dto.AppUserUpdateDTO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.GenderEnum;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.campus.runner.modules.user.service.AppUserService;
import com.campus.runner.modules.user.vo.AppUserMeVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 小程序用户服务实现。
 *
 * 企业级要点：
 * 1. 当前用户 ID 永远从 token 中取，不能从前端传。
 * 2. 用户只能修改自己的资料。
 * 3. 用户不能修改 userStatus、runnerStatus 等状态字段。
 * 4. 禁用用户不能继续修改资料。
 */
@Service
@RequiredArgsConstructor
public class AppUserServiceImpl implements AppUserService {

    private final SysUserMapper sysUserMapper;

    /**
     * 查询当前登录用户信息。
     *
     * 业务含义：
     * 小程序进入“我的”页面时，调用该方法获取当前登录用户资料。
     *
     * @return 当前用户信息
     */
    @Override
    public AppUserMeVO getCurrentUser() {
        Long userId = getCurrentAppUserId();

        SysUser user = getExistingUser(userId);

        checkUserEnabled(user);

        return buildAppUserMeVO(user);
    }

    /**
     * 修改当前登录用户信息。
     *
     * 业务含义：
     * 小程序用户在个人中心修改昵称、手机号、真实姓名、学号等资料。
     *
     * @param updateDTO 修改参数
     * @return 修改后的用户信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AppUserMeVO updateCurrentUser(AppUserUpdateDTO updateDTO) {
        Long userId = getCurrentAppUserId();

        SysUser user = getExistingUser(userId);

        checkUserEnabled(user);

        normalizeUpdateDTO(updateDTO);

        validateUpdateDTO(updateDTO);

        int affectedRows = sysUserMapper.updateCurrentUserProfile(userId, updateDTO, userId);

        if (affectedRows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "修改用户信息失败");
        }

        SysUser updatedUser = getExistingUser(userId);

        return buildAppUserMeVO(updatedUser);
    }

    /**
     * 从 Sa-Token 的 app 登录体系中获取当前用户 ID。
     *
     * @return 当前小程序用户 ID
     */
    private Long getCurrentAppUserId() {
        Object loginId = StpKit.APP.getLoginId();
        return Long.valueOf(loginId.toString());
    }

    /**
     * 查询用户是否存在。
     *
     * @param userId 用户 ID
     * @return 用户实体
     */
    private SysUser getExistingUser(Long userId) {
        SysUser user = sysUserMapper.selectAppUserById(userId);

        if (user == null) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_NOT_FOUND);
        }

        return user;
    }

    /**
     * 校验用户是否处于正常状态。
     *
     * @param user 用户实体
     */
    private void checkUserEnabled(SysUser user) {
        if (!UserStatusEnum.ENABLED.getCode().equals(user.getUserStatus())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_DISABLED);
        }
    }

    /**
     * 标准化用户提交的字段。
     *
     * 处理规则：
     * 1. 去掉字符串前后空格。
     * 2. 空字符串转成 null。
     * 3. null 字段不会被更新。
     *
     * @param updateDTO 修改参数
     */
    private void normalizeUpdateDTO(AppUserUpdateDTO updateDTO) {
        updateDTO.setNickname(trimToNull(updateDTO.getNickname()));
        updateDTO.setAvatarUrl(trimToNull(updateDTO.getAvatarUrl()));
        updateDTO.setPhone(trimToNull(updateDTO.getPhone()));
        updateDTO.setRealName(trimToNull(updateDTO.getRealName()));
        updateDTO.setStudentNo(trimToNull(updateDTO.getStudentNo()));
        updateDTO.setCollege(trimToNull(updateDTO.getCollege()));
    }

    /**
     * 校验修改参数。
     *
     * @param updateDTO 修改参数
     */
    private void validateUpdateDTO(AppUserUpdateDTO updateDTO) {
        boolean noFieldToUpdate =
                updateDTO.getNickname() == null
                        && updateDTO.getAvatarUrl() == null
                        && updateDTO.getPhone() == null
                        && updateDTO.getRealName() == null
                        && updateDTO.getStudentNo() == null
                        && updateDTO.getCollege() == null
                        && updateDTO.getGender() == null;

        if (noFieldToUpdate) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请至少提交一个要修改的字段");
        }

        if (!GenderEnum.isValid(updateDTO.getGender())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "性别参数不合法");
        }
    }

    /**
     * 字符串去空格，如果为空则返回 null。
     *
     * @param value 原始字符串
     * @return 处理后的字符串
     */
    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    /**
     * 构建当前用户信息 VO。
     *
     * @param user 用户实体
     * @return 当前用户信息 VO
     */
    private AppUserMeVO buildAppUserMeVO(SysUser user) {
        return AppUserMeVO.builder()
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
                .build();
    }

    /**
     * 判断逻辑删除字段是否表示已删除。
     *
     * deleted = 0 表示未删除；删除后写入主键 ID 或时间戳。
     */
    private boolean isDeleted(Long deleted) {
        return deleted != null && !Long.valueOf(0L).equals(deleted);
    }
}