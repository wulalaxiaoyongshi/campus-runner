package com.campus.runner.modules.organization.service;

import com.campus.runner.modules.organization.dto.CampusUpdateRequest;
import com.campus.runner.modules.organization.dto.SchoolUpdateRequest;
import com.campus.runner.modules.organization.vo.CampusCurrentVO;
import com.campus.runner.modules.organization.vo.CampusVO;
import com.campus.runner.modules.organization.vo.SchoolVO;

import java.util.List;

/**
 * 学校校区业务服务。
 */
public interface OrganizationService {

    /**
     * 查询小程序当前学校和校区信息。
     *
     * @return 当前学校校区
     */
    CampusCurrentVO getCurrentCampus();

    /**
     * 后台查询学校列表。
     *
     * @return 学校列表
     */
    List<SchoolVO> listSchools();

    /**
     * 后台修改学校信息。
     *
     * @param schoolId 学校 ID
     * @param request 修改请求
     * @return 是否成功
     */
    Boolean updateSchool(Long schoolId, SchoolUpdateRequest request);

    /**
     * 后台查询校区列表。
     *
     * @return 校区列表
     */
    List<CampusVO> listCampuses();

    /**
     * 后台修改校区信息。
     *
     * @param campusId 校区 ID
     * @param request 修改请求
     * @return 是否成功
     */
    Boolean updateCampus(Long campusId, CampusUpdateRequest request);
}