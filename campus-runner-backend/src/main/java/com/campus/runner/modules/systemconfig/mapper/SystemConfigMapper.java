package com.campus.runner.modules.systemconfig.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.systemconfig.entity.SystemConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统配置 Mapper。
 *
 * 当前查询和修改使用 MyBatis-Plus Wrapper 完成，不需要 XML。
 */
@Mapper
public interface SystemConfigMapper extends BaseMapper<SystemConfig> {
}