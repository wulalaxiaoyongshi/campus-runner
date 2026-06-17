package com.campus.runner.modules.log.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.modules.log.dto.AdminLoginLogPageQueryDTO;
import com.campus.runner.modules.log.entity.LoginLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 登录日志 Mapper。
 */
@Mapper
public interface LoginLogMapper
        extends BaseMapper<LoginLog> {

    /**
     * 管理端分页查询登录日志。
     *
     * 为什么使用自定义 SQL：
     * login_log 表没有 school_id 和 campus_id，
     * 普通管理员的数据范围需要通过 sys_user 和
     * admin_user 两张表进行关联过滤。
     *
     * @param page      MyBatis-Plus 分页对象
     * @param queryDTO  查询条件
     * @param schoolId  数据范围学校 ID
     * @param campusId  数据范围校区 ID
     * @return 分页登录日志
     */
    IPage<LoginLog> selectAdminLoginLogPage(
            Page<LoginLog> page,
            @Param("query") AdminLoginLogPageQueryDTO queryDTO,
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId
    );
}