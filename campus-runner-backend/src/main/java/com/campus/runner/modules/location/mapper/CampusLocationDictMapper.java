package com.campus.runner.modules.location.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import org.apache.ibatis.annotations.Mapper;

/**
 * 校园地点字典 Mapper。
 *
 * 技术点：
 * 1. 继承 MyBatis-Plus BaseMapper。
 * 2. 当前基础 CRUD 使用 Wrapper 实现，不需要 XML。
 */
@Mapper
public interface CampusLocationDictMapper extends BaseMapper<CampusLocationDict> {
}