package com.campus.runner.modules.monitor.service;

import com.campus.runner.modules.monitor.dto.BusinessAlertCreateCommand;
import com.campus.runner.modules.monitor.vo.BusinessAlertCreateResultVO;

/**
 * 业务告警创建服务。
 *
 * 这是内部服务，不提供 Controller。
 *
 * 使用场景：
 * 1. 订单超时任务生成告警。
 * 2. 支付退款异常生成告警。
 * 3. 提现长时间未审核生成告警。
 * 4. AI 工具调用异常生成告警。
 * 5. 风控规则命中生成告警。
 *
 * 统一入口的好处：
 * 1. 统一生成 alertNo。
 * 2. 统一使用 alertKey 去重。
 * 3. 统一维护 triggerCount。
 * 4. 统一控制是否重新打开已解决告警。
 * 5. 避免各业务模块重复写插入逻辑。
 */
public interface BusinessAlertCreateService {

    /**
     * 创建或合并业务告警。
     *
     * @param command 告警创建命令
     * @return 告警创建结果
     */
    BusinessAlertCreateResultVO createOrMergeAlert(
            BusinessAlertCreateCommand command
    );
}