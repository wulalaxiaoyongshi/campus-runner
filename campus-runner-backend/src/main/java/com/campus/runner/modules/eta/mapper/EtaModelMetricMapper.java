package com.campus.runner.modules.eta.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.eta.entity.EtaModelMetric;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * ETA 模型指标 Mapper。
 */
@Mapper
public interface EtaModelMetricMapper extends BaseMapper<EtaModelMetric> {

    /**
     * 查询指定模型版本的最新指标。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            model_version,
            sample_count,
            mae_minutes,
            rmse_minutes,
            within_10_minutes_rate,
            p50_error_minutes,
            p90_error_minutes,
            period_start,
            period_end,
            source_job_id,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM eta_model_metric
        WHERE school_id = #{schoolId}
          AND campus_id = #{campusId}
          AND model_version = #{modelVersion}
          AND deleted = 0
        ORDER BY period_end DESC, id DESC
        LIMIT 1
        """)
    EtaModelMetric selectLatestByModelVersion(
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId,
            @Param("modelVersion") String modelVersion
    );
}