package com.campus.runner.modules.dispatch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.dispatch.entity.DispatchTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 派单任务 Mapper。
 */
@Mapper
public interface DispatchTaskMapper extends BaseMapper<DispatchTask> {

    /**
     * 根据任务编号查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            task_no,
            request_id,
            order_id,
            order_no,
            dispatch_type,
            trigger_source,
            task_status,
            selected_runner_id,
            selected_runner_name,
            selected_score,
            candidate_count,
            fail_reason,
            started_at,
            finished_at,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM dispatch_task
        WHERE task_no = #{taskNo}
          AND deleted = 0
        LIMIT 1
        """)
    DispatchTask selectByTaskNo(
            @Param("taskNo") String taskNo
    );

    /**
     * 根据 ID 加锁查询。
     *
     * 使用场景：
     * MQ 消费者执行派单任务、后台重试派单任务。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            task_no,
            request_id,
            order_id,
            order_no,
            dispatch_type,
            trigger_source,
            task_status,
            selected_runner_id,
            selected_runner_name,
            selected_score,
            candidate_count,
            fail_reason,
            started_at,
            finished_at,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM dispatch_task
        WHERE id = #{id}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    DispatchTask selectByIdForUpdate(
            @Param("id") Long id
    );
}