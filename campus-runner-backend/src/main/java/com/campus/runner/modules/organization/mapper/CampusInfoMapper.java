package com.campus.runner.modules.organization.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.organization.entity.CampusInfo;
import org.apache.ibatis.annotations.Mapper;

/**
 * 校区信息 Mapper。
 */
@Mapper
public interface CampusInfoMapper extends BaseMapper<CampusInfo> {
}