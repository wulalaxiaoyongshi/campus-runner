package com.campus.runner.modules.aftersales.service;

import com.campus.runner.modules.aftersales.dto.AfterSalesCaseCreateCommand;
import com.campus.runner.modules.aftersales.dto.AfterSalesNoteCreateCommand;
import com.campus.runner.modules.aftersales.dto.AfterSalesTimelineCreateCommand;
import com.campus.runner.modules.aftersales.entity.AfterSalesCase;
import com.campus.runner.modules.aftersales.vo.AfterSalesCaseCreateResultVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesCaseDetailVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesNoteVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesTimelineVO;

/**
 * 售后案件核心服务。
 *
 * P04 的所有业务都应该复用这里：
 * 1. 创建统一售后案件。
 * 2. 写售后时间线。
 * 3. 写后台备注。
 * 4. 写 Outbox 事件。
 * 5. 构建统一售后详情。
 */
public interface AfterSalesCoreService {

    /**
     * 根据 sourceType + sourceId 创建或获取统一售后案件。
     *
     * 要求：
     * 1. 必须在外层事务中调用。
     * 2. sourceType + sourceId 唯一。
     * 3. 新建案件时自动写 CASE_CREATED 时间线。
     * 4. 新建案件时自动写 AFTER_SALES_CASE_CREATED Outbox 事件。
     */
    AfterSalesCaseCreateResultVO createOrGetCase(
            AfterSalesCaseCreateCommand command
    );

    /**
     * 根据来源业务查询售后案件。
     */
    AfterSalesCase getCaseBySource(
            String sourceType,
            Long sourceId
    );

    /**
     * 根据案件 ID 加锁查询。
     */
    AfterSalesCase getCaseForUpdate(
            Long caseId
    );

    /**
     * 添加售后时间线。
     *
     * 要求：
     * 1. 必须在外层事务中调用。
     * 2. 时间线只追加。
     * 3. 写完时间线后更新 after_sales_case.last_event_type/last_event_time。
     */
    AfterSalesTimelineVO addTimeline(
            AfterSalesTimelineCreateCommand command
    );

    /**
     * 添加后台备注。
     *
     * 要求：
     * 1. 必须在外层事务中调用。
     * 2. 可选择是否同步生成时间线。
     */
    AfterSalesNoteVO addNote(
            AfterSalesNoteCreateCommand command
    );

    /**
     * 构建售后案件详情。
     *
     * @param caseEntity 案件实体
     * @param includeAdminNotes 是否包含后台备注
     * @param userVisibleOnly 时间线是否只返回用户可见
     * @param sourceDetail 来源业务详情
     */
    AfterSalesCaseDetailVO buildCaseDetail(
            AfterSalesCase caseEntity,
            boolean includeAdminNotes,
            boolean userVisibleOnly,
            Object sourceDetail
    );
}