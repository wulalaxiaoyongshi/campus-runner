package com.campus.runner.modules.organization.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.organization.entity.SchoolInfo;
import org.apache.ibatis.annotations.Mapper;

/**
 * 学校信息 Mapper。
 *
 * 技术点：
 * 1. 继承 MyBatis-Plus BaseMapper。
 * 2. 基础 CRUD 不需要写 XML。
 */
@Mapper
public interface SchoolInfoMapper extends BaseMapper<SchoolInfo> {
}