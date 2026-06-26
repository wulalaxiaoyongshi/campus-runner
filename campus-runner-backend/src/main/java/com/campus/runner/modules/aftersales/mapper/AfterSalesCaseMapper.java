package com.campus.runner.modules.aftersales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.aftersales.entity.AfterSalesCase;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 统一售后案件 Mapper。
 */
@Mapper
public interface AfterSalesCaseMapper extends BaseMapper<AfterSalesCase> {

    /**
     * 根据案件 ID 加锁查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            case_no,
            case_type,
            source_type,
            source_id,
            source_no,
            order_id,
            order_no,
            applicant_id,
            applicant_role,
            respondent_id,
            respondent_role,
            title,
            description,
            case_status,
            priority,
            assignee_admin_id,
            sla_deadline,
            resolved_time,
            closed_time,
            close_reason,
            last_event_type,
            last_event_time,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM after_sales_case
        WHERE id = #{caseId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AfterSalesCase selectByIdForUpdate(
            @Param("caseId") Long caseId
    );

    /**
     * 根据案件编号加锁查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            case_no,
            case_type,
            source_type,
            source_id,
            source_no,
            order_id,
            order_no,
            applicant_id,
            applicant_role,
            respondent_id,
            respondent_role,
            title,
            description,
            case_status,
            priority,
            assignee_admin_id,
            sla_deadline,
            resolved_time,
            closed_time,
            close_reason,
            last_event_type,
            last_event_time,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM after_sales_case
        WHERE case_no = #{caseNo}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AfterSalesCase selectByCaseNoForUpdate(
            @Param("caseNo") String caseNo
    );

    /**
     * 根据来源业务加锁查询。
     *
     * 例如：
     * sourceType = COMPLAINT, sourceId = complaint.id
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            case_no,
            case_type,
            source_type,
            source_id,
            source_no,
            order_id,
            order_no,
            applicant_id,
            applicant_role,
            respondent_id,
            respondent_role,
            title,
            description,
            case_status,
            priority,
            assignee_admin_id,
            sla_deadline,
            resolved_time,
            closed_time,
            close_reason,
            last_event_type,
            last_event_time,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM after_sales_case
        WHERE source_type = #{sourceType}
          AND source_id = #{sourceId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AfterSalesCase selectBySourceForUpdate(
            @Param("sourceType") String sourceType,
            @Param("sourceId") Long sourceId
    );

    /**
     * 根据来源业务查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            case_no,
            case_type,
            source_type,
            source_id,
            source_no,
            order_id,
            order_no,
            applicant_id,
            applicant_role,
            respondent_id,
            respondent_role,
            title,
            description,
            case_status,
            priority,
            assignee_admin_id,
            sla_deadline,
            resolved_time,
            closed_time,
            close_reason,
            last_event_type,
            last_event_time,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM after_sales_case
        WHERE source_type = #{sourceType}
          AND source_id = #{sourceId}
          AND deleted = 0
        LIMIT 1
        """)
    AfterSalesCase selectBySource(
            @Param("sourceType") String sourceType,
            @Param("sourceId") Long sourceId
    );
}