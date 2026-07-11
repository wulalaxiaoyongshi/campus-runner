package com.campus.runner.modules.dispatch.service;

import com.campus.runner.modules.dispatch.mq.message.DispatchAutoStartMessage;

/**
 * 智能派单异步任务 Service。
 *
 * 由 MQ 消费者调用。
 */
public interface DispatchAsyncTaskService {

    /**
     * 执行自动派单任务。
     */
    void executeAutoDispatch(DispatchAutoStartMessage message);
}