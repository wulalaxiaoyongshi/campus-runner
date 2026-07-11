package com.campus.runner.modules.risk.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.risk.entity.RiskBlacklist;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P09 风险名单 Mapper。
 */
@Mapper
public interface RiskBlacklistMapper
        extends BaseMapper<RiskBlacklist> {

    @Select("""
        SELECT *
        FROM risk_blacklist
        WHERE id = #{blacklistId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RiskBlacklist selectByIdForUpdate(
            @Param("blacklistId") Long blacklistId
    );

    @Select("""
        SELECT *
        FROM risk_blacklist
        WHERE active_key = #{activeKey}
          AND blacklist_status = 1
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RiskBlacklist selectActiveByActiveKeyForUpdate(
            @Param("activeKey") String activeKey
    );

    @Select("""
        SELECT *
        FROM risk_blacklist
        WHERE active_key = #{activeKey}
          AND blacklist_status = 1
          AND deleted = 0
        LIMIT 1
        """)
    RiskBlacklist selectActiveByActiveKey(
            @Param("activeKey") String activeKey
    );
}