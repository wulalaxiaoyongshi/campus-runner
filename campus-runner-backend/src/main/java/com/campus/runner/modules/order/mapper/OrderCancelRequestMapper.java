package com.campus.runner.modules.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.order.entity.OrderCancelRequest;
import org.apache.ibatis.annotations.Mapper;

/**
 * 订单取消申请 Mapper。
 */
@Mapper
public interface OrderCancelRequestMapper extends BaseMapper<OrderCancelRequest> {
}