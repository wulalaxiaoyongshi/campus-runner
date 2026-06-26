package com.campus.runner.modules.aftersales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.aftersales.entity.AfterSalesTimeline;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 售后时间线 Mapper。
 */
@Mapper
public interface AfterSalesTimelineMapper extends BaseMapper<AfterSalesTimeline> {

    /**
     * 根据案件 ID 查询全部时间线。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            case_id,
            case_no,
            event_type,
            event_title,
            event_content,
            from_status,
            to_status,
            operator_type,
            operator_id,
            operator_name_snapshot,
            visible_to_user,
            snapshot_json,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM after_sales_timeline
        WHERE case_id = #{caseId}
          AND deleted = 0
        ORDER BY create_time ASC, id ASC
        """)
    List<AfterSalesTimeline> selectByCaseId(
            @Param("caseId") Long caseId
    );

    /**
     * 根据案件 ID 查询用户可见时间线。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            case_id,
            case_no,
            event_type,
            event_title,
            event_content,
            from_status,
            to_status,
            operator_type,
            operator_id,
            operator_name_snapshot,
            visible_to_user,
            snapshot_json,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM after_sales_timeline
        WHERE case_id = #{caseId}
          AND visible_to_user = 1
          AND deleted = 0
        ORDER BY create_time ASC, id ASC
        """)
    List<AfterSalesTimeline> selectUserVisibleByCaseId(
            @Param("caseId") Long caseId
    );
}