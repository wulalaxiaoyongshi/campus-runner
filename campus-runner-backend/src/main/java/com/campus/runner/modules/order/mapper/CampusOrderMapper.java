package com.campus.runner.modules.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.order.entity.CampusOrder;
import org.apache.ibatis.annotations.Mapper;

/**
 * 校园订单 Mapper。
 */
@Mapper
public interface CampusOrderMapper extends BaseMapper<CampusOrder> {
}