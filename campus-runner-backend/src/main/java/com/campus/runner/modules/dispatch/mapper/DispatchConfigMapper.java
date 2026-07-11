package com.campus.runner.modules.dispatch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.dispatch.entity.DispatchConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 智能派单配置 Mapper。
 */
@Mapper
public interface DispatchConfigMapper extends BaseMapper<DispatchConfig> {

    /**
     * 根据学校和校区查询派单配置。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            enabled,
            auto_dispatch_enabled,
            recommend_enabled,
            max_candidate_count,
            max_dispatch_distance_meters,
            dispatch_timeout_seconds,
            recommend_cache_seconds,
            distance_weight,
            rating_weight,
            credit_weight,
            activity_weight,
            model_mode,
            active_model_version,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM dispatch_config
        WHERE school_id = #{schoolId}
          AND campus_id = #{campusId}
          AND deleted = 0
        LIMIT 1
        """)
    DispatchConfig selectByCampus(
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId
    );
}