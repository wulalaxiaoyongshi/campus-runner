package com.campus.runner.modules.systemconfig.service;

import com.campus.runner.modules.systemconfig.dto.SystemConfigQueryDTO;
import com.campus.runner.modules.systemconfig.dto.SystemConfigUpdateRequest;
import com.campus.runner.modules.systemconfig.vo.SystemConfigDetailVO;
import com.campus.runner.modules.systemconfig.vo.SystemConfigHistoryVO;
import com.campus.runner.modules.systemconfig.vo.SystemConfigVO;

import java.util.List;

/**
 * 系统配置业务接口。
 */
public interface SystemConfigService {

    /**
     * 查询系统配置列表。
     *
     * @param queryDTO 查询条件
     * @return 系统配置列表
     */
    List<SystemConfigVO> listSystemConfigs(SystemConfigQueryDTO queryDTO);

    /**
     * 查询系统配置详情。
     *
     * @param configKey 配置键
     * @param schoolId 学校 ID，可选
     * @param campusId 校区 ID，可选
     * @return 配置详情
     */
    SystemConfigDetailVO getSystemConfigDetail(String configKey, Long schoolId, Long campusId);

    /**
     * 修改系统配置。
     *
     * @param configKey 配置键
     * @param schoolId 学校 ID，可选
     * @param campusId 校区 ID，可选
     * @param request 修改请求
     * @return 是否成功
     */
    Boolean updateSystemConfig(String configKey, Long schoolId, Long campusId, SystemConfigUpdateRequest request);

    /**
     * 查询系统配置历史。
     *
     * @param configKey 配置键
     * @param schoolId 学校 ID，可选
     * @param campusId 校区 ID，可选
     * @return 配置历史列表
     */
    List<SystemConfigHistoryVO> listSystemConfigHistories(String configKey, Long schoolId, Long campusId);
}