package com.campus.runner.modules.location.service;

import com.campus.runner.modules.location.dto.LocationCreateRequest;
import com.campus.runner.modules.location.dto.LocationQueryDTO;
import com.campus.runner.modules.location.dto.LocationStatusUpdateRequest;
import com.campus.runner.modules.location.dto.LocationUpdateRequest;
import com.campus.runner.modules.location.vo.AdminLocationVO;
import com.campus.runner.modules.location.vo.AppLocationVO;

import java.util.List;

/**
 * 校园地点业务接口。
 */
public interface LocationService {

    /**
     * 小程序查询启用地点字典。
     *
     * @return 启用地点列表
     */
    List<AppLocationVO> listAppEnabledLocations();

    /**
     * 后台查询地点列表。
     *
     * @param queryDTO 查询条件
     * @return 地点列表
     */
    List<AdminLocationVO> listAdminLocations(LocationQueryDTO queryDTO);

    /**
     * 后台新增地点。
     *
     * @param request 新增请求
     * @return 是否成功
     */
    Boolean createLocation(LocationCreateRequest request);

    /**
     * 后台修改地点。
     *
     * @param locationId 地点 ID
     * @param request 修改请求
     * @return 是否成功
     */
    Boolean updateLocation(Long locationId, LocationUpdateRequest request);

    /**
     * 后台删除地点。
     *
     * @param locationId 地点 ID
     * @return 是否成功
     */
    Boolean deleteLocation(Long locationId);

    /**
     * 后台修改地点状态。
     *
     * @param locationId 地点 ID
     * @param request 状态请求
     * @return 是否成功
     */
    Boolean updateLocationStatus(Long locationId, LocationStatusUpdateRequest request);
}