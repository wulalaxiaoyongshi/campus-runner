package com.campus.runner.modules.aftersales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.aftersales.entity.AfterSalesNote;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 售后备注 Mapper。
 */
@Mapper
public interface AfterSalesNoteMapper extends BaseMapper<AfterSalesNote> {

    /**
     * 后台查询案件备注。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            case_id,
            case_no,
            admin_id,
            note_type,
            visibility,
            content,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM after_sales_note
        WHERE case_id = #{caseId}
          AND deleted = 0
        ORDER BY create_time DESC, id DESC
        """)
    List<AfterSalesNote> selectByCaseId(
            @Param("caseId") Long caseId
    );

    /**
     * App 查询用户可见备注。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            case_id,
            case_no,
            admin_id,
            note_type,
            visibility,
            content,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM after_sales_note
        WHERE case_id = #{caseId}
          AND visibility = 1
          AND deleted = 0
        ORDER BY create_time DESC, id DESC
        """)
    List<AfterSalesNote> selectUserVisibleByCaseId(
            @Param("caseId") Long caseId
    );
}