package com.campus.runner.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.user.dto.AdminUserPageQueryDTO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.vo.AdminUserPageVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 小程序用户 Mapper。
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 根据 openid 查询小程序用户。
     *
     * @param openid 微信 openid
     * @return 用户信息
     */
    SysUser selectByOpenid(@Param("openid") String openid);

    /**
     * 根据用户 ID 查询当前用户。
     *
     * @param userId 用户 ID
     * @return 用户实体
     */
    SysUser selectAppUserById(@Param("userId") Long userId);
    /**
     * 更新用户昵称和头像。
     *
     * @param userId 用户 ID
     * @param nickname 昵称
     * @param avatarUrl 头像
     * @return 影响行数
     */
    int updateProfile(@Param("userId") Long userId,
                      @Param("nickname") String nickname,
                      @Param("avatarUrl") String avatarUrl);


    /**
     * 修改当前小程序用户资料。
     *
     * 只允许修改基础资料字段，不允许修改身份、状态、openid。
     *
     * @param userId     当前登录用户 ID
     * @param updateDTO  修改参数
     * @param updateUser 更新人 ID
     * @return 影响行数
     */
    int updateCurrentUserProfile(@Param("userId") Long userId,
                                 @Param("updateDTO") com.campus.runner.modules.user.dto.AppUserUpdateDTO updateDTO,
                                 @Param("updateUser") Long updateUser);
    /**
     * 更新最近登录信息。
     *
     * @param userId 用户 ID
     * @param lastLoginTime 最近登录时间
     * @param lastLoginIp 最近登录 IP
     * @return 影响行数
     */
    int updateLastLoginInfo(@Param("userId") Long userId,
                            @Param("lastLoginTime") LocalDateTime lastLoginTime,
                            @Param("lastLoginIp") String lastLoginIp);

    /**
     * 修复历史用户缺失的学校和校区。
     *
     * @param userId 用户 ID
     * @param schoolId 学校 ID
     * @param campusId 校区 ID
     * @return 影响行数
     */
    int updateSchoolCampusIfMissing(@Param("userId") Long userId,
                                    @Param("schoolId") Long schoolId,
                                    @Param("campusId") Long campusId);


    /**
     * 后台用户分页查询。
     */
    List<AdminUserPageVO> selectAdminUserPage(@Param("query") AdminUserPageQueryDTO query);

    /**
     * 后台用户分页统计。
     */
    Long countAdminUserPage(@Param("query") AdminUserPageQueryDTO query);

    /**
     * 后台根据用户 ID 查询用户详情基础信息。
     */
    SysUser selectAdminUserById(@Param("userId") Long userId);

    /**
     * 后台修改用户状态。
     */
    int updateUserStatusById(@Param("userId") Long userId,
                             @Param("userStatus") Integer userStatus,
                             @Param("remark") String remark,
                             @Param("updateUser") Long updateUser);


























}