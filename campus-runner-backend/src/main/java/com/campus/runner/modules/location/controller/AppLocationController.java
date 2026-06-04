package com.campus.runner.modules.location.controller;

import com.campus.runner.common.result.Result;
import com.campus.runner.modules.location.service.LocationService;
import com.campus.runner.modules.location.vo.AppLocationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author cjy
 * 小程序地点字典接口。
 * 对应接口：
 * GET /app-api/v1/locations
 * 说明：
 * 1. 小程序端用于下单时选择快递站、宿舍楼、教学楼等地点。
 * 2. 只返回启用地点。
 * 3. 不强制登录。
 */
@RestController
@RequestMapping("/app-api/v1/locations")
@RequiredArgsConstructor
public class AppLocationController {

    private final LocationService locationService;

    /**
     * 查询校园地点字典。
     *
     * @return 启用地点列表
     */
    @GetMapping
    public Result<List<AppLocationVO>> listEnabledLocations() {
        return Result.success(locationService.listAppEnabledLocations());
    }
}