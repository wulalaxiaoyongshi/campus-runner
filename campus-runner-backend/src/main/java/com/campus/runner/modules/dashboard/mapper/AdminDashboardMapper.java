package com.campus.runner.modules.dashboard.mapper;

import com.campus.runner.modules.dashboard.model.AdminDashboardStatisticsQuery;
import com.campus.runner.modules.dashboard.vo.AdminDashboardOverviewVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 管理端工作台统计 Mapper。
 *
 * 不继承 BaseMapper：
 * 1. Dashboard 没有独立的数据表实体；
 * 2. 该 Mapper 只负责跨业务表的聚合统计；
 * 3. 不提供通用增删改能力。
 */
@Mapper
public interface AdminDashboardMapper {

    /**
     * 查询工作台概览统计。
     *
     * 使用多个独立标量子查询：
     * 1. 不进行多张业务表 JOIN；
     * 2. 不会因为一对多关联导致重复计数；
     * 3. 一次数据库交互返回全部统计值。
     *
     * @param query 统计条件和状态值
     * @return 工作台统计结果
     */
    AdminDashboardOverviewVO selectOverview(
            @Param("query")
            AdminDashboardStatisticsQuery query
    );
}