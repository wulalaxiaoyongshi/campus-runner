package com.campus.runner.modules.dispatch.engine;

import com.campus.runner.modules.dispatch.entity.DispatchConfig;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.realtime.entity.RunnerLocationLatest;
import com.campus.runner.modules.runner.entity.RunnerProfile;
import lombok.Builder;
import lombok.Data;

/**
 * 派单候选人评分上下文。
 *
 * 评分引擎只依赖上下文，不直接查数据库。
 * 这样后续更容易替换算法或做单元测试。
 */
@Data
@Builder
public class DispatchCandidateScoreContext {

    /**
     * 派单配置。
     */
    private DispatchConfig config;

    /**
     * 当前订单。
     */
    private CampusOrder order;

    /**
     * 取件地点。
     */
    private CampusLocationDict pickupLocation;

    /**
     * 候选跑腿员档案。
     */
    private RunnerProfile runnerProfile;

    /**
     * 跑腿员最近一次位置。
     */
    private RunnerLocationLatest runnerLatestLocation;

    /**
     * 跑腿员宿舍楼地点。
     *
     * 当没有最近位置时，作为降级定位点。
     */
    private CampusLocationDict runnerDormLocation;
}