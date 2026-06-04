package com.campus.runner.modules.organization.controller;

import com.campus.runner.common.result.Result;
import com.campus.runner.modules.organization.service.OrganizationService;
import com.campus.runner.modules.organization.vo.CampusCurrentVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序学校校区接口。
 *
 * 对应接口：
 * GET /app-api/v1/campus/current
 *
 * 技术点：
 * 1. Spring MVC @RestController 暴露 REST 接口。
 * 2. 不调用 StpKit.APP.checkLogin，因为接口文档 security = []。
 */
@RestController
@RequestMapping("/app-api/v1/campus")
@RequiredArgsConstructor
public class AppCampusController {

    private final OrganizationService organizationService;

    /**
     * 查询当前学校和校区信息。
     *
     * @return 当前学校和校区
     */
    @GetMapping("/current")
    public Result<CampusCurrentVO> getCurrentCampus() {
        return Result.success(organizationService.getCurrentCampus());
    }
}