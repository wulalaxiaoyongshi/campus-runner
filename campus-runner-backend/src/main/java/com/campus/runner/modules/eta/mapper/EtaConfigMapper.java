package com.campus.runner.modules.eta.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.eta.entity.EtaConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * ETA 配置 Mapper。
 */
@Mapper
public interface EtaConfigMapper extends BaseMapper<EtaConfig> {

    /**
     * 查询指定校区 ETA 配置。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            enabled,
            recalculate_interval_seconds,
            location_change_threshold_meters,
            fallback_pickup_minutes,
            fallback_delivery_minutes_per_km,
            model_mode,
            active_model_version,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM eta_config
        WHERE school_id = #{schoolId}
          AND campus_id = #{campusId}
          AND deleted = 0
        LIMIT 1
        """)
    EtaConfig selectByCampus(
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId
    );
}