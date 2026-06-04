package com.campus.runner.modules.systemconfig.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.systemconfig.entity.SystemConfigHistory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统配置历史 Mapper。
 */
@Mapper
public interface SystemConfigHistoryMapper extends BaseMapper<SystemConfigHistory> {
}