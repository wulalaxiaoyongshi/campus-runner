package com.campus.runner.modules.eta.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.eta.entity.EtaBacktestJob;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * ETA 回测任务 Mapper。
 */
@Mapper
public interface EtaBacktestJobMapper extends BaseMapper<EtaBacktestJob> {

    /**
     * 根据任务编号查询。
     */
    @Select("""
        SELECT
            id,
            job_no,
            request_id,
            school_id,
            campus_id,
            model_version,
            start_time,
            end_time,
            job_status,
            sample_count,
            mae_minutes,
            rmse_minutes,
            within_10_minutes_rate,
            p50_error_minutes,
            p90_error_minutes,
            started_at,
            finished_at,
            fail_reason,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM eta_backtest_job
        WHERE job_no = #{jobNo}
          AND deleted = 0
        LIMIT 1
        """)
    EtaBacktestJob selectByJobNo(
            @Param("jobNo") String jobNo
    );

    /**
     * 根据 ID 加锁查询。
     *
     * 使用场景：
     * MQ 消费者消费回测任务时，防止同一个任务被并发消费。
     */
    @Select("""
        SELECT
            id,
            job_no,
            request_id,
            school_id,
            campus_id,
            model_version,
            start_time,
            end_time,
            job_status,
            sample_count,
            mae_minutes,
            rmse_minutes,
            within_10_minutes_rate,
            p50_error_minutes,
            p90_error_minutes,
            started_at,
            finished_at,
            fail_reason,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM eta_backtest_job
        WHERE id = #{id}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    EtaBacktestJob selectByIdForUpdate(
            @Param("id") Long id
    );
}