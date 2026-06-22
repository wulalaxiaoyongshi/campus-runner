package com.campus.runner.modules.monitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.monitor.entity.BusinessAlert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 业务告警 Mapper。
 */
@Mapper
public interface BusinessAlertMapper
        extends BaseMapper<BusinessAlert> {

    /**
     * 根据 alertKey 查询告警并加行锁。
     *
     * 使用场景：
     * 1. 内部告警生成组件创建或合并告警。
     * 2. 防止同一个 alertKey 在高并发下重复创建。
     *
     * FOR UPDATE 说明：
     * 1. 必须在事务中调用。
     * 2. 查询到记录后，当前事务提交前其他事务不能修改这行。
     * 3. 如果没有查询到记录，仍然需要依赖唯一索引兜底防并发插入。
     *
     * @param alertKey 告警去重键
     * @return 业务告警
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            alert_no,
            alert_key,
            alert_title,
            alert_content,
            alert_type,
            alert_level,
            alert_status,
            biz_type,
            biz_id,
            biz_no,
            source_system,
            source_module,
            trigger_rule,
            first_trigger_time,
            last_trigger_time,
            trigger_count,
            acknowledge_user,
            acknowledge_time,
            resolve_user,
            resolve_time,
            resolve_remark,
            extra_json,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM business_alert
        WHERE alert_key = #{alertKey}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    BusinessAlert selectByAlertKeyForUpdate(
            @Param("alertKey") String alertKey
    );
}