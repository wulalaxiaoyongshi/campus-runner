package com.campus.runner.modules.idempotent.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.idempotent.dto.AdminIdempotentPageQueryDTO;
import com.campus.runner.modules.idempotent.vo.AdminIdempotentPageVO;

/**
 * 后台幂等记录查询服务。
 */
public interface AdminIdempotentService {

    /**
     * 分页查询幂等记录。
     */
    PageResult<AdminIdempotentPageVO> pageIdempotentRecords(
            AdminIdempotentPageQueryDTO queryDTO
    );
}