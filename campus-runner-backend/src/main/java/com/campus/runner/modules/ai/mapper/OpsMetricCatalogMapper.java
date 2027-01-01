package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.OpsMetricCatalog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface OpsMetricCatalogMapper extends BaseMapper<OpsMetricCatalog> {

    @Select("""
        SELECT *
        FROM ops_metric_catalog
        WHERE enabled = 1
          AND deleted = 0
        ORDER BY sort_no ASC, id ASC
        """)
    List<OpsMetricCatalog> selectEnabledList();

    @Select("""
        SELECT *
        FROM ops_metric_catalog
        WHERE metric_code = #{metricCode}
          AND deleted = 0
        LIMIT 1
        """)
    OpsMetricCatalog selectByMetricCode(
            @Param("metricCode") String metricCode
    );

    @Select("""
        <script>
        SELECT *
        FROM ops_metric_catalog
        WHERE enabled = 1
          AND deleted = 0
          AND metric_code IN
          <foreach collection="metricCodes"
                   item="item"
                   open="("
                   separator=","
                   close=")">
              #{item}
          </foreach>
        ORDER BY sort_no ASC, id ASC
        </script>
        """)
    List<OpsMetricCatalog> selectEnabledByMetricCodes(
            @Param("metricCodes") List<String> metricCodes
    );
}
